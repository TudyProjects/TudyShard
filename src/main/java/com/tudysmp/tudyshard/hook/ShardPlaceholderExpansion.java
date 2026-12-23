package com.tudysmp.tudyshard.hook;

import com.tudysmp.tudyshard.service.ShardService;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ShardPlaceholderExpansion extends PlaceholderExpansion {

    private final ShardService shardService;

    public ShardPlaceholderExpansion(ShardService shardService) {
        this.shardService = shardService;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "tudyshard";
    }

    @Override
    public @NotNull String getAuthor() {
        return "TudySMP";
    }

    @Override
    public @NotNull String getVersion() {
        return "1.0.0";
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return "0";
        }
        if ("shards".equalsIgnoreCase(params) || "amount".equalsIgnoreCase(params)) {
            return ShardService.formatShards(shardService.getShards(player.getUniqueId()));
        }
        if ("raw".equalsIgnoreCase(params)) {
            return String.valueOf(shardService.getShards(player.getUniqueId()));
        }
        return null;
    }
}
