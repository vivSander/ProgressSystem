package com.Landscaper.plugin;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractCommandCollection;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

/**
 * /region shop - show a simple text-based region shop (placeholder).
 */
public final class RegionShopCommand extends AbstractCommandCollection {

    private final AscendantPlugin plugin;

    public RegionShopCommand(AscendantPlugin plugin) {
        super("region", "Region utilities");
        this.plugin = plugin;
        addSubCommand(new RegionShopSubcommand(plugin));
    }

    static final class RegionShopSubcommand extends AbstractPlayerCommand {

        private final AscendantPlugin plugin;

        RegionShopSubcommand(AscendantPlugin plugin) {
            super("shop", "Open the region shop");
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

            AscendantPlugin.LOGGER.atInfo().log("[RegionShop] Open page for %s", playerRef.getUuid());
            player.getPageManager().openCustomPage(ref, store,
                    new RegionShopPage(playerRef, plugin));
        }
    }
}
