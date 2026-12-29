package com.tudysmp.tudyshard;

import com.tudysmp.tudyshard.command.ShardCommandHandler;
import com.tudysmp.tudyshard.gui.ShardShopGuiService;
import com.tudysmp.tudyshard.hook.ShardPlaceholderExpansion;
import com.tudysmp.tudyshard.listener.ShardListener;
import com.tudysmp.tudyshard.service.MessageService;
import com.tudysmp.tudyshard.service.ShardService;
import com.tudysmp.tudyshard.service.SoundService;
import com.tudysmp.tudyshard.storage.StorageFactory;
import com.tudysmp.tudyshard.storage.StorageProvider;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class TudyShardPlugin extends JavaPlugin {

    private StorageProvider storageProvider;
    private MessageService messageService;
    private ShardService shardService;
    private ShardShopGuiService shopGuiService;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();

        this.messageService = new MessageService(this);
        SoundService soundService = new SoundService(this);
        this.storageProvider = StorageFactory.create(this, "data/tudyshard.db");
        this.shardService = new ShardService(this, storageProvider, messageService, soundService);
        this.shardService.start();

        this.shopGuiService = new ShardShopGuiService(this, shardService, messageService, soundService);

        getServer().getPluginManager().registerEvents(new ShardListener(this, shardService, shopGuiService, messageService, soundService), this);

        ShardCommandHandler handler = new ShardCommandHandler(this, shardService, shopGuiService, messageService);
        for (String cmdName : List.of("shard", "shardshop")) {
            PluginCommand cmd = getCommand(cmdName);
            if (cmd != null) {
                cmd.setExecutor(handler);
                cmd.setTabCompleter(handler);
            }
        }

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new ShardPlaceholderExpansion(shardService).register();
        }

                new com.tudysmp.tudyshard.util.UpdateChecker(this).checkAsync();
getComponentLogger().info(Component.text("TudyShard başarıyla yüklendi! (Depolama: SQLite)", NamedTextColor.LIGHT_PURPLE));
    }

    @Override
    public void onDisable() {
        if (shardService != null) {
            shardService.stop();
        }
        if (storageProvider != null) {
            storageProvider.shutdown();
        }
    }

    public void reloadPluginConfigs() {
        reloadConfig();
        if (messageService != null) {
            messageService.reload();
        }
        if (shopGuiService != null) {
            shopGuiService.reloadShop();
        }
    }

    public long getShards(UUID uuid) {
        return shardService != null ? shardService.getShards(uuid) : 0L;
    }

    public Map<UUID, Long> getAllShards() {
        return shardService != null ? shardService.getAllShards() : Map.of();
    }
}
