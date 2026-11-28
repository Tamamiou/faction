package com.tamamiou.faction;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Set;

@EventBusSubscriber(modid = FactionMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class FactionEvents {
    private FactionEvents() {
    }

    @SubscribeEvent
    public static void addReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new FactionData.FactionReloadListener());
        event.addListener(new FactionData.RelationReloadListener());
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) {
            return;
        }
        if (mob.getPersistentData().getBoolean("faction_goal")) {
            return;
        }
        mob.targetSelector.addGoal(0, new FactionTargetGoal(mob));
        mob.getPersistentData().putBoolean("faction_goal", true);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!FactionMod.enabled() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.tickCount % 20 != 0) {
            return;
        }
        Set<net.minecraft.resources.ResourceLocation> effective = PlayerFactions.effective(player);
        for (FactionDefinition def : FactionData.definitions().values()) {
            if (!def.autoJoin() || effective.contains(def.id())) {
                continue;
            }
            boolean requirements = true;
            for (JoinRequirement requirement : def.joinRequirements()) {
                if (!requirement.test(player)) {
                    requirements = false;
                    break;
                }
            }
            if (!requirements) {
                continue;
            }
            Set<net.minecraft.resources.ResourceLocation> target = FactionData.resolveFactions(Set.of(def.id()));
            if (FactionData.relationPriority(target, effective) > 0) {
                continue;
            }
            if (PlayerFactions.add(player, def.id())) {
                effective = PlayerFactions.effective(player);
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal("你自动加入了阵营 " + def.id()));
            }
        }
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!FactionMod.enabled() || !(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) {
            return;
        }
        LivingEntity target = mob.getTarget();
        if (target != null && (!target.isAlive() || target.isRemoved()
                || (target instanceof Player player && (player.isCreative() || player.isSpectator())))) {
            mob.setTarget(null);
        }
    }

    @SubscribeEvent
    public static void onTargetChange(LivingChangeTargetEvent event) {
        if (!FactionMod.enabled() || !(event.getEntity() instanceof Mob mob)) {
            return;
        }
        LivingEntity target = event.getNewAboutToBeSetTarget();
        if (target == null || target == mob) {
            return;
        }
        if (target instanceof Player player && (player.isCreative() || player.isSpectator())) {
            event.setCanceled(true);
            return;
        }
        boolean factionOnly = FactionConfig.targetMode != null
                && FactionConfig.MODE_FACTION_ONLY.equals(FactionConfig.targetMode.get());
        if (factionOnly) {
            // Entities without a faction keep their vanilla behavior.
            if (!FactionData.hasFactions(mob)) {
                return;
            }
            if (target instanceof Player && !FactionData.hasFactions(target)) {
                return;
            }
            if (FactionData.relationPriority(mob, target) > 0) {
                return;
            }
            if (FactionData.sharesAnyFaction(mob, target) && FactionAnger.isAngry(mob, target)) {
                return;
            }
            event.setCanceled(true);
            return;
        }
        if (FactionData.sharesAnyFaction(mob, target)
                && FactionData.relationPriority(mob, target) <= 0
                && !FactionAnger.isAngry(mob, target)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Post event) {
        if (!FactionMod.enabled() || !(event.getEntity() instanceof Mob victim)) {
            return;
        }
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        DamageSource source = event.getSource();
        Entity sourceEntity = source.getEntity();
        if (!(sourceEntity instanceof LivingEntity attacker) || attacker == victim) {
            return;
        }
        if (attacker instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return;
        }
        if (FactionData.angerFactions(victim).isEmpty()) {
            return;
        }

        boolean sameFaction = FactionData.sharesAnyFaction(attacker, victim);
        boolean enraged = false;
        if (sameFaction) {
            int hits = FactionAnger.increment(victim, attacker);
            if (hits <= FactionConfig.sameFactionTolerance.get()) {
                return;
            }
            enraged = true;
            if (FactionData.isCombatant(victim)) {
                victim.setTarget(attacker);
            }
        }

        double radius = FactionConfig.angerRadius.get();
        for (Mob ally : level.getEntitiesOfClass(
                Mob.class, victim.getBoundingBox().inflate(radius),
                e -> e != victim && e.isAlive() && FactionData.isCombatant(e))) {
            if (!FactionData.sharesAngerFaction(ally, victim)) {
                continue;
            }
            // 同阵营互殴在忍耐次数内不扩散；超过后连盟友一起反击。
            if (!enraged && !(attacker instanceof Player) && FactionData.relationPriority(ally, attacker) <= 0) {
                continue;
            }
            if (enraged) {
                FactionAnger.markAngry(ally, attacker);
            }
            ally.setTarget(attacker);
        }
    }
}
