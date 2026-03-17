package com.Landscaper.plugin;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.inventory.Inventory;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.inventory.transaction.ItemStackTransaction;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.StringJoiner;
import java.util.concurrent.ThreadLocalRandom;

final class RegionShopPage extends InteractiveCustomUIPage<RegionShopPage.ShopEventData> {
    private final AscendantPlugin plugin;
    private final PlayerRef playerRef;

    RegionShopPage(PlayerRef playerRef, AscendantPlugin plugin) {
        super(playerRef, CustomPageLifetime.CanDismiss, ShopEventData.CODEC);
        this.plugin = plugin;
        this.playerRef = playerRef;
    }

    @Override
    public void build(Ref<EntityStore> ref,
                      UICommandBuilder b,
                      UIEventBuilder events,
                      Store<EntityStore> store) {
        b.append("RegionShopPage.ui");
        ZonePlayerState state = plugin.getOrCreateState(playerRef);
        applyShopState(b, state);

        events.addEventBinding(CustomUIEventBindingType.Activating, "#BuyPackButton",
                EventData.of("Action", "open_pack"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#UpgradePackButton",
                EventData.of("Action", "upgrade_pack"), false);
    }

    @Override
    public void handleDataEvent(Ref<EntityStore> ref,
                                Store<EntityStore> store,
                                ShopEventData data) {
        if (data == null || data.action == null) return;
        Player player = store.getComponent(ref, Player.getComponentType());
        if (player == null) return;

        ZonePlayerState state = plugin.getOrCreateState(playerRef);
        switch (data.action) {
            case "open_pack" -> openPack(player, ref, store, state);
            case "upgrade_pack" -> upgradePack(player, ref, store, state);
            default -> { }
        }
    }

    private void openPack(Player player,
                          Ref<EntityStore> ref,
                          Store<EntityStore> store,
                          ZonePlayerState state) {
        int level = state.getPackLevelForActiveZone();
        int cost = getOpenPackCost(level);
        int coins = state.getCoinsForActiveZone();
        if (coins < cost) {
            player.sendMessage(Message.raw("Not enough coins. Need " + cost + "."));
            return;
        }

        state.addCoinsForActiveZone(-cost);
        PackGrantResult grantResult = grantDiscoveryPack(player, level);
        player.sendMessage(Message.raw("Discovery Pack Lv." + level + " opened."));
        if (!grantResult.summary.isBlank()) {
            player.sendMessage(Message.raw("Received: " + grantResult.summary));
        }
        if (grantResult.hadRemainder) {
            player.sendMessage(Message.raw("Inventory full: some items could not be added."));
        }

        refreshPage(player, ref, store, state);
    }

    private void upgradePack(Player player,
                             Ref<EntityStore> ref,
                             Store<EntityStore> store,
                             ZonePlayerState state) {
        int level = state.getPackLevelForActiveZone();
        if (level >= 15) {
            player.sendMessage(Message.raw("Discovery Pack is already max level."));
            return;
        }

        int cost = getUpgradeCost(level);
        int coins = state.getCoinsForActiveZone();
        if (coins < cost) {
            player.sendMessage(Message.raw("Not enough coins. Need " + cost + "."));
            return;
        }

        state.addCoinsForActiveZone(-cost);
        state.upgradePackLevel();
        player.sendMessage(Message.raw("Discovery Pack upgraded to Lv." + state.getPackLevelForActiveZone() + "."));
        refreshPage(player, ref, store, state);
    }

    private void applyShopState(UICommandBuilder b, ZonePlayerState state) {
        String region = ZoneStrengthHud.formatZoneNameForExternal(state.getLastZoneDisplay());
        int coins = state.getCoinsForActiveZone();
        int level = state.getPackLevelForActiveZone();

        b.set("#ShopTitle.Text", "Region Shop - " + region);
        b.set("#ShopRegion.Text", "Region: " + region);
        b.set("#ShopLevel.Text", "Discovery Pack Level: " + level + "/15");
        b.set("#ShopCoins.Text", "Coins: " + coins);

        int openCost = getOpenPackCost(level);
        int upgradeCost = getUpgradeCost(level);

        b.set("#ShopPackCost.Text", "Open Cost: " + openCost + " coin(s)");
        b.set("#ShopPackUpgradeCost.Text", "Upgrade Cost: " + upgradeCost + " coin(s)");

        String openLabel = coins >= openCost ? "Open Pack" : "Need Coins";
        String upgradeLabel = level >= 15 ? "Max Level"
                : (coins >= upgradeCost ? "Upgrade" : "Need Coins");

        b.set("#BuyPackLabel.Text", openLabel);
        b.set("#UpgradePackLabel.Text", upgradeLabel);
    }

    private void refreshPage(Player player,
                             Ref<EntityStore> ref,
                             Store<EntityStore> store,
                             ZonePlayerState state) {
        // Re-open the page to refresh UI state, since Custom UI pages don't support direct updates.
        player.getPageManager().openCustomPage(ref, store,
                new RegionShopPage(playerRef, plugin));
    }

    private static int getOpenPackCost(int level) {
        // Every 3 levels, cost increases by 1: 1-3 ->1, 4-6 ->2, 7-9 ->3, 10-12 ->4, 13-15 ->5
        return 1 + ((Math.max(1, level) - 1) / 3);
    }

    private static int getUpgradeCost(int level) {
        // Scaling upgrade cost: level 1->2 = 3 coins, then +1 each level.
        return 2 + Math.max(1, level);
    }

    private PackGrantResult grantDiscoveryPack(Player player, int level) {
        Inventory inventory = player.getInventory();
        if (inventory == null) {
            return new PackGrantResult("", true);
        }

        CombinedItemContainer combined = inventory.getCombinedHotbarFirst();
        List<PackItem> items = buildPackItems(level);
        StringJoiner joiner = new StringJoiner(", ");
        boolean hadRemainder = false;

        for (PackItem item : items) {
            if (item.quantity <= 0) {
                continue;
            }
            ItemStackTransaction tx = combined.addItemStack(new ItemStack(item.itemId, item.quantity));
            ItemStack remainder = tx.getRemainder();
            int remainderQuantity = remainder == null ? 0 : remainder.getQuantity();
            int grantedQuantity = Math.max(0, item.quantity - remainderQuantity);
            if (grantedQuantity > 0) {
                joiner.add(item.label + " x" + grantedQuantity);
            }
            if (remainder != null && !remainder.isEmpty()) {
                hadRemainder = true;
            }
        }

        return new PackGrantResult(joiner.toString(), hadRemainder);
    }

    private static List<PackItem> buildPackItems(int level) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        List<PackItem> items = new ArrayList<>();

        int commonPicks = 2 + (level / 4); // 2..5
        addRandomFromPool(items, COMMON_POOL, commonPicks, rng);

        if (level >= 3) {
            int uncommonPicks = 1 + (level / 6); // 1..3
            addRandomFromPool(items, UNCOMMON_POOL, uncommonPicks, rng);
        }

        if (level >= 5) {
            double rareChance = Math.min(0.06 + (level * 0.015), 0.28);
            if (rng.nextDouble() < rareChance) {
                addRandomFromPool(items, RARE_POOL, 1, rng);
            }
            if (level >= 10 && rng.nextDouble() < 0.12) {
                addRandomFromPool(items, RARE_POOL, 1, rng);
            }
        }

        return items;
    }

