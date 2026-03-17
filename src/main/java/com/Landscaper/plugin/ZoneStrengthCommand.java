package com.Landscaper.plugin;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

/**
 * /zone [set] <zoneId> - set active zone
 * /zone - show current zone and strength
 */
public final class ZoneStrengthCommand extends AbstractPlayerCommand {

    private final AscendantPlugin plugin;

    public ZoneStrengthCommand(AscendantPlugin plugin) {
        super("zone", "Set or show your current zone");
        this.plugin = plugin;
    }

    @Override
    protected void execute(@Nonnull CommandContext context,
                           @Nonnull Store<EntityStore> store,
                           @Nonnull Ref<EntityStore> ref,
                           @Nonnull PlayerRef playerRef,
                           @Nonnull World world) {
        Player player = store.getComponent(ref, Player.getComponentType());
        if (player == null) return;

        String input = context.getInputString();
        String[] parts = input == null ? new String[0] : input.trim().split("\\s+");

        String zoneId = null;
        if (parts.length >= 2) {
            if ("set".equalsIgnoreCase(parts[1]) && parts.length >= 3) {
                zoneId = parts[2];
            } else {
                zoneId = parts[1];
            }
        }

        ZonePlayerState state = plugin.getOrCreateState(playerRef);
        if (zoneId != null && !zoneId.isBlank()) {
            state.setActiveZone(zoneId);
            ZoneStrengthHud hud = state.getHud();
            if (hud != null) {
                hud.updateStrength(state.getLastZoneDisplay(),
                        state.getLastBiomeDisplay(),
                        state.getProgressForActiveZone(),
                        state.getCoinsForActiveZone());
            }
            context.sendMessage(Message.raw("Active zone set to '" + zoneId + "'."));
            return;
        }

        context.sendMessage(Message.raw(
                "Zone: " + state.getActiveZone() +
                " | Gathering: " + Math.round(state.getProgressForActiveZone() * 100) + "%" +
                " | Coins: " + state.getCoinsForActiveZone()));
    }
}
