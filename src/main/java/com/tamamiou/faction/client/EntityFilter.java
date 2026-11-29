package com.tamamiou.faction.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class EntityFilter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "faction_entity_filter.json";

    private static final List<String> DEFAULT_FILTERED = List.of(
            "irons_spellbooks:firefly_swarm",
            "irons_spellbooks:summoned_sword",
            "irons_spellbooks:summoned_rapier",
            "irons_spellbooks:summoned_claymore",
            "twilightforest:plateau_boss",
            "create_sa:vault_module",
            "create_sa:drill_module",
            "create_sa:fan_module",
            "create_sa:lifted_block",
            "create_sa:brass_cube_r",
            "create_sa:magnet_module",
            "create_sa:storage_module"
    );

    private final Set<String> filtered = new LinkedHashSet<>();
    private final Set<String> forceInclude = new LinkedHashSet<>();

    private EntityFilter() {
    }

    public static EntityFilter load() {
        EntityFilter result = new EntityFilter();
        result.filtered.addAll(DEFAULT_FILTERED);
        result.forceInclude.clear();

        Path path = Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve(FILE_NAME);
        try {
            Files.createDirectories(path.getParent());
            if (!Files.exists(path)) {
                write(path, result.filtered, result.forceInclude);
            } else {
                JsonObject root = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
                readArray(root, "filtered", result.filtered);
                readArray(root, "force_include", result.forceInclude);
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    private static void write(Path path, Set<String> filtered, Set<String> forceInclude) throws Exception {
        JsonObject root = new JsonObject();
        JsonArray filteredArray = new JsonArray();
        filtered.forEach(filteredArray::add);
        JsonArray includeArray = new JsonArray();
        forceInclude.forEach(includeArray::add);
        root.add("filtered", filteredArray);
        root.add("force_include", includeArray);
        Files.writeString(path, GSON.toJson(root), StandardCharsets.UTF_8);
    }

    private static void readArray(JsonObject root, String key, Set<String> target) {
        if (!root.has(key) || !root.get(key).isJsonArray()) {
            return;
        }
        for (var element : root.getAsJsonArray(key)) {
            if (element.isJsonPrimitive()) {
                target.add(element.getAsString());
            }
        }
    }

    public boolean shouldFilter(ResourceLocation id, Class<?> entityClass) {
        String key = id.toString();
        if (forceInclude.contains(key)) {
            return false;
        }
        if (filtered.contains(key)) {
            return true;
        }
        if (id.getNamespace().equals("create_sa")
                && (id.getPath().endsWith("_module") || id.getPath().equals("picked_block"))) {
            return true;
        }
        String className = entityClass.getName();
        return className.endsWith("Projectile") || className.contains("SpellProjectile");
    }
}