    private static void addRandomFromPool(List<PackItem> out,
                                          PackItemDef[] pool,
                                          int picks,
                                          ThreadLocalRandom rng) {
        if (pool.length == 0 || picks <= 0) return;
        List<PackItemDef> list = new ArrayList<>(Arrays.asList(pool));
        Collections.shuffle(list, rng);
        int count = Math.min(picks, list.size());
        for (int i = 0; i < count; i++) {
            out.add(list.get(i).toItem(rng));
        }
    }

    private static final PackItemDef[] COMMON_POOL = new PackItemDef[] {
            new PackItemDef("Wood_Oak_Trunk", "Oak Log", 1, 1),
            new PackItemDef("Wood_Birch_Trunk", "Birch Log", 1, 1),
            new PackItemDef("Wood_Beech_Trunk", "Beech Log", 1, 1),
            new PackItemDef("Wood_Redwood_Trunk", "Redwood Log", 1, 1),
            new PackItemDef("Wood_Cedar_Trunk", "Cedar Log", 1, 1),
            new PackItemDef("Wood_Azure_Trunk", "Azure Log", 1, 1),
            new PackItemDef("Ingredient_Stick", "Stick", 2, 6),
            new PackItemDef("Ingredient_Fibre", "Plant Fiber", 2, 6),
            new PackItemDef("Plant_Fruit_Apple", "Apple", 1, 3),
            new PackItemDef("Plant_Fruit_Berries_Red", "Red Berries", 1, 3),
            new PackItemDef("Ore_Copper", "Copper Ore", 1, 3),
            new PackItemDef("Ore_Iron", "Iron Ore", 1, 2),
            new PackItemDef("Rock_Gem_Emerald", "Emerald", 1, 1)
    };

