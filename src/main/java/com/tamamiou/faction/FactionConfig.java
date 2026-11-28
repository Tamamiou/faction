package com.tamamiou.faction;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class FactionConfig {
    public static final String MODE_VANILLA_PLUS = "VANILLA_PLUS_FACTION";
    public static final String MODE_FACTION_ONLY = "FACTION_ONLY";

    public static ModConfigSpec.BooleanValue enabled;
    public static ModConfigSpec.DoubleValue targetRange;
    public static ModConfigSpec.DoubleValue angerRadius;
    public static ModConfigSpec.IntValue sameFactionTolerance;
    public static ModConfigSpec.ConfigValue<String> targetMode;

    private FactionConfig() {
    }
}
