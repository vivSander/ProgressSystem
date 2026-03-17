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
import java.util.Map;
import java.util.StringJoiner;

public final class RegionCoinCommand extends AbstractPlayerCommand {

    private final AscendantPlugin plugin;

    public RegionCoinCommand(AscendantPlugin plugin) {
        super("regioncoin", "List or modify coins collected per region");
        this.plugin = plugin;
        setAllowsExtraArguments(true);
    }

    @Override
    protected void execute(@Nonnull CommandContext context,
                           @Nonnull Store<EntityStore> store,
                           @Nonnull Ref<EntityStore> ref,
                           @Nonnull PlayerRef playerRef,
                           @Nonnull World world) {
        Player player = store.getComponent(ref, Player.getComponentType());
        if (player == null) return;

        ZonePlayerState state = plugin.getOrCreateState(playerRef);

        String input = context.getInputString();
        String[] parts = input == null ? new String[0] : input.trim().split("\\s+");
        if (parts.length >= 2) {
            String sub = parts[1].toLowerCase();
            if ("add".equals(sub) || "give".equals(sub)) {
                if (parts.length < 3) {
                    context.sendMessage(Message.raw("Usage: /regioncoin add <amount>"));
                    return;
                }
                int amount = parseAmount(parts[2]);
                if (amount <= 0) {
                    context.sendMessage(Message.raw("Amount must be a positive number."));
                    return;
                }
                state.addCoinsForActiveZone(amount);
                context.sendMessage(Message.raw("Added " + amount + " coin(s). Total: " + state.getCoinsForActiveZone()));
                return;
            }
            if ("set".equals(sub)) {
                if (parts.length < 3) {
                    context.sendMessage(Message.raw("Usage: /regioncoin set <amount>"));
                    return;
                }
                int amount = parseAmount(parts[2]);
                if (amount < 0) {
                    context.sendMessage(Message.raw("Amount must be 0 or more."));
                    return;
                }
                int current = state.getCoinsForActiveZone();
                state.addCoinsForActiveZone(amount - current);
                context.sendMessage(Message.raw("Coins set to " + state.getCoinsForActiveZone() + "."));
                return;
            }
        }
        Map<String, Integer> coins = state.getCoinsByRegion();
        if (coins.isEmpty()) {
            context.sendMessage(Message.raw("No region coins collected yet."));
            return;
        }

        StringJoiner joiner = new StringJoiner(", ");
        for (Map.Entry<String, Integer> entry : coins.entrySet()) {
            String region = ZoneStrengthHud.formatZoneNameForExternal(entry.getKey());
            joiner.add(region + ": " + entry.getValue());
        }

        context.sendMessage(Message.raw("Region coins: " + joiner));
    }

    private static int parseAmount(String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }
}
