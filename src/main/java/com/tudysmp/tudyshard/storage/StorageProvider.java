package com.tudysmp.tudyshard.storage;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface StorageProvider {

    record ShardAccount(UUID uuid, String name, long shards, int onlineMinutes) {}

    CompletableFuture<Void> init();

    CompletableFuture<Map<UUID, ShardAccount>> loadAll();

    CompletableFuture<Void> saveAccount(ShardAccount account);

    CompletableFuture<Map<String, Long>> loadAllKillCooldowns();

    CompletableFuture<Void> saveKillCooldown(UUID killerId, UUID victimId, long timestampMillis);

    void shutdown();
}
