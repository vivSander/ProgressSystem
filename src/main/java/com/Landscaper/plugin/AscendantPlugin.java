package com.Landscaper.plugin;

import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent;
import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.universe.PlayerRef;

import javax.annotation.Nonnull;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class AscendantPlugin extends JavaPlugin {

    public static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    private static final int TICK_SECONDS = 2;
    private static final float MAX_PROGRESS = 1.0f;
    private static final float PROGRESS_PER_SECOND = 0.002f; // ~500s to coin

    private final Map<UUID, ZonePlayerState> states = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "ZoneStrengthTicker");
                t.setDaemon(true);
                return t;
            });

    public AscendantPlugin(@Nonnull JavaPluginInit init) { super(init); }

    @Override
    protected void setup() {
        LOGGER.atInfo().log("ZoneStrength plugin setup starting...");
        getEventRegistry().registerGlobal(PlayerReadyEvent.class, this::onPlayerReady);
        getEventRegistry().registerGlobal(PlayerDisconnectEvent.class, this::onPlayerDisconnect);
        getCommandRegistry().registerCommand(new ZoneStrengthCommand(this));
        getCommandRegistry().registerCommand(new RegionCoinCommand(this));
        getCommandRegistry().registerCommand(new RegionShopCommand(this));
        scheduler.scheduleAtFixedRate(this::tick, TICK_SECONDS, TICK_SECONDS, TimeUnit.SECONDS);
        LOGGER.atInfo().log("ZoneStrength plugin setup complete.");
    }

    @Override
    public void shutdown() {
        saveAllStates();
        scheduler.shutdownNow();
        states.clear();
    }

    @SuppressWarnings("removal")
    private void onPlayerReady(PlayerReadyEvent event) {
        Player player = event.getPlayer();
        if (player == null) return;
        PlayerRef playerRef = player.getPlayerRef();
        ZonePlayerState state = states.computeIfAbsent(playerRef.getUuid(),
                id -> new ZonePlayerState(playerRef, "default"));
        state.setPlayer(player);
        loadState(playerRef.getUuid(), state);
        ZoneStrengthHud hud = new ZoneStrengthHud(playerRef);
        player.getHudManager().setCustomHud(playerRef, hud);
        hud.init();
        state.setHud(hud);
        hud.updateStrength(state.getLastZoneDisplay(),
                state.getLastBiomeDisplay(),
                state.getProgressForActiveZone(),
                state.getCoinsForActiveZone());
        LOGGER.atInfo().log("[ZoneStrength] HUD initialized for %s", playerRef.getUuid());
    }

    @SuppressWarnings("removal")
    private void onPlayerDisconnect(PlayerDisconnectEvent event) {
        PlayerRef playerRef = event.getPlayerRef();
        if (playerRef == null) return;
        ZonePlayerState state = states.remove(playerRef.getUuid());
        if (state != null) {
            saveState(playerRef.getUuid(), state);
        }
    }

    private void tick() {
        for (ZonePlayerState state : states.values()) {
            state.tick(PROGRESS_PER_SECOND, MAX_PROGRESS);
            ZoneStrengthHud hud = state.getHud();
            if (hud != null && state.shouldUpdateHud()) {
                hud.updateStrength(state.getLastZoneDisplay(),
                        state.getLastBiomeDisplay(),
                        state.getProgressForActiveZone(),
                        state.getCoinsForActiveZone());
            }
        }
    }

    ZonePlayerState getOrCreateState(PlayerRef playerRef) {
        return states.computeIfAbsent(playerRef.getUuid(),
                id -> new ZonePlayerState(playerRef, "default"));
    }

    private void saveAllStates() {
        for (Map.Entry<UUID, ZonePlayerState> entry : states.entrySet()) {
            saveState(entry.getKey(), entry.getValue());
        }
    }

    private void saveState(UUID uuid, ZonePlayerState state) {
        try {
            Path dir = getDataDir();
            Files.createDirectories(dir);
            Path path = dir.resolve(uuid.toString() + ".properties");
            Properties props = state.toProperties();
            try (OutputStream out = Files.newOutputStream(path)) {
                props.store(out, "AscendantPlugin player state");
            }
        } catch (IOException e) {
            LOGGER.atInfo().log("WARN: Failed to save state for %s: %s", uuid, e.getMessage());
        }
    }

    private void loadState(UUID uuid, ZonePlayerState state) {
        try {
            Path dir = getDataDir();
            Path path = dir.resolve(uuid.toString() + ".properties");
            if (!Files.exists(path)) return;
            Properties props = new Properties();
            try (InputStream in = Files.newInputStream(path)) {
                props.load(in);
            }
            state.applyProperties(props);
        } catch (IOException e) {
            LOGGER.atInfo().log("WARN: Failed to load state for %s: %s", uuid, e.getMessage());
        }
    }

    private Path getDataDir() {
        String userDir = System.getProperty("user.dir");
        if (userDir == null || userDir.isBlank()) {
            userDir = ".";
        }
        return Paths.get(userDir, "plugins", "AscendantPlugin", "data");
    }
}
