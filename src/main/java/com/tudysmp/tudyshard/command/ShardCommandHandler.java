package com.tudysmp.tudyshard.command;

import com.tudysmp.tudyshard.TudyShardPlugin;
import com.tudysmp.tudyshard.gui.ShardShopGuiService;
import com.tudysmp.tudyshard.service.MessageService;
import com.tudysmp.tudyshard.service.ShardService;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ShardCommandHandler implements TabExecutor {

    private final TudyShardPlugin plugin;
    private final ShardService shardService;
    private final ShardShopGuiService shopGuiService;
    private final MessageService messageService;

    public ShardCommandHandler(
            TudyShardPlugin plugin,
            ShardService shardService,
            ShardShopGuiService shopGuiService,
            MessageService messageService
    ) {
        this.plugin = plugin;
        this.shardService = shardService;
        this.shopGuiService = shopGuiService;
        this.messageService = messageService;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        String cmd = command.getName().toLowerCase(Locale.ROOT);

        if ("shardshop".equals(cmd)) {
            if (!(sender instanceof Player player)) {
                messageService.send(sender, "only-players");
                return true;
            }
            shopGuiService.openShop(player);
            return true;
        }

        // /shard
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                messageService.send(sender, "only-players");
                return true;
            }
            long shards = shardService.getShards(player.getUniqueId());
            messageService.send(player, "shard-self", Placeholder.unparsed("shards", ShardService.formatShards(shards)));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        if ("reload".equals(sub)) {
            if (!sender.hasPermission("tudyshard.admin")) {
                messageService.send(sender, "no-permission");
                return true;
            }
            plugin.reloadPluginConfigs();
            messageService.send(sender, "reloaded");
            return true;
        }

        if ("ekle".equals(sub) || "add".equals(sub)) {
            if (!sender.hasPermission("tudyshard.admin")) {
                messageService.send(sender, "no-permission");
                return true;
            }
            if (args.length < 3) {
                sender.sendMessage(messageService.parse("<aqua>Kullanım: <white>/shard ekle <oyuncu> <miktar></white></aqua>"));
                return true;
            }
            OfflinePlayer target = resolvePlayer(args[1]);
            if (target == null) {
                messageService.send(sender, "player-not-found", Placeholder.unparsed("target", args[1]));
                return true;
            }
            long amount = parsePositive(args[2]);
            if (amount <= 0) {
                messageService.send(sender, "invalid-amount");
                return true;
            }
            String targetName = target.getName() != null ? target.getName() : args[1];
            long total = shardService.addShards(target.getUniqueId(), targetName, amount);
            messageService.send(sender, "admin-added",
                    Placeholder.unparsed("target", targetName),
                    Placeholder.unparsed("amount", ShardService.formatShards(amount)),
                    Placeholder.unparsed("shards", ShardService.formatShards(total)));
            return true;
        }

        if ("sil".equals(sub) || "remove".equals(sub) || "take".equals(sub)) {
            if (!sender.hasPermission("tudyshard.admin")) {
                messageService.send(sender, "no-permission");
                return true;
            }
            if (args.length < 3) {
                sender.sendMessage(messageService.parse("<aqua>Kullanım: <white>/shard sil <oyuncu> <miktar></white></aqua>"));
                return true;
            }
            OfflinePlayer target = resolvePlayer(args[1]);
            if (target == null) {
                messageService.send(sender, "player-not-found", Placeholder.unparsed("target", args[1]));
                return true;
            }
            long amount = parsePositive(args[2]);
            if (amount <= 0) {
                messageService.send(sender, "invalid-amount");
                return true;
            }
            String targetName = target.getName() != null ? target.getName() : args[1];
            long total = shardService.removeShards(target.getUniqueId(), targetName, amount);
            messageService.send(sender, "admin-removed",
                    Placeholder.unparsed("target", targetName),
                    Placeholder.unparsed("amount", ShardService.formatShards(amount)),
                    Placeholder.unparsed("shards", ShardService.formatShards(total)));
            return true;
        }

        if ("sıfırla".equals(sub) || "sifirla".equals(sub) || "reset".equals(sub)) {
            if (!sender.hasPermission("tudyshard.admin")) {
                messageService.send(sender, "no-permission");
                return true;
            }
            if (args.length < 2) {
                sender.sendMessage(messageService.parse("<aqua>Kullanım: <white>/shard sıfırla <oyuncu></white></aqua>"));
                return true;
            }
            OfflinePlayer target = resolvePlayer(args[1]);
            if (target == null) {
                messageService.send(sender, "player-not-found", Placeholder.unparsed("target", args[1]));
                return true;
            }
            String targetName = target.getName() != null ? target.getName() : args[1];
            shardService.resetShards(target.getUniqueId(), targetName);
            messageService.send(sender, "admin-reset", Placeholder.unparsed("target", targetName));
            return true;
        }

        // /shard <oyuncu>
        OfflinePlayer target = resolvePlayer(args[0]);
        if (target == null) {
            messageService.send(sender, "player-not-found", Placeholder.unparsed("target", args[0]));
            return true;
        }
        String targetName = target.getName() != null ? target.getName() : args[0];
        long shards = shardService.getShards(target.getUniqueId());
        messageService.send(sender, "shard-other",
                Placeholder.unparsed("target", targetName),
                Placeholder.unparsed("shards", ShardService.formatShards(shards)));
        return true;
    }

    private OfflinePlayer resolvePlayer(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online;
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        if (cached != null && (cached.hasPlayedBefore() || cached.isOnline())) {
            return cached;
        }
        return null;
    }

    private long parsePositive(String raw) {
        try {
            long val = Long.parseLong(raw);
            return val > 0 ? val : -1L;
        } catch (NumberFormatException ex) {
            return -1L;
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        if ("shardshop".equalsIgnoreCase(command.getName())) {
            return List.of();
        }
        if (args.length == 1) {
            List<String> list = new ArrayList<>();
            if (sender.hasPermission("tudyshard.admin")) {
                list.addAll(List.of("ekle", "sil", "sıfırla", "reload"));
            }
            for (Player p : Bukkit.getOnlinePlayers()) {
                list.add(p.getName());
            }
            return filter(list, args[0]);
        }
        if (args.length == 2 && sender.hasPermission("tudyshard.admin")) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (List.of("ekle", "add", "sil", "remove", "take", "sıfırla", "sifirla", "reset").contains(sub)) {
                List<String> names = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    names.add(p.getName());
                }
                return filter(names, args[1]);
            }
        }
        if (args.length == 3 && sender.hasPermission("tudyshard.admin")) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (List.of("ekle", "add", "sil", "remove", "take").contains(sub)) {
                return filter(List.of("1", "5", "10", "50", "100"), args[2]);
            }
        }
        return List.of();
    }

    private List<String> filter(List<String> candidates, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String c : candidates) {
            if (c.toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(c);
            }
        }
        return out;
    }
}
