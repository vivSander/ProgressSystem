package com.Landscaper.plugin;

import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.WorldMapTracker;

import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

final class ZonePlayerState {
    private final PlayerRef playerRef;
    private final Map<String, Float> progressByRegion = new ConcurrentHashMap<>();
    private final Map<String, Integer> coinsByRegion = new ConcurrentHashMap<>();
    private final Map<String, Integer> totalEarnedByRegion = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> purchasesByRegion = new ConcurrentHashMap<>();
    private final Map<String, Integer> packLevelByRegion = new ConcurrentHashMap<>();

    private volatile String activeZone;
    private volatile ZoneStrengthHud hud;
    private volatile Player player;
    private volatile String lastBiome;
    private volatile String lastZone;
    private volatile String lastHudZone;
    private volatile String lastHudBiome;
    private volatile int lastHudProgressPercent = -1;
    private volatile int lastHudCoins = -1;

    ZonePlayerState(PlayerRef playerRef, String initialZone) {
        this.playerRef = playerRef;
        this.activeZone = initialZone;
        ensureZone(initialZone);
    }

    PlayerRef getPlayerRef() { return playerRef; }

    String getActiveZone() { return activeZone; }

    void setActiveZone(String zoneId) {
        this.activeZone = zoneId;
        ensureZone(zoneId);
    }

    float getProgressForActiveZone() {
        return progressByRegion.getOrDefault(activeZone, 0.0f);
    }

    int getCoinsForActiveZone() {
        return coinsByRegion.getOrDefault(activeZone, 0);
    }

    void addCoinsForActiveZone(int delta) {
        int current = getCoinsForActiveZone();
        int next = Math.max(0, current + delta);
        coinsByRegion.put(activeZone, next);
    }

    void setPlayer(Player player) { this.player = player; }

    void refreshZoneFromPlayer() {
        if (player == null) return;
        WorldMapTracker tracker = player.getWorldMapTracker();
        if (tracker == null) return;

        String biome = tracker.getCurrentBiomeName();
        String zone = extractZoneName(tracker.getCurrentZone());

        if (zone != null && !zone.isBlank()) {
            setActiveZone(zone);
            lastZone = zone;
        } else if (biome != null && !biome.isBlank()) {
            setActiveZone(biome);
            lastZone = biome;
        }

        if (biome != null && !biome.isBlank()) {
            lastBiome = biome;
        }
    }

    void tick(float progressPerSecond, float maxProgress) {
        refreshZoneFromPlayer();
        float current = getProgressForActiveZone();
        float next = current + progressPerSecond;
        if (next >= maxProgress) {
            coinsByRegion.put(activeZone, getCoinsForActiveZone() + 1);
            totalEarnedByRegion.put(activeZone, getTotalEarnedForActiveZone() + 1);
            next = 0.0f;
        }
        progressByRegion.put(activeZone, next);
    }

    boolean shouldUpdateHud() {
        String zone = lastZone;
        String biome = lastBiome;
        int percent = Math.round(getProgressForActiveZone() * 100);
        int coins = getCoinsForActiveZone();

        if (!equalsNullable(zone, lastHudZone)
                || !equalsNullable(biome, lastHudBiome)
                || percent != lastHudProgressPercent
                || coins != lastHudCoins) {
            lastHudZone = zone;
            lastHudBiome = biome;
            lastHudProgressPercent = percent;
            lastHudCoins = coins;
            return true;
        }
        return false;
    }

    Map<String, Integer> getCoinsByRegion() {
        return coinsByRegion;
    }

    int getTotalEarnedForActiveZone() {
        return totalEarnedByRegion.getOrDefault(activeZone, 0);
    }

    int getRegionLevelForActiveZone() {
        int earned = getTotalEarnedForActiveZone();
        if (earned < 3) return 1;
        if (earned < 6) return 2;
        return 3;
    }

    int getPackLevelForActiveZone() {
        return packLevelByRegion.getOrDefault(activeZone, 1);
    }

    void upgradePackLevel() {
        int current = getPackLevelForActiveZone();
        if (current >= 15) return;
        packLevelByRegion.put(activeZone, current + 1);
    }

    boolean isPurchased(String itemId) {
        java.util.Set<String> purchases = purchasesByRegion.get(activeZone);
        return purchases != null && purchases.contains(itemId);
    }

    void markPurchased(String itemId) {
        purchasesByRegion.computeIfAbsent(activeZone,
                id -> ConcurrentHashMap.newKeySet())
                .add(itemId);
    }

    String getLastZoneDisplay() { return lastZone; }
    String getLastBiomeDisplay() { return lastBiome; }

