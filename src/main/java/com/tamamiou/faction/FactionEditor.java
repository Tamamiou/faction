package com.tamamiou.faction;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.tamamiou.faction.net.FactionNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FactionEditor {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<ResourceLocation, EditableFaction> FACTIONS = new LinkedHashMap<>();
    private static final List<RelationRule> RELATIONS = new ArrayList<>();
    private static boolean initialized = false;
    private static final List<String> MESSAGES = new ArrayList<>();

    private FactionEditor() {
    }

    public static synchronized String snapshot() {
        ensureLoaded();
        refreshRanks();
        JsonObject root = new JsonObject();
        JsonArray factions = new JsonArray();
        for (EditableFaction faction : FACTIONS.values()) {
            JsonObject object = new JsonObject();
            object.addProperty("id", faction.id.toString());
            object.addProperty("name", faction.name);
            object.addProperty("rank", faction.rank);
            if (faction.rankParent != null) {
                object.addProperty("rank_parent", faction.rankParent);
            }
            object.add("members", strings(faction.members));
            object.add("parents", strings(faction.parents));
            object.addProperty("combatant", faction.combatant);
            object.addProperty("anger", faction.anger);
            object.addProperty("auto_join", faction.autoJoin);
            JsonArray requirements = new JsonArray();
            for (JoinRequirement requirement : faction.joinRequirements) {
                requirements.add(requirement.toJson());
            }
            object.add("join_requirements", requirements);
            object.addProperty("flag", FlagCodec.encode(faction.flag));
            factions.add(object);
        }
        root.add("factions", factions);
        JsonArray relations = new JsonArray();
        for (RelationRule rule : RELATIONS) {
            JsonObject object = new JsonObject();
            object.addProperty("a", rule.a().toString());
            object.addProperty("b", rule.b().toString());
            object.addProperty("type", rule.type());
            object.addProperty("priority", rule.priority());
            relations.add(object);
        }
        root.add("relations", relations);
        JsonArray messages = new JsonArray();
        MESSAGES.forEach(messages::add);
        root.add("messages", messages);
        return GSON.toJson(root);
    }

    public static synchronized void handle(ServerPlayer player, String action, String faction, String key, String value) {
        if (!player.hasPermissions(2)) {
            player.sendSystemMessage(Component.literal("你没有编辑阵营的权限。"));
            return;
        }
        ensureLoaded();
        ResourceLocation id = ResourceLocation.tryParse(faction);
        try {
            switch (action) {
                case "add_faction" -> {
                    if (id == null || FACTIONS.containsKey(id)) {
                        msg(player, "阵营 ID 无效或已存在。");
                        break;
                    }
                    FACTIONS.put(id, new EditableFaction(id, id.toString(), 0));
                }
                case "remove_faction" -> {
                    if (id == null) {
                        break;
                    }
                    FACTIONS.remove(id);
                    RELATIONS.removeIf(r -> r.a().equals(id) || r.b().equals(id));
                }
                case "rename" -> {
                    EditableFaction target = FACTIONS.get(id);
                    if (target != null) {
                        target.name = key == null || key.isBlank() ? target.id.toString() : key;
                    }
                }
                case "set_rank" -> {
                    EditableFaction target = FACTIONS.get(id);
                    if (target != null) {
                        try {
                            target.rank = Integer.parseInt(key);
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
                case "set_rank_parent" -> {
                    EditableFaction target = FACTIONS.get(id);
                    if (target != null) {
                        String parent = key == null || key.isBlank() ? null : key;
                        if (parent == null) {
                            target.rankParent = null;
                            refreshRanks();
                        } else {
                            ResourceLocation parentId = ResourceLocation.tryParse(parent);
                            if (parentId != null && FACTIONS.containsKey(parentId) && !parentId.equals(id)
                                    && !wouldCycle(id.toString(), parentId)) {
                                if (hasHostile(id, parentId)) {
                                    msg(player, "该阵营与父级当前是敌对关系，先解除敌对。");
                                    break;
                                }
                                target.rankParent = parent;
                                refreshRanks();
                            } else {
                                msg(player, "父级无效或会形成循环。");
                            }
                        }
                    }
                }
                case "add_member" -> {
                    EditableFaction target = FACTIONS.get(id);
                    ResourceLocation entityId = ResourceLocation.tryParse(key);
                    if (target != null && entityId != null && BuiltInRegistries.ENTITY_TYPE.containsKey(entityId)) {
                        target.members.add(entityId.toString());
                    }
                }
                case "remove_member" -> {
                    EditableFaction target = FACTIONS.get(id);
                    if (target != null && key != null) {
                        target.members.remove(key);
                    }
                }
                case "toggle_combatant" -> {
                    EditableFaction target = FACTIONS.get(id);
                    if (target != null) {
                        target.combatant = !target.combatant;
                    }
                }
                case "toggle_anger" -> {
                    EditableFaction target = FACTIONS.get(id);
                    if (target != null) {
                        target.anger = !target.anger;
                    }
                }
                case "toggle_auto" -> {
                    EditableFaction target = FACTIONS.get(id);
                    if (target != null) {
                        target.autoJoin = !target.autoJoin;
                    }
                }
                case "set_flag" -> {
                    EditableFaction target = FACTIONS.get(id);
                    if (target != null && key != null) {
                        if (key.contains(",")) {
                            String[] parts = key.split(",");
                            for (int i = 0; i < Math.min(800, parts.length); i++) {
                                try {
                                    target.flag[i] = Integer.parseInt(parts[i].trim());
                                } catch (NumberFormatException ignored) {
                                    target.flag[i] = 0;
                                }
                            }
                        } else {
                            int[] decoded = FlagCodec.decode(key, 800);
                            System.arraycopy(decoded, 0, target.flag, 0, Math.min(decoded.length, target.flag.length));
                        }
                    }
                }
                case "relation" -> {
                    ResourceLocation other = ResourceLocation.tryParse(key);
                    if (id != null && other != null && FACTIONS.containsKey(id) && FACTIONS.containsKey(other)) {
                        if (isAncestorOrSelf(id.toString(), other.toString())
                                || isAncestorOrSelf(other.toString(), id.toString())) {
                            msg(player, "父级/子级之间不能设为敌对。");
                            break;
                        }
                        RELATIONS.removeIf(r -> (r.a().equals(id) && r.b().equals(other)) || (r.a().equals(other) && r.b().equals(id)));
                        if ("hostile".equals(value) || "friendly".equals(value)) {
                            RELATIONS.add(new RelationRule(id, other, value, 50));
                        }
                    }
                }
                case "save" -> {
                    save(player);
                }
                default -> {
                }
            }
        } catch (Exception e) {
            msg(player, "编辑失败：" + e.getMessage());
        }
        FactionNetworking.openEditor(player);
    }

    public static synchronized void open(ServerPlayer player) {
        if (!player.hasPermissions(2)) {
            player.sendSystemMessage(Component.literal("你需要作弊/管理员权限才能打开阵营编辑器。"));
            return;
        }
        ensureLoaded();
        FactionNetworking.openEditor(player);
    }

    public static synchronized void openWand(ServerPlayer player) {
        ensureLoaded();
        FactionNetworking.openEditor(player);
    }

    private static void ensureLoaded() {
        if (initialized) {
            return;
        }
        initialized = true;
        for (FactionDefinition def : FactionData.definitions().values()) {
            EditableFaction editable = new EditableFaction(def.id(), def.name(), def.rank());
            def.members().forEach(type -> editable.members.add(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString()));
            def.parents().forEach(parent -> editable.parents.add(parent.toString()));
            editable.rankParent = def.rankParent() == null ? null : def.rankParent().toString();
            editable.combatant = def.combatant();
            editable.anger = def.anger();
            editable.autoJoin = def.autoJoin();
            editable.joinRequirements.addAll(def.joinRequirements());
            List<Integer> sourceFlag = def.flag();
            if (sourceFlag.size() == 800) {
                for (int i = 0; i < editable.flag.length; i++) {
                    editable.flag[i] = sourceFlag.get(i);
                }
            }
            FACTIONS.put(def.id(), editable);
        }
        RELATIONS.addAll(FactionData.relations());
    }

    private static void save(ServerPlayer player) throws IOException {
        refreshRanks();
        Path root = player.server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("faction_editor");
        if (Files.exists(root)) {
            try (var walk = Files.walk(root)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.delete(path);
                    } catch (IOException ignored) {
                    }
                });
            }
        }
        Files.createDirectories(root);
        JsonObject pack = new JsonObject();
        JsonObject packData = new JsonObject();
        packData.addProperty("pack_format", 48);
        packData.addProperty("description", "Faction Editor generated data pack");
        pack.add("pack", packData);
        Files.writeString(root.resolve("pack.mcmeta"), GSON.toJson(pack), StandardCharsets.UTF_8);

        for (EditableFaction faction : FACTIONS.values()) {
            JsonObject object = new JsonObject();
            object.addProperty("name", faction.name);
            object.addProperty("rank", faction.rank);
            if (faction.rankParent != null) {
                object.addProperty("rank_parent", faction.rankParent);
            }
            object.add("members", strings(faction.members));
            object.add("parents", strings(faction.parents));
            object.addProperty("combatant", faction.combatant);
            object.addProperty("anger", faction.anger);
            object.addProperty("auto_join", faction.autoJoin);
            JsonArray requirements = new JsonArray();
            for (JoinRequirement requirement : faction.joinRequirements) {
                requirements.add(requirement.toJson());
            }
            object.add("join_requirements", requirements);
            JsonArray flag = new JsonArray();
            for (int pixel : faction.flag) {
                flag.add(pixel);
            }
            object.add("flag", flag);
            Path path = root.resolve("data").resolve(faction.id.getNamespace())
                    .resolve("factions").resolve(faction.id.getPath() + ".json");
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(object), StandardCharsets.UTF_8);
        }
        JsonObject relations = new JsonObject();
        JsonArray array = new JsonArray();
        for (RelationRule rule : RELATIONS) {
            JsonObject object = new JsonObject();
            object.addProperty("a", rule.a().toString());
            object.addProperty("b", rule.b().toString());
            object.addProperty("type", rule.type());
            object.addProperty("priority", rule.priority());
            array.add(object);
        }
        relations.add("relations", array);
        Path relPath = root.resolve("data").resolve(FactionMod.MODID)
                .resolve("faction_relations").resolve("editor.json");
        Files.createDirectories(relPath.getParent());
        Files.writeString(relPath, GSON.toJson(relations), StandardCharsets.UTF_8);

        CommandSourceStack source = player.server.createCommandSourceStack()
                .withSuppressedOutput().withPermission(4);
        player.server.getCommands().performPrefixedCommand(source, "datapack enable \"file/faction_editor\"");
        player.server.getCommands().performPrefixedCommand(source, "reload");
        log("阵营数据包已生成并请求启用：faction_editor");
    }

    private static void refreshRanks() {
        for (EditableFaction faction : FACTIONS.values()) {
            faction.rank = computeRank(faction.id.toString(), new HashSet<>());
        }
    }

    private static int computeRank(String id, Set<String> stack) {
        if (!stack.add(id)) {
            return 0;
        }
        ResourceLocation key = ResourceLocation.tryParse(id);
        EditableFaction faction = key == null ? null : FACTIONS.get(key);
        if (faction == null) {
            return 0;
        }
        if (faction.rankParent != null && FACTIONS.containsKey(ResourceLocation.tryParse(faction.rankParent))) {
            return computeRank(faction.rankParent, stack) + 1;
        }
        return 0;
    }

    private static boolean wouldCycle(String id, ResourceLocation parent) {
        String current = parent.toString();
        for (int i = 0; i < 64 && current != null; i++) {
            if (current.equals(id)) {
                return true;
            }
            EditableFaction faction = FACTIONS.get(ResourceLocation.tryParse(current));
            if (faction == null) {
                return false;
            }
            current = faction.rankParent;
        }
        return false;
    }

    private static boolean isAncestorOrSelf(String ancestor, String node) {
        if (ancestor.equals(node)) {
            return true;
        }
        String current = node;
        for (int i = 0; i < 64 && current != null; i++) {
            EditableFaction faction = FACTIONS.get(ResourceLocation.tryParse(current));
            if (faction == null) {
                return false;
            }
            current = faction.rankParent;
            if (ancestor.equals(current)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasHostile(ResourceLocation a, ResourceLocation b) {
        for (RelationRule rule : RELATIONS) {
            if (rule.hostile() && ((rule.a().equals(a) && rule.b().equals(b))
                    || (rule.a().equals(b) && rule.b().equals(a)))) {
                return true;
            }
        }
        return false;
    }

    private static JsonArray strings(Set<String> values) {
        JsonArray array = new JsonArray();
        values.forEach(array::add);
        return array;
    }

    private static void msg(ServerPlayer player, String text) {
        log(text);
    }

    public static synchronized void log(String text) {
        String entry = text;
        MESSAGES.add(entry);
        while (MESSAGES.size() > 200) {
            MESSAGES.remove(0);
        }
    }

    public static final class EditableFaction {
        public final ResourceLocation id;
        public String name;
        public int rank;
        public String rankParent;
        public final Set<String> members = new LinkedHashSet<>();
        public final Set<String> parents = new LinkedHashSet<>();
        public final List<JoinRequirement> joinRequirements = new ArrayList<>();
        public final int[] flag = new int[800];
        public boolean combatant;
        public boolean anger;
        public boolean autoJoin;

        EditableFaction(ResourceLocation id, String name, int rank) {
            this.id = id;
            this.name = name;
            this.rank = rank;
        }
    }
}
