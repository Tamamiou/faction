package com.tamamiou.faction;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = FactionMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class FactionCommands {
    private FactionCommands() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("faction")
                .executes(FactionCommands::query)
                .then(Commands.literal("query").executes(FactionCommands::query))
                .then(Commands.literal("editor").executes(ctx -> {
                    FactionEditor.open(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("join")
                        .then(Commands.argument("faction", ResourceLocationArgument.id())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        FactionData.factionIds().stream().map(ResourceLocation::toString).toList(), builder))
                                .executes(FactionCommands::join)))
                .then(Commands.literal("leave")
                        .then(Commands.argument("faction", ResourceLocationArgument.id())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        PlayerFactions.direct(ctx.getSource().getPlayerOrException())
                                                .stream().map(ResourceLocation::toString).toList(), builder))
                                .executes(FactionCommands::leave))));
    }

    private static int query(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        Set<ResourceLocation> direct = PlayerFactions.direct(player);
        Set<ResourceLocation> effective = PlayerFactions.effective(player);
        if (effective.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("你当前没有阵营。").withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        List<String> directNames = direct.stream().map(ResourceLocation::toString).sorted().toList();
        List<String> inherited = effective.stream()
                .filter(id -> !direct.contains(id))
                .map(ResourceLocation::toString)
                .sorted()
                .toList();
        ctx.getSource().sendSuccess(() -> Component.literal("你的阵营：").withStyle(ChatFormatting.GOLD), false);
        ctx.getSource().sendSuccess(() -> Component.literal("直接加入：" + String.join(", ", directNames)).withStyle(ChatFormatting.YELLOW), false);
        if (!inherited.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("继承：" + String.join(", ", inherited)).withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }

    private static int join(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ResourceLocation id = ctx.getArgument("faction", ResourceLocation.class);
        FactionDefinition def = FactionData.definition(id);
        if (def == null) {
            ctx.getSource().sendFailure(Component.literal("阵营不存在：" + id));
            return 0;
        }
        Set<ResourceLocation> effective = PlayerFactions.effective(player);
        if (effective.contains(id)) {
            ctx.getSource().sendFailure(Component.literal("你已经在阵营 " + id + " 中。"));
            return 0;
        }
        Set<ResourceLocation> target = FactionData.resolveFactions(Set.of(id));
        int hostile = FactionData.relationPriority(target, effective);
        if (hostile > 0) {
            ctx.getSource().sendFailure(Component.literal("无法加入 " + id + "：与当前阵营存在敌对关系。"));
            return 0;
        }
        for (JoinRequirement requirement : def.joinRequirements()) {
            if (!requirement.test(player)) {
                ctx.getSource().sendFailure(Component.literal("不满足加入条件：" + requirement.describe()));
                return 0;
            }
        }
        PlayerFactions.add(player, id);
        ctx.getSource().sendSuccess(() -> Component.literal("已加入阵营 " + id).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int leave(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ResourceLocation id = ctx.getArgument("faction", ResourceLocation.class);
        if (!PlayerFactions.direct(player).contains(id)) {
            ctx.getSource().sendFailure(Component.literal("你没有直接加入阵营 " + id + "。"));
            return 0;
        }
        PlayerFactions.remove(player, id);
        ctx.getSource().sendSuccess(() -> Component.literal("已退出阵营 " + id).withStyle(ChatFormatting.YELLOW), false);
        return 1;
    }
}
