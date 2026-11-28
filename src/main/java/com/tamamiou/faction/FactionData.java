package com.tamamiou.faction;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FactionData {
    private static Map<ResourceLocation, FactionDefinition> definitions = Map.of();
    private static Map<EntityType<?>, Set<ResourceLocation>> memberships = Map.of();
    private static List<RelationRule> relations = List.of();

    private FactionData() {
    }

    public static Set<ResourceLocation> factionsOf(Entity entity) {
        if (entity instanceof net.minecraft.world.entity.player.Player player) {
            return PlayerFactions.effective(player);
        }
        return factionsOf(entity.getType());
    }

    public static FactionDefinition definition(ResourceLocation id) {
        return definitions.get(id);
    }

    public static Set<ResourceLocation> factionIds() {
        return definitions.keySet();
    }

    public static Set<ResourceLocation> resolveFactions(Set<ResourceLocation> ids) {
        Set<ResourceLocation> result = new HashSet<>();
        for (ResourceLocation id : ids) {
            result.addAll(resolveFactions(id, definitions, new HashSet<>()));
        }
        return result;
    }

    public static Set<ResourceLocation> factionsOf(EntityType<?> type) {
        return memberships.getOrDefault(type, Set.of());
    }

    public static boolean hasFactions(Entity entity) {
        return !factionsOf(entity).isEmpty();
    }

    public static boolean isCombatant(Mob mob) {
        for (ResourceLocation id : factionsOf(mob)) {
            FactionDefinition def = definitions.get(id);
            if (def != null && def.combatant()) {
                return true;
            }
        }
        return false;
    }

    public static Set<ResourceLocation> angerFactions(Entity entity) {
        Set<ResourceLocation> result = new HashSet<>();
        for (ResourceLocation id : factionsOf(entity)) {
            FactionDefinition def = definitions.get(id);
            if (def != null && def.anger()) {
                result.add(id);
            }
        }
        return result;
    }

    public static boolean sharesAngerFaction(Entity a, Entity b) {
        Set<ResourceLocation> bf = factionsOf(b);
        for (ResourceLocation id : angerFactions(a)) {
            if (bf.contains(id)) {
                return true;
            }
        }
        return false;
    }

    public static int relationPriority(Entity a, Entity b) {
        return relationPriority(factionsOf(a), factionsOf(b));
    }

    public static int relationPriority(Set<ResourceLocation> af, Set<ResourceLocation> bf) {
        int best = 0;
        for (RelationRule rule : relations) {
            if (!rule.hostile()) {
                continue;
            }
            if ((af.contains(rule.a()) && bf.contains(rule.b()))
                    || (af.contains(rule.b()) && bf.contains(rule.a()))) {
                best = Math.max(best, rule.priority());
            }
        }
        return best;
    }

    public static boolean sharesAnyFaction(Entity a, Entity b) {
        Set<ResourceLocation> af = factionsOf(a);
        if (af.isEmpty()) {
            return false;
        }
        for (ResourceLocation id : factionsOf(b)) {
            if (af.contains(id)) {
                return true;
            }
        }
        return false;
    }

    public static Map<ResourceLocation, FactionDefinition> definitions() {
        return definitions;
    }

    public static List<RelationRule> relations() {
        return relations;
    }

    static void applyFactions(Map<ResourceLocation, JsonElement> resources) {
        Map<ResourceLocation, FactionDefinition> next = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
            if (!entry.getValue().isJsonObject()) {
                continue;
            }
            JsonObject root = entry.getValue().getAsJsonObject();
            Set<EntityType<?>> members = new HashSet<>();
            JsonArray memberArray = root.getAsJsonArray("members");
            if (memberArray != null) {
                for (JsonElement element : memberArray) {
                    ResourceLocation typeId = ResourceLocation.tryParse(element.getAsString());
                    if (typeId != null) {
                        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(typeId);
                        if (type != null) {
                            members.add(type);
                        }
                    }
                }
            }
            Set<ResourceLocation> parents = new HashSet<>();
            JsonArray parentArray = root.getAsJsonArray("parents");
            if (parentArray != null) {
                for (JsonElement element : parentArray) {
                    ResourceLocation parent = ResourceLocation.tryParse(element.getAsString());
                    if (parent != null) {
                        parents.add(parent);
                    }
                }
            }
            boolean combatant = root.has("combatant") && root.get("combatant").getAsBoolean();
            boolean anger = root.has("anger") && root.get("anger").getAsBoolean();
            boolean autoJoin = root.has("auto_join") && root.get("auto_join").getAsBoolean();
            String name = root.has("name") ? root.get("name").getAsString() : entry.getKey().toString();
            int rank = root.has("rank") ? root.get("rank").getAsInt() : 0;
            ResourceLocation rankParent = root.has("rank_parent")
                    ? ResourceLocation.tryParse(root.get("rank_parent").getAsString()) : null;
            List<JoinRequirement> requirements = new ArrayList<>();
            JsonArray reqArray = root.getAsJsonArray("join_requirements");
            if (reqArray != null) {
                for (JsonElement element : reqArray) {
                    if (element.isJsonObject()) {
                        JoinRequirement requirement = JoinRequirement.fromJson(element.getAsJsonObject());
                        if (requirement != null) {
                            requirements.add(requirement);
                        }
                    }
                }
            }
            List<Integer> flag = new ArrayList<>();
            JsonArray flagArray = root.getAsJsonArray("flag");
            if (flagArray != null) {
                for (JsonElement element : flagArray) {
                    flag.add(element.getAsInt());
                }
            }
            if (flag.size() == 64) {
                flag.clear();
            }
            next.put(entry.getKey(), new FactionDefinition(entry.getKey(), name, rank, rankParent, members, parents, combatant, anger, autoJoin,
                    List.copyOf(requirements), List.copyOf(flag)));
        }

        Map<ResourceLocation, FactionDefinition> ranked = computeRanks(next);
        Map<EntityType<?>, Set<ResourceLocation>> nextMembers = new HashMap<>();
        for (FactionDefinition def : ranked.values()) {
            Set<ResourceLocation> resolved = resolveFactions(def.id(), ranked, new HashSet<>());
            for (EntityType<?> type : def.members()) {
                nextMembers.computeIfAbsent(type, k -> new HashSet<>()).addAll(resolved);
            }
        }
        Map<EntityType<?>, Set<ResourceLocation>> frozen = new HashMap<>();
        nextMembers.forEach((type, ids) -> frozen.put(type, Collections.unmodifiableSet(ids)));
        definitions = Collections.unmodifiableMap(ranked);
        memberships = Collections.unmodifiableMap(frozen);
        relations = relations.stream()
                .filter(rule -> !rule.hostile() || (!isAncestor(rule.a(), rule.b()) && !isAncestor(rule.b(), rule.a())))
                .toList();
    }

    private static boolean isAncestor(ResourceLocation ancestor, ResourceLocation node) {
        Set<ResourceLocation> visited = new HashSet<>();
        ResourceLocation current = node;
        for (int i = 0; i < 64 && current != null; i++) {
            if (!visited.add(current)) {
                return false;
            }
            FactionDefinition def = definitions.get(current);
            if (def == null || def.rankParent() == null) {
                return false;
            }
            current = def.rankParent();
            if (ancestor.equals(current)) {
                return true;
            }
        }
        return false;
    }

    private static Map<ResourceLocation, FactionDefinition> computeRanks(Map<ResourceLocation, FactionDefinition> source) {
        Map<ResourceLocation, FactionDefinition> result = new HashMap<>(source);
        for (FactionDefinition def : source.values()) {
            int rank = computeRank(def.id(), source, new HashSet<>());
            if (rank != def.rank()) {
                result.put(def.id(), new FactionDefinition(def.id(), def.name(), rank, def.rankParent(),
                        def.members(), def.parents(), def.combatant(), def.anger(), def.autoJoin(),
                        def.joinRequirements(), def.flag()));
            }
        }
        return result;
    }

    private static int computeRank(ResourceLocation id, Map<ResourceLocation, FactionDefinition> source,
                                   Set<ResourceLocation> visiting) {
        FactionDefinition def = source.get(id);
        if (def == null || !visiting.add(id)) {
            return def == null ? 0 : def.rank();
        }
        if (def.rankParent() != null && source.containsKey(def.rankParent())) {
            return computeRank(def.rankParent(), source, visiting) + 1;
        }
        return def.rank();
    }

    private static Set<ResourceLocation> resolveFactions(ResourceLocation id,
                                                         Map<ResourceLocation, FactionDefinition> all,
                                                         Set<ResourceLocation> visiting) {
        FactionDefinition def = all.get(id);
        if (def == null || !visiting.add(id)) {
            return Set.of();
        }
        Set<ResourceLocation> result = new HashSet<>();
        result.add(id);
        for (ResourceLocation parent : def.parents()) {
            result.addAll(resolveFactions(parent, all, visiting));
        }
        visiting.remove(id);
        return result;
    }

    static void applyRelations(Map<ResourceLocation, JsonElement> resources) {
        List<RelationRule> next = new ArrayList<>();
        for (JsonElement element : resources.values()) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonArray array = element.getAsJsonObject().getAsJsonArray("relations");
            if (array == null) {
                continue;
            }
            for (JsonElement ruleElement : array) {
                if (!ruleElement.isJsonObject()) {
                    continue;
                }
                JsonObject rule = ruleElement.getAsJsonObject();
                ResourceLocation a = rule.has("a") ? ResourceLocation.tryParse(rule.get("a").getAsString()) : null;
                ResourceLocation b = rule.has("b") ? ResourceLocation.tryParse(rule.get("b").getAsString()) : null;
                int priority = rule.has("priority") ? rule.get("priority").getAsInt() : 1;
                String type = rule.has("type") ? rule.get("type").getAsString().toLowerCase() : "hostile";
                boolean valid = type.equals("hostile") || type.equals("friendly") || type.equals("neutral");
                if (valid && a != null && b != null) {
                    next.add(new RelationRule(a, b, type, priority));
                }
            }
        }
        relations = next.stream()
                .filter(rule -> !rule.hostile() || (!isAncestor(rule.a(), rule.b()) && !isAncestor(rule.b(), rule.a())))
                .toList();
    }

    public static final class FactionReloadListener extends SimpleJsonResourceReloadListener {
        public FactionReloadListener() {
            super(new com.google.gson.Gson(), "factions");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager, ProfilerFiller profiler) {
            applyFactions(resources);
        }
    }

    public static final class RelationReloadListener extends SimpleJsonResourceReloadListener {
        public RelationReloadListener() {
            super(new com.google.gson.Gson(), "faction_relations");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager, ProfilerFiller profiler) {
            applyRelations(resources);
        }
    }
}
