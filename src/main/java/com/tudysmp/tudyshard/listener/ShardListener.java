package com.tudysmp.tudyshard.listener;

import com.tudysmp.tudyshard.gui.ShardShopGuiService;
import com.tudysmp.tudyshard.service.MessageService;
import com.tudysmp.tudyshard.service.ShardService;
import com.tudysmp.tudyshard.service.SoundService;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class ShardListener implements Listener {

    private final JavaPlugin plugin;
    private final ShardService shardService;
    private final ShardShopGuiService shopGuiService;
    private final MessageService messageService;
    private final SoundService soundService;

    public ShardListener(
            JavaPlugin plugin,
            ShardService shardService,
            ShardShopGuiService shopGuiService,
            MessageService messageService,
            SoundService soundService
    ) {
        this.plugin = plugin;
        this.shardService = shardService;
        this.shopGuiService = shopGuiService;
        this.messageService = messageService;
        this.soundService = soundService;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        shardService.ensurePlayer(event.getPlayer().getUniqueId(), event.getPlayer().getName());
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!plugin.getConfig().getBoolean("kill-reward.enabled", true)) {
            return;
        }
        Player victim = event.getPlayer();
        Player killer = victim.getKiller();
        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        long amount = Math.max(1L, plugin.getConfig().getLong("kill-reward.amount", 1L));
        long cooldownHours = Math.max(1L, plugin.getConfig().getLong("kill-reward.per-victim-cooldown-hours", 24L));
        long cooldownMs = cooldownHours * 3_600_000L;
        if (!shardService.tryClaimKillReward(killer.getUniqueId(), killer.getName(), victim.getUniqueId(), amount, cooldownMs)) {
            return;
        }
        messageService.send(killer, "kill-reward",
                Placeholder.unparsed("victim", victim.getName()),
                Placeholder.unparsed("amount", String.valueOf(amount)));
        soundService.play(killer, "reward");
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
