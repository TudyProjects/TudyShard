package com.tudysmp.tudyshard.listener;

import com.tudysmp.tudyshard.gui.ShardShopGuiService;
import com.tudysmp.tudyshard.service.ShardService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;

public final class ShardListener implements Listener {

    private final ShardService shardService;
    private final ShardShopGuiService shopGuiService;

    public ShardListener(ShardService shardService, ShardShopGuiService shopGuiService) {
        this.shardService = shardService;
        this.shopGuiService = shopGuiService;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        shardService.ensurePlayer(event.getPlayer().getUniqueId(), event.getPlayer().getName());
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof ShardShopGuiService.ShopHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ShardShopGuiService.ShopHolder holder)) {
            return;
        }
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getInventory())) {
            return;
        }

        ShardShopGuiService.ShopItem item = holder.slotItems().get(event.getSlot());
        if (item != null) {
            player.closeInventory();
            shopGuiService.openConfirmDialog(player, item);
        }
    }
}
