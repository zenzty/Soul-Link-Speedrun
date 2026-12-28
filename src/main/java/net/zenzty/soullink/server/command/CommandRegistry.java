package net.zenzty.soullink.server.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import java.util.Locale;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.zenzty.soullink.SoulLink;
import net.zenzty.soullink.server.health.SharedStatsHandler;
import net.zenzty.soullink.server.i18n.Translations;
import net.zenzty.soullink.server.manhunt.SpeedrunnerSelectorGui;
import net.zenzty.soullink.server.run.RunManager;
import net.zenzty.soullink.server.run.RunState;
import net.zenzty.soullink.server.settings.Settings;
import net.zenzty.soullink.server.settings.SettingsGui;
import net.zenzty.soullink.server.settings.SettingsInfoGui;

/**
 * Registers all mod commands: /start, /stoprun, /runinfo, /settings, /chaos, /reset
 */
public class CommandRegistry {

    /**
     * Registers all commands for the SoulLink mod.
     */
    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            // /start - Start a new run
            dispatcher.register(Commands.literal("start").executes(CommandRegistry::handleStart));

            // /stoprun - Admin command to stop current run (requires
            // gamemaster permission)
            dispatcher.register(Commands.literal("stoprun")
                    // spotless:off
                    //? if >=26.4 {
                    .requires(Commands.hasPermission(net.minecraft.commands.CommandPermissionLevels.LEVEL_GAMEMASTERS))
                    //?} else {
                    /*.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    *///?}
                    // spotless:on
                    .executes(CommandRegistry::handleStopRun));

            // /runinfo - Display current run info
            dispatcher.register(Commands.literal("runinfo").executes(CommandRegistry::handleRunInfo));

            // /chaos - Open the chaos settings GUI (difficulty, half
            // heart, etc.)
            dispatcher.register(Commands.literal("chaos").executes(CommandRegistry::handleChaos));

            // /settings - Open the info settings GUI (combat log, bug
            // report, commands)
            dispatcher.register(Commands.literal("settings").executes(CommandRegistry::handleSettings));

            // /reset - Manually reset the current run
            dispatcher.register(Commands.literal("reset").executes(CommandRegistry::handleReset));
        });
    }

    private static int handleStart(CommandContext<CommandSourceStack> context) {
        RunManager runManager;
        try {
            runManager = RunManager.getInstance();
        } catch (IllegalStateException e) {
            context.getSource()
                    .sendFailure(Translations.prefixed(context.getSource(), "soullink.command.not_initialized"));
            return 0;
        }

        if (runManager == null) {
            context.getSource()
                    .sendFailure(Translations.prefixed(context.getSource(), "soullink.command.not_initialized"));
            return 0;
        }

        // Manhunt disabled (including pending): start immediately without opening the selector
        if (!Settings.getInstance().isManhuntModeForNextRun()) {
            runManager.startRun();
            return Command.SINGLE_SUCCESS;
        }

        // Manhunt enabled: open the Runner/Hunter selector; startRun is called from the GUI on confirm
        if (context.getSource().getEntity() instanceof ServerPlayer player) {
            SpeedrunnerSelectorGui.open(player);
            return Command.SINGLE_SUCCESS;
        }
        context.getSource()
                .sendFailure(Translations.prefixed(context.getSource(), "soullink.command.manhunt_players_only"));
        return 0;
    }

    private static int handleStopRun(CommandContext<CommandSourceStack> context) {
        RunManager runManager;
        try {
            runManager = RunManager.getInstance();
        } catch (IllegalStateException e) {
            context.getSource()
                    .sendFailure(Translations.prefixed(context.getSource(), "soullink.command.not_initialized"));
            return 0;
        }

        if (runManager == null || !runManager.isRunActive()) {
            context.getSource()
                    .sendFailure(Translations.prefixed(context.getSource(), "soullink.command.no_active_run"));
            return 0;
        }

        runManager.triggerGameOver();

        context.getSource()
                .sendSuccess(() -> Translations.prefixed(context.getSource(), "soullink.command.run_stopped"), false);
        SoulLink.LOGGER.info("Run stopped by {}", context.getSource().getTextName());

        return Command.SINGLE_SUCCESS;
    }

    private static int handleRunInfo(CommandContext<CommandSourceStack> context) {
        RunManager runManager;
        try {
            runManager = RunManager.getInstance();
        } catch (IllegalStateException e) {
            context.getSource()
                    .sendFailure(Translations.prefixed(context.getSource(), "soullink.command.not_initialized"));
            return 0;
        }

        if (runManager == null) {
            context.getSource()
                    .sendFailure(Translations.prefixed(context.getSource(), "soullink.command.not_initialized"));
            return 0;
        }

        String locale = Translations.resolveLocale(context.getSource());
        Component stateComp =
                Translations.component(locale, ChatFormatting.WHITE, getStateKey(runManager.getGameState()));
        Component timeComp = Component.literal(runManager.getFormattedTime()).withStyle(ChatFormatting.WHITE);
        Component healthComp = Component.literal(String.format(Locale.US, "%.1f", SharedStatsHandler.getSharedHealth()))
                .withStyle(ChatFormatting.WHITE);
        Component hungerComp = Component.literal(String.valueOf(SharedStatsHandler.getSharedHunger()))
                .withStyle(ChatFormatting.WHITE);

        Component info =
                Translations.prefixed(locale, "soullink.command.runinfo", stateComp, timeComp, healthComp, hungerComp);

        context.getSource().sendSuccess(() -> info, false);

        return Command.SINGLE_SUCCESS;
    }

    private static String getStateKey(RunState state) {
        return switch (state) {
            case IDLE -> "soullink.state.idle";
            case GENERATING_WORLD -> "soullink.state.generating_world";
            case RUNNING -> "soullink.state.running";
            case GAMEOVER -> "soullink.state.gameover";
        };
    }

    private static int handleChaos(CommandContext<CommandSourceStack> context) {
        if (context.getSource().getEntity() instanceof ServerPlayer player) {
            SettingsGui.open(player);
            return Command.SINGLE_SUCCESS;
        }
        context.getSource().sendFailure(Translations.prefixed(context.getSource(), "soullink.command.players_only"));
        return 0;
    }

    private static int handleSettings(CommandContext<CommandSourceStack> context) {
        if (context.getSource().getEntity() instanceof ServerPlayer player) {
            SettingsInfoGui.open(player);
            return Command.SINGLE_SUCCESS;
        }
        context.getSource().sendFailure(Translations.prefixed(context.getSource(), "soullink.command.players_only"));
        return 0;
    }

    private static int handleReset(CommandContext<CommandSourceStack> context) {
        RunManager runManager;
        try {
            runManager = RunManager.getInstance();
        } catch (IllegalStateException e) {
            context.getSource()
                    .sendFailure(Translations.prefixed(context.getSource(), "soullink.command.not_initialized"));
            return 0;
        }

        if (runManager == null || !runManager.isRunActive()) {
            context.getSource()
                    .sendFailure(Translations.prefixed(context.getSource(), "soullink.command.no_active_run_reset"));
            return 0;
        }

        runManager.triggerGameOver();

        Translations.broadcastPrefixed(runManager.getServer(), "soullink.command.run_reset");
        return Command.SINGLE_SUCCESS;
    }
}
