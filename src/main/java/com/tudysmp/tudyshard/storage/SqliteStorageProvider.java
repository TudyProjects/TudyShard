package com.tudysmp.tudyshard.storage;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class SqliteStorageProvider implements StorageProvider {

    private final SqliteDatabase database;

    public SqliteStorageProvider(SqliteDatabase database) {
        this.database = database;
    }

    @Override
    public CompletableFuture<Void> init() {
        return database.run(conn -> {
            try (Statement st = conn.createStatement()) {
                st.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS tudyshard_players (
                            player_uuid    TEXT PRIMARY KEY,
                            player_name    TEXT NOT NULL DEFAULT '',
                            shards         INTEGER NOT NULL DEFAULT 0,
                            online_minutes INTEGER NOT NULL DEFAULT 0
                        )""");
                st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_tudyshard_shards ON tudyshard_players(shards DESC)");
                st.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS tudyshard_kill_cooldowns (
                            killer_uuid  TEXT NOT NULL,
                            victim_uuid  TEXT NOT NULL,
                            last_kill_at INTEGER NOT NULL,
                            PRIMARY KEY (killer_uuid, victim_uuid)
                        )""");
            }
        });
    }

    @Override
    public CompletableFuture<Map<UUID, ShardAccount>> loadAll() {
        return database.supply(conn -> {
            Map<UUID, ShardAccount> map = new HashMap<>();
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT player_uuid, player_name, shards, online_minutes FROM tudyshard_players")) {
                while (rs.next()) {
                    try {
                        UUID uuid = UUID.fromString(rs.getString("player_uuid"));
                        map.put(uuid, new ShardAccount(
                                uuid,
                                rs.getString("player_name"),
                                rs.getLong("shards"),
                                rs.getInt("online_minutes")
                        ));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
            return map;
        });
    }

    @Override
    public CompletableFuture<Void> saveAccount(ShardAccount account) {
        return database.run(conn -> {
            String sql = """
                    INSERT INTO tudyshard_players (player_uuid, player_name, shards, online_minutes)
                    VALUES (?, ?, ?, ?)
                    ON CONFLICT(player_uuid) DO UPDATE SET
                        player_name = excluded.player_name,
                        shards = excluded.shards,
                        online_minutes = excluded.online_minutes""";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, account.uuid().toString());
                ps.setString(2, account.name() != null ? account.name() : "");
                ps.setLong(3, account.shards());
                ps.setInt(4, account.onlineMinutes());
                ps.executeUpdate();
            }
        });
    }

    @Override
    public CompletableFuture<Map<String, Long>> loadAllKillCooldowns() {
        return database.supply(conn -> {
            Map<String, Long> map = new HashMap<>();
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT killer_uuid, victim_uuid, last_kill_at FROM tudyshard_kill_cooldowns")) {
                while (rs.next()) {
                    String key = rs.getString("killer_uuid") + ":" + rs.getString("victim_uuid");
                    map.put(key, rs.getLong("last_kill_at"));
                }
            }
            return map;
        });
    }

    @Override
    public CompletableFuture<Void> saveKillCooldown(UUID killerId, UUID victimId, long timestampMillis) {
        return database.run(conn -> {
            String sql = """
                    INSERT INTO tudyshard_kill_cooldowns (killer_uuid, victim_uuid, last_kill_at)
                    VALUES (?, ?, ?)
                    ON CONFLICT(killer_uuid, victim_uuid) DO UPDATE SET last_kill_at = excluded.last_kill_at""";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, killerId.toString());
                ps.setString(2, victimId.toString());
                ps.setLong(3, timestampMillis);
                ps.executeUpdate();
            }
        });
    }

    @Override
    public void shutdown() {
        database.close();
    }
}
