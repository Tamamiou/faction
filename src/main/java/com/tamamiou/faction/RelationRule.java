package com.tamamiou.faction;

import net.minecraft.resources.ResourceLocation;

public record RelationRule(ResourceLocation a, ResourceLocation b, String type, int priority) {
    public boolean hostile() {
        return "hostile".equals(type);
    }

    public boolean friendly() {
        return "friendly".equals(type);
    }
}
