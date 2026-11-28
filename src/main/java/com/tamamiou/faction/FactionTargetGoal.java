package com.tamamiou.faction;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;

public final class FactionTargetGoal extends TargetGoal {
    private LivingEntity target;

    public FactionTargetGoal(Mob mob) {
        super(mob, false);
    }

    @Override
    public boolean canUse() {
        if (!FactionMod.enabled() || mob.level().isClientSide()) {
            return false;
        }
        if (!FactionData.isCombatant(mob)) {
            return false;
        }
        LivingEntity current = mob.getTarget();
        if (current != null && current.isAlive()) {
            return false;
        }
        target = findTarget();
        return target != null;
    }

    @Override
    public void start() {
        mob.setTarget(target);
        super.start();
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity current = mob.getTarget();
        if (current == null || !current.isAlive()) {
            return false;
        }
        if (current instanceof net.minecraft.world.entity.player.Player player
                && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        if (FactionData.relationPriority(mob, current) <= 0 && !FactionAnger.isAngry(mob, current)) {
            return false;
        }
        return mob.distanceToSqr(current) <= searchRangeSq();
    }

    @Override
    public void stop() {
        target = null;
        super.stop();
    }

    private LivingEntity findTarget() {
        double range = FactionConfig.targetRange.get();
        double rangeSq = range * range;
        LivingEntity best = null;
        int bestPriority = 0;
        double bestDistance = Double.MAX_VALUE;

        for (net.minecraft.world.entity.LivingEntity candidate : mob.level().getEntitiesOfClass(
                net.minecraft.world.entity.LivingEntity.class, mob.getBoundingBox().inflate(range),
                e -> e != mob && e.isAlive()
                        && (e instanceof net.minecraft.world.entity.Mob || e instanceof net.minecraft.world.entity.player.Player)
                        && !(e instanceof net.minecraft.world.entity.player.Player player
                        && (player.isCreative() || player.isSpectator()))
                        && FactionData.hasFactions(e))) {
            if (mob.distanceToSqr(candidate) > rangeSq) {
                continue;
            }
            int priority = FactionData.relationPriority(mob, candidate);
            if (priority <= 0) {
                continue;
            }
            double distance = mob.distanceToSqr(candidate);
            if (priority > bestPriority || (priority == bestPriority && distance < bestDistance)) {
                best = candidate;
                bestPriority = priority;
                bestDistance = distance;
            }
        }
        return best;
    }

    private double searchRangeSq() {
        double range = FactionConfig.targetRange.get();
        return range * range;
    }
}
