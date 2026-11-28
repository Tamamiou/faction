package com.tamamiou.faction;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

import java.util.List;
import java.util.Set;

public record FactionDefinition(
        ResourceLocation id,
        String name,
        int rank,
        ResourceLocation rankParent,
        Set<EntityType<?>> members,
        Set<ResourceLocation> parents,
        boolean combatant,
        boolean anger,
        boolean autoJoin,
        List<JoinRequirement> joinRequirements,
        List<Integer> flag
) {
}
