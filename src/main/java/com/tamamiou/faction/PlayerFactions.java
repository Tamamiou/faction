package com.tamamiou.faction;

import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.LinkedHashSet;
import java.util.Set;

public final class PlayerFactions {
    private static final String KEY = "factions";

    private PlayerFactions() {
    }

    public static Set<ResourceLocation> direct(Player player) {
        Set<ResourceLocation> result = new LinkedHashSet<>();
        ListTag list = player.getPersistentData().getList(KEY, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            ResourceLocation id = ResourceLocation.tryParse(list.getString(i));
            if (id != null) {
                result.add(id);
            }
        }
        return result;
    }

    public static Set<ResourceLocation> effective(Player player) {
        return FactionData.resolveFactions(direct(player));
    }

    public static boolean add(Player player, ResourceLocation id) {
        Set<ResourceLocation> current = direct(player);
        if (!current.add(id)) {
            return false;
        }
        save(player, current);
        return true;
    }

    public static boolean remove(Player player, ResourceLocation id) {
        Set<ResourceLocation> current = direct(player);
        if (!current.remove(id)) {
            return false;
        }
        save(player, current);
        return true;
    }

    private static void save(Player player, Set<ResourceLocation> ids) {
        ListTag list = new ListTag();
        for (ResourceLocation id : ids) {
            list.add(StringTag.valueOf(id.toString()));
        }
        player.getPersistentData().put(KEY, list);
    }
}
