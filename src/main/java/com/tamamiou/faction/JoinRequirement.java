package com.tamamiou.faction;

import com.google.gson.JsonObject;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;

public record JoinRequirement(Type type, ResourceLocation id, int count) {
    public enum Type {
        ITEM,
        ADVANCEMENT
    }

    public static JoinRequirement fromJson(JsonObject json) {
        String type = json.has("type") ? json.get("type").getAsString() : "";
        String key = json.has("item") ? json.get("item").getAsString()
                : json.has("advancement") ? json.get("advancement").getAsString() : "";
        ResourceLocation id = ResourceLocation.tryParse(key);
        int count = json.has("count") ? Math.max(1, json.get("count").getAsInt()) : 1;
        if (id == null) {
            return null;
        }
        return switch (type) {
            case "item" -> new JoinRequirement(Type.ITEM, id, count);
            case "advancement" -> new JoinRequirement(Type.ADVANCEMENT, id, 1);
            default -> null;
        };
    }

    public boolean test(ServerPlayer player) {
        return switch (type) {
            case ITEM -> {
                Item item = BuiltInRegistries.ITEM.get(id);
                if (item == null) {
                    yield false;
                }
                int total = 0;
                for (ItemStack stack : player.getInventory().items) {
                    if (stack.is(item)) {
                        total += stack.getCount();
                    }
                }
                for (ItemStack stack : player.getInventory().offhand) {
                    if (stack.is(item)) {
                        total += stack.getCount();
                    }
                }
                yield total >= count;
            }
            case ADVANCEMENT -> {
                if (player.getServer() == null) {
                    yield false;
                }
                AdvancementHolder holder = player.getServer().getAdvancements().get(id);
                yield holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
            }
        };
    }

    public String describe() {
        return switch (type) {
            case ITEM -> id + " x" + count;
            case ADVANCEMENT -> "advancement " + id;
        };
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        switch (type) {
            case ITEM -> {
                json.addProperty("type", "item");
                json.addProperty("item", id.toString());
                json.addProperty("count", count);
            }
            case ADVANCEMENT -> {
                json.addProperty("type", "advancement");
                json.addProperty("advancement", id.toString());
            }
        }
        return json;
    }
}