    private static final PackItemDef[] UNCOMMON_POOL = new PackItemDef[] {
            new PackItemDef("Ore_Silver", "Silver Ore", 1, 2),
            new PackItemDef("Ore_Gold", "Gold Ore", 1, 2),
            new PackItemDef("Ore_Cobalt", "Cobalt Ore", 1, 2),
            new PackItemDef("Ore_Thorium", "Thorium Ore", 1, 2),
            new PackItemDef("Rock_Gem_Ruby", "Ruby", 1, 1),
            new PackItemDef("Rock_Gem_Sapphire", "Sapphire", 1, 1),
            new PackItemDef("Ingredient_Bar_Iron", "Iron Bar", 1, 2),
            new PackItemDef("Ingredient_Bar_Copper", "Copper Bar", 1, 2)
    };

    private static final PackItemDef[] RARE_POOL = new PackItemDef[] {
            new PackItemDef("Tool_Pickaxe_Copper", "Copper Pickaxe", 1, 1),
            new PackItemDef("Tool_Pickaxe_Iron", "Iron Pickaxe", 1, 1),
            new PackItemDef("Tool_Pickaxe_Cobalt", "Cobalt Pickaxe", 1, 1),
            new PackItemDef("Tool_Pickaxe_Thorium", "Thorium Pickaxe", 1, 1),
            new PackItemDef("Tool_Pickaxe_Mithril", "Mithril Pickaxe", 1, 1),
            new PackItemDef("Tool_Pickaxe_Adamantite", "Adamantite Pickaxe", 1, 1),
            new PackItemDef("Tool_Hatchet_Iron", "Iron Hatchet", 1, 1),
            new PackItemDef("Tool_Shovel_Iron", "Iron Shovel", 1, 1),
            new PackItemDef("Tool_Watering_Can", "Watering Can", 1, 1)
    };

    private static final class PackItem {
        private final String itemId;
        private final int quantity;
        private final String label;

        private PackItem(String itemId, int quantity, String label) {
            this.itemId = itemId;
            this.quantity = quantity;
            this.label = label;
        }
    }

    private static final class PackItemDef {
        private final String itemId;
        private final String label;
        private final int minQuantity;
        private final int maxQuantity;

        private PackItemDef(String itemId, String label, int minQuantity, int maxQuantity) {
            this.itemId = itemId;
            this.label = label;
            this.minQuantity = Math.max(0, minQuantity);
            this.maxQuantity = Math.max(this.minQuantity, maxQuantity);
        }

        private PackItem toItem(ThreadLocalRandom rng) {
            int qty = minQuantity;
            if (maxQuantity > minQuantity) {
                qty = rng.nextInt(minQuantity, maxQuantity + 1);
            }
            return new PackItem(itemId, qty, label);
        }
    }

    private static final class PackGrantResult {
        private final String summary;
        private final boolean hadRemainder;

        private PackGrantResult(String summary, boolean hadRemainder) {
            this.summary = summary;
            this.hadRemainder = hadRemainder;
        }
    }

    static final class ShopEventData {
        static final BuilderCodec<ShopEventData> CODEC =
                BuilderCodec.builder(ShopEventData.class, ShopEventData::new)
                        .append(new KeyedCodec<>("Action", Codec.STRING),
                                (d, v) -> d.action = v, d -> d.action)
                        .add()
                        .build();

        String action;
    }
}


