package net.zenzty.soullink.server.run;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.zenzty.soullink.SoulLink;
import net.zenzty.soullink.server.i18n.Translations;

/**
 * Manages the speedrun timer including start, stop, pause, and time formatting. Tracks player input
 * to start the timer on first movement.
 */
public class TimerService {

    private long startTimeMillis;
    private long elapsedTimeMillis;
    private boolean timerRunning;
    private boolean timerStartedThisRun;

    // Timer start: wait for player input (movement or camera)
    private boolean waitingForInput;
    private final Map<UUID, InitialPose> trackedPoses = new HashMap<>();

    private record InitialPose(double x, double z, float yaw, float pitch) {

        static InitialPose of(ServerPlayer player) {
            return new InitialPose(player.getX(), player.getZ(), player.getYRot(), player.getXRot());
        }

        boolean hasChanged(ServerPlayer player) {
            double dx = Math.abs(player.getX() - x);
            double dz = Math.abs(player.getZ() - z);
            float dYaw = Math.abs(player.getYRot() - yaw) % 360.0f;
            float dPitch = Math.abs(player.getXRot() - pitch);
            if (dYaw > 180.0f) {
                dYaw = 360.0f - dYaw;
            }
            return dx > 0.05 || dz > 0.05 || dYaw > 1.0f || dPitch > 1.0f;
        }
    }

    /**
     * Resets the timer state for a new run.
     */
    public void reset() {
        timerStartedThisRun = false;
        timerRunning = false;
        waitingForInput = false;
        trackedPoses.clear();
        elapsedTimeMillis = 0;
        startTimeMillis = 0;
    }

    public void restore(long elapsedMillis, boolean started, boolean running) {
        trackedPoses.clear();
        waitingForInput = false;
        elapsedTimeMillis = Math.max(0, elapsedMillis);
        timerStartedThisRun = started;
        if (started && running) {
            startTimeMillis = System.currentTimeMillis() - elapsedTimeMillis;
            timerRunning = true;
        } else {
            startTimeMillis = 0;
            timerRunning = false;
        }
    }

    /**
     * Starts waiting for player input to begin the timer.
     *
     * @param player The player to track for input
     */
    public void beginWaitingForInput(ServerPlayer player) {
        if (player == null || timerStartedThisRun) {
            return;
        }
        waitingForInput = true;
        trackedPoses.put(player.getUUID(), InitialPose.of(player));
    }

    /**
     * Stops the game timer.
     */
    public void stop() {
        if (timerRunning) {
            elapsedTimeMillis = System.currentTimeMillis() - startTimeMillis;
            timerRunning = false;
        }
    }

    /**
     * Gets the current elapsed time in milliseconds.
     */
    public long getElapsedTimeMillis() {
        if (timerRunning) {
            long elapsed = System.currentTimeMillis() - startTimeMillis;
            return Math.max(0, elapsed);
        }
        return elapsedTimeMillis;
    }

    /**
     * Formats the elapsed time as HH:MM:SS.
     */
    public String getFormattedTime() {
        long elapsed = getElapsedTimeMillis();
        long seconds = (elapsed / 1000) % 60;
        long minutes = (elapsed / (1000 * 60)) % 60;
        long hours = (elapsed / (1000 * 60 * 60));
        return String.format("%02d:%02d:%02d", hours, minutes, seconds);
    }

    /**
     * Called every server tick to check for input and update timer display.
     *
     * @param server The Minecraft server
     * @param isInRunCheck Function to check if a player is in the run
     * @param skipActionBarFor When this returns true for a player, the action bar (timer or ready
     *        message) is not sent so other messages (e.g. compass tracking in Manhunt) can stay
     *        visible
     * @return true if timer is running, false otherwise
     */
    public boolean tick(
            MinecraftServer server, Predicate<ServerPlayer> isInRunCheck, Predicate<ServerPlayer> skipActionBarFor) {
        // Wait for player input (movement or camera) to start timer
        if (waitingForInput) {
            if (checkForInput(server, isInRunCheck)) {
                // Player moved or looked around - START THE TIMER!
                waitingForInput = false;
                timerStartedThisRun = true;
                startTimeMillis = System.currentTimeMillis();
                timerRunning = true;
                trackedPoses.clear();
                SoulLink.LOGGER.info("Player input detected! Timer started at 00:00:00");
            } else {
                if (server.getTickCount() % 10 == 0) {
                    Translations.broadcastOverlay(
                            server,
                            player -> isInRunCheck.test(player) && !skipActionBarFor.test(player),
                            locale -> Component.empty()
                                    .append(Component.literal("00:00:00").withStyle(ChatFormatting.WHITE))
                                    .append(Component.literal(" - ").withStyle(ChatFormatting.GRAY))
                                    .append(Translations.component(
                                            locale, ChatFormatting.GRAY, "soullink.run.move_to_start")));
                }
            }
            return false;
        }

        if (!timerRunning) {
            return false;
        }

        // Update action bar every 10 ticks (0.5 seconds) for performance
        if (server.getTickCount() % 10 == 0) {
            Component actionBarText = Component.literal(getFormattedTime()).withStyle(ChatFormatting.WHITE);

            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (isInRunCheck.test(player) && !skipActionBarFor.test(player)) {
                    player.sendOverlayMessage(actionBarText);
                }
            }
        }

        return true;
    }

    /**
     * Check if any tracked player has moved or looked around to start the timer.
     */
    private boolean checkForInput(MinecraftServer server, Predicate<ServerPlayer> isInRunCheck) {
        Iterator<Map.Entry<UUID, InitialPose>> iterator =
                trackedPoses.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, InitialPose> entry = iterator.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || player.hasDisconnected() || !isInRunCheck.test(player)) {
                iterator.remove();
                continue;
            }
            if (entry.getValue().hasChanged(player)) {
                return true;
            }
        }
        return false;
    }

    public boolean isRunning() {
        return timerRunning;
    }

    public boolean isWaitingForInput() {
        return waitingForInput;
    }

    public boolean hasStartedThisRun() {
        return timerStartedThisRun;
    }
}
