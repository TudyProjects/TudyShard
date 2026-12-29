package com.tudysmp.tudyshard.service;

import com.tudysmp.tudyshard.storage.StorageProvider;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public final class ShardService {

    private final JavaPlugin plugin;
    private final StorageProvider storageProvider;
    private final MessageService messageService;
    private final SoundService soundService;

    private final Map<UUID, StorageProvider.ShardAccount> accounts = new ConcurrentHashMap<>();
    private final Map<String, Long> killCooldowns = new ConcurrentHashMap<>();
    private ScheduledTask playtimeTask;

    public ShardService(
            JavaPlugin plugin,
            StorageProvider storageProvider,
            MessageService messageService,
            SoundService soundService
    ) {
        this.plugin = plugin;
        this.storageProvider = storageProvider;
        this.messageService = messageService;
        this.soundService = soundService;
    }

    public void start() {
        storageProvider.init()
                .thenRun(() -> {
                    storageProvider.loadAll().thenAccept(accounts::putAll);
                    storageProvider.loadAllKillCooldowns().thenAccept(killCooldowns::putAll);
                });

        this.playtimeTask = plugin.getServer().getAsyncScheduler().runAtFixedRate(
                plugin,
                task -> tickPlaytimeMinute(),
                1L,
                1L,
                TimeUnit.MINUTES
        );
    }

    public void stop() {
        if (playtimeTask != null) {
            playtimeTask.cancel();
            playtimeTask = null;
        }
    }

    private void tickPlaytimeMinute() {
        if (!plugin.getConfig().getBoolean("playtime-reward.enabled", true)) {
            return;
        }
        int interval = Math.max(1, plugin.getConfig().getInt("playtime-reward.interval-minutes", 60));
        long rewardAmount = Math.max(1L, plugin.getConfig().getLong("playtime-reward.amount", 1L));

        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();
            String name = player.getName();
            StorageProvider.ShardAccount cur = accounts.getOrDefault(uuid, new StorageProvider.ShardAccount(uuid, name, 0L, 0));
            int nextMinutes = cur.onlineMinutes() + 1;
            long nextShards = cur.shards();
            boolean rewarded = false;
            long gained = 0L;

            if (nextMinutes >= interval) {
                nextMinutes -= interval;
                int mult = resolveMultiplier(player);
                gained = rewardAmount * mult;
                nextShards += gained;
                rewarded = true;
            }

            StorageProvider.ShardAccount updated = new StorageProvider.ShardAccount(uuid, name, nextShards, nextMinutes);
            accounts.put(uuid, updated);
            storageProvider.saveAccount(updated);

            if (rewarded && isShardAlertsEnabled(uuid)) {
                final long finalGained = gained;
                player.getScheduler().run(plugin, t -> {
                    if (player.isOnline()) {
                        messageService.send(player, "playtime-reward", Placeholder.unparsed("amount", String.valueOf(finalGained)));
                        soundService.play(player, "reward");
                    }
                }, null);
            }
        }
    }

    private boolean isShardAlertsEnabled(UUID uuid) {
        org.bukkit.plugin.Plugin settings = Bukkit.getPluginManager().getPlugin("TudySettings");
        if (settings == null || !settings.isEnabled()) {
            return false;
        }
        try {
            java.lang.reflect.Method m = settings.getClass().getMethod("isShardAlertsEnabled", UUID.class);
            Object res = m.invoke(settings, uuid);
            return Boolean.TRUE.equals(res);
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    private int resolveMultiplier(Player player) {
        int best = 1;
        String prefix = "tudyshard.multiplier.";
        for (org.bukkit.permissions.PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            if (!info.getValue()) continue;
            String perm = info.getPermission().toLowerCase(java.util.Locale.ROOT);
            if (perm.startsWith(prefix)) {
                try {
                    best = Math.max(best, Integer.parseInt(perm.substring(prefix.length())));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return best;
    }

    public void ensurePlayer(UUID uuid, String name) {
        accounts.compute(uuid, (k, existing) -> {
            if (existing == null) {
                StorageProvider.ShardAccount created = new StorageProvider.ShardAccount(uuid, name, 0L, 0);
                storageProvider.saveAccount(created);
                return created;
            }
            if (name != null && !name.equals(existing.name())) {
                StorageProvider.ShardAccount renamed = new StorageProvider.ShardAccount(uuid, name, existing.shards(), existing.onlineMinutes());
                storageProvider.saveAccount(renamed);
                return renamed;
            }
            return existing;
        });
    }

    public long getShards(UUID uuid) {
        StorageProvider.ShardAccount acc = accounts.get(uuid);
        return acc != null ? acc.shards() : 0L;
    }

    public static String formatShards(long amount) {
        java.text.DecimalFormat fmt = new java.text.DecimalFormat("#,##0.##");
        if (amount >= 1_000_000_000_000L) {
            return fmt.format(amount / 1_000_000_000_000.0) + "T";
        }
        if (amount >= 1_000_000_000L) {
            return fmt.format(amount / 1_000_000_000.0) + "B";
        }
        if (amount >= 1_000_000L) {
            return fmt.format(amount / 1_000_000.0) + "M";
        }
        if (amount >= 1_000L) {
            return fmt.format(amount / 1_000.0) + "K";
        }
        return String.valueOf(amount);
    }

    public Map<UUID, Long> getAllShards() {
        Map<UUID, Long> snapshot = new HashMap<>(accounts.size());
        for (Map.Entry<UUID, StorageProvider.ShardAccount> entry : accounts.entrySet()) {
            snapshot.put(entry.getKey(), entry.getValue().shards());
        }
        return snapshot;
    }

    public long addShards(UUID uuid, String name, long amount) {
        long safeAdd = Math.max(0L, amount);
        StorageProvider.ShardAccount updated = accounts.compute(uuid, (k, cur) -> {
            long base = cur != null ? cur.shards() : 0L;
            int mins = cur != null ? cur.onlineMinutes() : 0;
            String resolvedName = (name != null && !name.isBlank()) ? name : (cur != null ? cur.name() : "");
            return new StorageProvider.ShardAccount(uuid, resolvedName, base + safeAdd, mins);
        });
        storageProvider.saveAccount(updated);
        return updated.shards();
    }

    public long removeShards(UUID uuid, String name, long amount) {
        long safeSub = Math.max(0L, amount);
        StorageProvider.ShardAccount updated = accounts.compute(uuid, (k, cur) -> {
            long base = cur != null ? cur.shards() : 0L;
            int mins = cur != null ? cur.onlineMinutes() : 0;
            String resolvedName = (name != null && !name.isBlank()) ? name : (cur != null ? cur.name() : "");
            return new StorageProvider.ShardAccount(uuid, resolvedName, Math.max(0L, base - safeSub), mins);
        });
        storageProvider.saveAccount(updated);
        return updated.shards();
    }

    public boolean trySpend(UUID uuid, String name, long cost) {
        if (cost <= 0L) {
            return true;
        }
        final boolean[] ok = {false};
        StorageProvider.ShardAccount updated = accounts.compute(uuid, (k, cur) -> {
            long base = cur != null ? cur.shards() : 0L;
            int mins = cur != null ? cur.onlineMinutes() : 0;
            String resolvedName = (name != null && !name.isBlank()) ? name : (cur != null ? cur.name() : "");
            if (base < cost) {
                return cur;
            }
            ok[0] = true;
            return new StorageProvider.ShardAccount(uuid, resolvedName, base - cost, mins);
        });
        if (ok[0] && updated != null) {
            storageProvider.saveAccount(updated);
        }
        return ok[0];
    }

    public boolean tryClaimKillReward(UUID killerId, String killerName, UUID victimId, long amount, long cooldownMillis) {
        String key = killerId + ":" + victimId;
        long now = System.currentTimeMillis();
        Long last = killCooldowns.get(key);
        if (last != null && (now - last) < cooldownMillis) {
            return false;
        }
        killCooldowns.put(key, now);
        storageProvider.saveKillCooldown(killerId, victimId, now);
        addShards(killerId, killerName, amount);
        return true;
    }

    public void resetShards(UUID uuid, String name) {
        StorageProvider.ShardAccount updated = accounts.compute(uuid, (k, cur) -> {
            int mins = cur != null ? cur.onlineMinutes() : 0;
            String resolvedName = (name != null && !name.isBlank()) ? name : (cur != null ? cur.name() : "");
            return new StorageProvider.ShardAccount(uuid, resolvedName, 0L, mins);
        });
        storageProvider.saveAccount(updated);
    }
}
