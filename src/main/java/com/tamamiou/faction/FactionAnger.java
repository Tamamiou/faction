package com.tamamiou.faction;

import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class FactionAnger {
    private static final long RESET_TICKS = 200L;
    private static final Map<UUID, Map<UUID, Integer>> HITS = new HashMap<>();
    private static final Map<UUID, Map<UUID, Long>> LAST_HIT = new HashMap<>();

    private FactionAnger() {
    }

    public static int increment(LivingEntity victim, LivingEntity attacker) {
        long now = victim.level().getGameTime();
        Map<UUID, Long> times = LAST_HIT.computeIfAbsent(victim.getUUID(), k -> new HashMap<>());
        Long last = times.get(attacker.getUUID());
        Map<UUID, Integer> inner = HITS.computeIfAbsent(victim.getUUID(), k -> new HashMap<>());
        int previous = last != null && now - last <= RESET_TICKS
                ? inner.getOrDefault(attacker.getUUID(), 0) : 0;
        int next = previous + 1;
        inner.put(attacker.getUUID(), next);
        times.put(attacker.getUUID(), now);
        return next;
    }

    public static boolean isAngry(LivingEntity victim, LivingEntity attacker) {
        Map<UUID, Integer> inner = HITS.get(victim.getUUID());
        Map<UUID, Long> times = LAST_HIT.get(victim.getUUID());
        if (inner == null || times == null) {
            return false;
        }
        Long last = times.get(attacker.getUUID());
        return last != null
                && victim.level().getGameTime() - last <= RESET_TICKS
                && inner.getOrDefault(attacker.getUUID(), 0) > FactionConfig.sameFactionTolerance.get();
    }

    public static void markAngry(LivingEntity victim, LivingEntity attacker) {
        HITS.computeIfAbsent(victim.getUUID(), k -> new HashMap<>())
                .put(attacker.getUUID(), FactionConfig.sameFactionTolerance.get() + 1);
        LAST_HIT.computeIfAbsent(victim.getUUID(), k -> new HashMap<>())
                .put(attacker.getUUID(), victim.level().getGameTime());
    }

    public static void clear() {
        HITS.clear();
        LAST_HIT.clear();
    }
}