    private static String extractZoneName(Object zoneInfo) {
        if (zoneInfo == null) return null;
        try {
            for (String methodName : new String[] { "getZoneName", "getName", "getId", "getZoneId" }) {
                try {
                    java.lang.reflect.Method m = zoneInfo.getClass().getMethod(methodName);
                    Object v = m.invoke(zoneInfo);
                    if (v instanceof String s && !s.isBlank()) {
                        return s;
                    }
                } catch (NoSuchMethodException ignored) {
                    // try next
                }
            }
            for (String fieldName : new String[] { "zoneName", "name", "id", "zoneId" }) {
                try {
                    java.lang.reflect.Field f = zoneInfo.getClass().getDeclaredField(fieldName);
                    f.setAccessible(true);
                    Object v = f.get(zoneInfo);
                    if (v instanceof String s && !s.isBlank()) {
                        return s;
                    }
                } catch (NoSuchFieldException ignored) {
                    // try next
                }
            }
        } catch (Exception ignored) {
            // fallback below
        }
        String s = zoneInfo.toString();
        return (s == null || s.isBlank()) ? null : s;
    }

    ZoneStrengthHud getHud() { return hud; }

    void setHud(ZoneStrengthHud hud) { this.hud = hud; }

    Properties toProperties() {
        Properties props = new Properties();
        props.setProperty("version", "1");
        if (activeZone != null) {
            props.setProperty("activeZone", activeZone);
        }
        for (Map.Entry<String, Integer> e : coinsByRegion.entrySet()) {
            props.setProperty("coins." + e.getKey(), String.valueOf(e.getValue()));
        }
        for (Map.Entry<String, Float> e : progressByRegion.entrySet()) {
            props.setProperty("progress." + e.getKey(), String.valueOf(e.getValue()));
        }
        for (Map.Entry<String, Integer> e : totalEarnedByRegion.entrySet()) {
            props.setProperty("total." + e.getKey(), String.valueOf(e.getValue()));
        }
        for (Map.Entry<String, Integer> e : packLevelByRegion.entrySet()) {
            props.setProperty("pack." + e.getKey(), String.valueOf(e.getValue()));
        }
        for (Map.Entry<String, Set<String>> e : purchasesByRegion.entrySet()) {
            if (!e.getValue().isEmpty()) {
                props.setProperty("purchases." + e.getKey(), String.join(",", e.getValue()));
            }
        }
        return props;
    }

    void applyProperties(Properties props) {
        if (props == null) return;
        String active = props.getProperty("activeZone");
        if (active != null && !active.isBlank()) {
            this.activeZone = active;
            ensureZone(active);
            this.lastZone = active;
        }
        for (String key : props.stringPropertyNames()) {
            if (key.startsWith("coins.")) {
                String zone = key.substring("coins.".length());
                ensureZone(zone);
                coinsByRegion.put(zone, parseInt(props.getProperty(key), 0));
            } else if (key.startsWith("progress.")) {
                String zone = key.substring("progress.".length());
                ensureZone(zone);
                progressByRegion.put(zone, parseFloat(props.getProperty(key), 0.0f));
            } else if (key.startsWith("total.")) {
                String zone = key.substring("total.".length());
                ensureZone(zone);
                totalEarnedByRegion.put(zone, parseInt(props.getProperty(key), 0));
            } else if (key.startsWith("pack.")) {
                String zone = key.substring("pack.".length());
                ensureZone(zone);
                packLevelByRegion.put(zone, Math.max(1, parseInt(props.getProperty(key), 1)));
            } else if (key.startsWith("purchases.")) {
                String zone = key.substring("purchases.".length());
                ensureZone(zone);
                String raw = props.getProperty(key, "");
                if (!raw.isBlank()) {
                    Set<String> set = purchasesByRegion.computeIfAbsent(zone, z -> ConcurrentHashMap.newKeySet());
                    for (String item : raw.split(",")) {
                        if (!item.isBlank()) set.add(item.trim());
                    }
                }
            }
        }
    }

    private void ensureZone(String zoneId) {
        if (zoneId == null || zoneId.isBlank()) return;
        progressByRegion.putIfAbsent(zoneId, 0.0f);
        coinsByRegion.putIfAbsent(zoneId, 0);
        totalEarnedByRegion.putIfAbsent(zoneId, 0);
        purchasesByRegion.putIfAbsent(zoneId, ConcurrentHashMap.newKeySet());
        packLevelByRegion.putIfAbsent(zoneId, 1);
    }

    private static int parseInt(String raw, int fallback) {
        if (raw == null) return fallback;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static float parseFloat(String raw, float fallback) {
        if (raw == null) return fallback;
        try {
            return Float.parseFloat(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static boolean equalsNullable(String a, String b) {
        if (a == null) return b == null;
        return a.equals(b);
    }
}
