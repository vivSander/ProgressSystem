package com.Landscaper.plugin;

import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;

final class ZoneStrengthHud extends CustomUIHud {
    private static final String UI_PATH = "ZoneStrengthHud.ui";

    ZoneStrengthHud(PlayerRef playerRef) {
        super(playerRef);
    }

    @Override
    protected void build(UICommandBuilder b) {
        b.append(UI_PATH);
    }

    void init() {
        show();
    }

    void updateStrength(String zoneId, String biomeId, float progress, int coins) {
        String prettyZone = formatZoneName(zoneId);
        String prettyBiome = formatZoneName(biomeId);
        UICommandBuilder b = new UICommandBuilder();
        b.set("#ZoneStrengthBar.Value", progress);
        b.set("#ZoneStrengthLabel.Text", "Region: " + prettyZone);
        if (!"Unknown".equals(prettyBiome)) {
            b.set("#ZoneStrengthSubLabel.Text",
                    "Biome: " + prettyBiome + "  Gathering: " + Math.round(progress * 100) + "%");
        } else {
            b.set("#ZoneStrengthSubLabel.Text",
                    "Gathering: " + Math.round(progress * 100) + "%");
        }
        b.set("#ZoneStrengthCoinsLabel.Text", "Coins: " + coins);
        update(false, b);
    }

    void showRegionShop(String zoneId, int coins) {
        String prettyZone = formatZoneName(zoneId);
        UICommandBuilder b = new UICommandBuilder();
        b.append(UI_PATH);
        b.set("#RegionShopTitle.Text", "Region Shop — " + prettyZone);
        b.set("#RegionShopCoins.Text", "Coins: " + coins);
        b.set("#RegionShopPanel.Visible", true);
        update(true, b);
    }

    void hideRegionShop() {
        UICommandBuilder b = new UICommandBuilder();
        b.append(UI_PATH);
        b.set("#RegionShopPanel.Visible", false);
        update(true, b);
    }

    static String formatZoneNameForExternal(String raw) {
        return formatZoneName(raw);
    }

    private static String formatZoneName(String raw) {
        if (raw == null || raw.isBlank()) return "Unknown";
        String cleaned = raw.trim();
        if (cleaned.regionMatches(true, 0, "Zone_", 0, 5)) {
            cleaned = cleaned.substring(5);
        }
        if (cleaned.regionMatches(true, 0, "Biome_", 0, 6)) {
            cleaned = cleaned.substring(6);
        }
        cleaned = cleaned.replace('_', ' ').replace('-', ' ');
        cleaned = cleaned.replaceAll("(?<=[a-z])(?=[A-Z])", " ");
        String[] parts = cleaned.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isBlank()) continue;
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) sb.append(part.substring(1).toLowerCase());
            sb.append(' ');
        }
        String result = sb.toString().trim();
        return result.isEmpty() ? "Unknown" : result;
    }
}
