package com.tamamiou.faction;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(FactionMod.MODID)
public final class FactionMod {
    public static final String MODID = "faction";
    public static final ModConfigSpec SPEC;
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredItem<FactionWandItem> FACTION_WAND =
            ITEMS.registerItem("faction_wand", FactionWandItem::new);

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Faction relation engine").push("factions");
        FactionConfig.enabled = b.comment("Enable faction targeting and anger propagation.").define("enabled", true);
        FactionConfig.targetRange = b.comment("Range in blocks a faction mob scans for enemies.").defineInRange("target_range", 24.0D, 1.0D, 128.0D);
        FactionConfig.angerRadius = b.comment("Range in blocks an attack angers nearby faction members.").defineInRange("anger_radius", 24.0D, 1.0D, 128.0D);
        FactionConfig.sameFactionTolerance = b.comment("Hits a same-faction attacker can deal before the victim's faction retaliates.").defineInRange("same_faction_tolerance", 3, 0, 100);
        FactionConfig.targetMode = b.comment("VANILLA_PLUS_FACTION: keep vanilla targeting and add faction rules. FACTION_ONLY: faction relations decide all mob targets.")
                .define("target_mode", FactionConfig.MODE_VANILLA_PLUS);
        b.pop();
        SPEC = b.build();
    }

    public FactionMod(ModContainer container, IEventBus modBus) {
        ITEMS.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, SPEC);
    }

    public static boolean enabled() {
        return SPEC.isLoaded() ? FactionConfig.enabled.get() : true;
    }
}
