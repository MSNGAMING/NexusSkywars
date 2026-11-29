package dev.nexusdevs.nexusskywars.paper.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import dev.nexusdevs.nexusskywars.core.model.CosmeticDefinition;
import dev.nexusdevs.nexusskywars.core.model.PlayerProfile;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.sql.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SqlStorageManager {
    private final Plugin plugin;
    private HikariDataSource dataSource;
    private boolean mysql;
    private final ExecutorService dbExecutor = Executors.newVirtualThreadPerTaskExecutor();
    private final Map<UUID, CompletableFuture<Void>> playerSaveQueues = new ConcurrentHashMap<>();

    public SqlStorageManager(Plugin plugin) {
        this.plugin = plugin;
    }

    public void initialize(YamlConfiguration cfg) {
        String type = cfg.getString("storage.type", "SQLITE").toUpperCase();
        this.mysql = type.equals("MYSQL") || type.equals("MARIADB");
        HikariConfig hc = new HikariConfig();
        hc.setPoolName("NexusSkywars-Pool");

        if (mysql) {
            String host = cfg.getString("storage.host", "localhost");
            int port = cfg.getInt("storage.port", 3306);
            String db = cfg.getString("storage.database", "nexusskywars");
            hc.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + db + "?useSSL=false&allowPublicKeyRetrieval=true");
            hc.setUsername(cfg.getString("storage.username", "root"));
            hc.setPassword(cfg.getString("storage.password", ""));
            hc.setMaximumPoolSize(cfg.getInt("storage.pool-size", 8));
        } else {
            File dbFile = new File(plugin.getDataFolder(), "nexusskywars.db");
            dbFile.getParentFile().mkdirs();
            hc.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
            hc.setMaximumPoolSize(1);
        }

        try {
            this.dataSource = new HikariDataSource(hc);
            runMigrations();
        } catch (Exception ex) {
            plugin.getLogger().severe("Failed to initialize database pool (" + type + "): " + ex.getMessage());
            this.dataSource = null;
        }
    }

    private void runMigrations() {
        if (dataSource == null) return;
        String[] ddl = {
                "CREATE TABLE IF NOT EXISTS nsw_players (" +
                        "uuid VARCHAR(36) PRIMARY KEY, name VARCHAR(32), version BIGINT DEFAULT 1, " +
                        "coins DOUBLE DEFAULT 0, souls INT DEFAULT 0, xp BIGINT DEFAULT 0, " +
                        "wins INT DEFAULT 0, kills INT DEFAULT 0, deaths INT DEFAULT 0, assists INT DEFAULT 0, " +
                        "games_played INT DEFAULT 0, ranked_rating INT DEFAULT 0, " +
                        "selected_kit VARCHAR(64) DEFAULT 'default', prestige_scheme VARCHAR(32) DEFAULT 'STONE', " +
                        "prestige_emblem VARCHAR(32) DEFAULT 'STAR', unlocked_kits TEXT, favorite_kits TEXT, " +
                        "unlocked_cosmetics TEXT, equipped_cosmetics TEXT, perks_data TEXT, " +
                        "kit_hotbar_layouts TEXT, head_collection TEXT)",
                "CREATE TABLE IF NOT EXISTS nsw_snapshots (" +
                        "uuid VARCHAR(36) PRIMARY KEY, payload TEXT NOT NULL, saved_at BIGINT NOT NULL)"
        };
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            for (String sql : ddl) {
                st.execute(sql);
            }
            ensureColumnExists(c, "nsw_players", "kit_hotbar_layouts", "TEXT");
            ensureColumnExists(c, "nsw_players", "head_collection", "TEXT");
        } catch (SQLException ex) {
            plugin.getLogger().severe("Database migration failed: " + ex.getMessage());
        }
    }

    private void ensureColumnExists(Connection c, String table, String column, String columnDef) throws SQLException {
        DatabaseMetaData meta = c.getMetaData();
        boolean exists = false;
        try (ResultSet rs = meta.getColumns(c.getCatalog(), null, table, column)) {
            if (rs.next()) exists = true;
        }
        if (!exists) {
            try (ResultSet rs = meta.getColumns(c.getCatalog(), null, table.toUpperCase(Locale.ROOT), column.toUpperCase(Locale.ROOT))) {
                if (rs.next()) exists = true;
            }
        }
        if (!exists) {
            try (Statement st = c.createStatement()) {
                st.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + columnDef);
                plugin.getLogger().info("Migrated database table " + table + ": added column " + column);
            }
        }
    }

    public CompletableFuture<PlayerProfile> loadProfile(UUID uuid, String name) {
        return CompletableFuture.supplyAsync(() -> {
            PlayerProfile profile = new PlayerProfile(uuid, name);
            if (dataSource == null || dataSource.isClosed()) return profile;
            String sql = "SELECT * FROM nsw_players WHERE uuid = ?";
            try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        profile.setVersion(rs.getLong("version"));
                        profile.setCoins(rs.getDouble("coins"));
                        profile.setSouls(rs.getInt("souls"));
                        profile.setXp(rs.getLong("xp"));
                        profile.setWins(rs.getInt("wins"));
                        profile.setKills(rs.getInt("kills"));
                        profile.setDeaths(rs.getInt("deaths"));
                        profile.setAssists(rs.getInt("assists"));
                        profile.setGamesPlayed(rs.getInt("games_played"));
                        profile.setRankedRating(rs.getInt("ranked_rating"));
                        profile.setSelectedKit(rs.getString("selected_kit"));
                        profile.setPrestigeScheme(rs.getString("prestige_scheme"));
                        profile.setPrestigeEmblem(rs.getString("prestige_emblem"));
                        decodeCsvInto(rs.getString("unlocked_kits"), profile.getUnlockedKits());
                        decodeCsvInto(rs.getString("favorite_kits"), profile.getFavoriteKits());
                        decodeCsvInto(rs.getString("unlocked_cosmetics"), profile.getUnlockedCosmetics());
                        decodeEquippedCosmetics(rs.getString("equipped_cosmetics"), profile);
                        decodeIntMap(rs.getString("perks_data"), profile.getPerkTiers());
                        decodeKitLayouts(rs.getString("kit_hotbar_layouts"), profile);
                        decodeIntMap(rs.getString("head_collection"), profile.getHeadCollection());
                    }
                }
            } catch (SQLException ex) {
                plugin.getLogger().warning("Failed loading profile " + uuid + ": " + ex.getMessage());
            }
            return profile;
        }, dbExecutor);
    }

    public CompletableFuture<Void> saveProfileQueued(PlayerProfile profile) {
        if (dataSource == null || dataSource.isClosed()) {
            return CompletableFuture.completedFuture(null);
        }
        return playerSaveQueues.compute(profile.getUuid(), (id, prev) -> {
            CompletableFuture<Void> base = (prev == null) ? CompletableFuture.completedFuture(null) : prev.exceptionally(e -> null);
            return base.thenRunAsync(() -> persistProfileSync(profile), dbExecutor);
        });
    }

    private void persistProfileSync(PlayerProfile p) {
        if (dataSource == null || dataSource.isClosed()) return;
        long nextVersion = p.getVersion() + 1;
        String sql = mysql
                ? "INSERT INTO nsw_players (uuid, name, version, coins, souls, xp, wins, kills, deaths, assists, " +
                  "games_played, ranked_rating, selected_kit, prestige_scheme, prestige_emblem, " +
                  "unlocked_kits, favorite_kits, unlocked_cosmetics, equipped_cosmetics, perks_data, " +
                  "kit_hotbar_layouts, head_collection) " +
                  "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) " +
                  "ON DUPLICATE KEY UPDATE name=VALUES(name), version=VALUES(version), coins=VALUES(coins), " +
                  "souls=VALUES(souls), xp=VALUES(xp), wins=VALUES(wins), kills=VALUES(kills), deaths=VALUES(deaths), " +
                  "assists=VALUES(assists), games_played=VALUES(games_played), ranked_rating=VALUES(ranked_rating), " +
                  "selected_kit=VALUES(selected_kit), prestige_scheme=VALUES(prestige_scheme), " +
                  "prestige_emblem=VALUES(prestige_emblem), unlocked_kits=VALUES(unlocked_kits), " +
                  "favorite_kits=VALUES(favorite_kits), unlocked_cosmetics=VALUES(unlocked_cosmetics), " +
                  "equipped_cosmetics=VALUES(equipped_cosmetics), perks_data=VALUES(perks_data), " +
                  "kit_hotbar_layouts=VALUES(kit_hotbar_layouts), head_collection=VALUES(head_collection)"
                : "INSERT OR REPLACE INTO nsw_players (uuid, name, version, coins, souls, xp, wins, kills, deaths, assists, " +
                  "games_played, ranked_rating, selected_kit, prestige_scheme, prestige_emblem, " +
                  "unlocked_kits, favorite_kits, unlocked_cosmetics, equipped_cosmetics, perks_data, " +
                  "kit_hotbar_layouts, head_collection) " +
                  "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";

        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, p.getUuid().toString());
            ps.setString(2, p.getLastKnownName());
            ps.setLong(3, nextVersion);
            ps.setDouble(4, p.getCoins());
            ps.setInt(5, p.getSouls());
            ps.setLong(6, p.getXp());
            ps.setInt(7, p.getWins());
            ps.setInt(8, p.getKills());
            ps.setInt(9, p.getDeaths());
            ps.setInt(10, p.getAssists());
            ps.setInt(11, p.getGamesPlayed());
            ps.setInt(12, p.getRankedRating());
            ps.setString(13, p.getSelectedKit());
            ps.setString(14, p.getPrestigeScheme());
            ps.setString(15, p.getPrestigeEmblem());
            ps.setString(16, String.join(",", p.getUnlockedKits()));
            ps.setString(17, String.join(",", p.getFavoriteKits()));
            ps.setString(18, String.join(",", p.getUnlockedCosmetics()));
            ps.setString(19, encodeEquippedCosmetics(p));
            ps.setString(20, encodeIntMap(p.getPerkTiers()));
            ps.setString(21, encodeKitLayouts(p));
            ps.setString(22, encodeIntMap(p.getHeadCollection()));
            ps.executeUpdate();
            p.setVersion(nextVersion);
        } catch (SQLException ex) {
            plugin.getLogger().warning("Failed saving profile " + p.getUuid() + ": " + ex.getMessage());
        }
    }

    public void saveRawSnapshot(UUID uuid, String payload) {
        if (dataSource == null || dataSource.isClosed()) return;
        CompletableFuture.runAsync(() -> {
            String sql = mysql
                    ? "INSERT INTO nsw_snapshots (uuid, payload, saved_at) VALUES (?,?,?) ON DUPLICATE KEY UPDATE payload=VALUES(payload), saved_at=VALUES(saved_at)"
                    : "INSERT OR REPLACE INTO nsw_snapshots (uuid, payload, saved_at) VALUES (?,?,?)";
            try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, uuid.toString());
                ps.setString(2, payload);
                ps.setLong(3, System.currentTimeMillis());
                ps.executeUpdate();
            } catch (SQLException ex) {
                plugin.getLogger().warning("Failed persisting player state snapshot: " + ex.getMessage());
            }
        }, dbExecutor);
    }

    public CompletableFuture<Optional<String>> consumeRawSnapshot(UUID uuid) {
        if (dataSource == null || dataSource.isClosed()) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return CompletableFuture.supplyAsync(() -> {
            String select = "SELECT payload FROM nsw_snapshots WHERE uuid = ?";
            String delete = "DELETE FROM nsw_snapshots WHERE uuid = ?";
            try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(select)) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String payload = rs.getString("payload");
                        try (PreparedStatement del = c.prepareStatement(delete)) {
                            del.setString(1, uuid.toString());
                            del.executeUpdate();
                        }
                        return Optional.ofNullable(payload);
                    }
                }
            } catch (SQLException ex) {
                plugin.getLogger().warning("Failed loading player state snapshot: " + ex.getMessage());
            }
            return Optional.empty();
        }, dbExecutor);
    }

    public boolean isHealthy() {
        if (dataSource == null || dataSource.isClosed()) return false;
        try (Connection c = dataSource.getConnection()) {
            return c.isValid(2);
        } catch (SQLException ex) {
            return false;
        }
    }

    public void shutdown() {
        dbExecutor.shutdown();
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }

    private void decodeCsvInto(String csv, Set<String> target) {
        if (csv == null || csv.isBlank()) return;
        for (String token : csv.split(",")) {
            if (!token.isBlank()) target.add(token.trim());
        }
    }

    private String encodeEquippedCosmetics(PlayerProfile p) {
        StringBuilder sb = new StringBuilder();
        for (var e : p.getEquippedCosmetics().entrySet()) {
            if (!sb.isEmpty()) sb.append(";");
            sb.append(e.getKey().name()).append("=").append(e.getValue());
        }
        return sb.toString();
    }

    private void decodeEquippedCosmetics(String raw, PlayerProfile p) {
        if (raw == null || raw.isBlank()) return;
        for (String pair : raw.split(";")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                try {
                    p.getEquippedCosmetics().put(CosmeticDefinition.Category.valueOf(kv[0]), kv[1]);
                } catch (IllegalArgumentException ignored) {}
            }
        }
    }

    private String encodeIntMap(Map<String, Integer> map) {
        StringBuilder sb = new StringBuilder();
        for (var e : map.entrySet()) {
            if (!sb.isEmpty()) sb.append(";");
            sb.append(e.getKey()).append("=").append(e.getValue());
        }
        return sb.toString();
    }

    private void decodeIntMap(String raw, Map<String, Integer> target) {
        if (raw == null || raw.isBlank()) return;
        for (String pair : raw.split(";")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                try {
                    target.put(kv[0], Integer.parseInt(kv[1]));
                } catch (NumberFormatException ignored) {}
            }
        }
    }

    private String encodeKitLayouts(PlayerProfile p) {
        StringBuilder sb = new StringBuilder();
        for (var kitEntry : p.getKitHotbarLayouts().entrySet()) {
            if (kitEntry.getValue().isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(";");
            sb.append(kitEntry.getKey()).append(":");
            boolean first = true;
            for (var slotEntry : kitEntry.getValue().entrySet()) {
                if (!first) sb.append(",");
                first = false;
                sb.append(slotEntry.getKey()).append("=").append(slotEntry.getValue());
            }
        }
        return sb.toString();
    }

    private void decodeKitLayouts(String raw, PlayerProfile p) {
        if (raw == null || raw.isBlank()) return;
        for (String kitBlock : raw.split(";")) {
            String[] kitAndSlots = kitBlock.split(":", 2);
            if (kitAndSlots.length != 2 || kitAndSlots[0].isBlank()) continue;
            Map<Integer, Integer> layout = new ConcurrentHashMap<>();
            for (String pair : kitAndSlots[1].split(",")) {
                String[] kv = pair.split("=", 2);
                if (kv.length == 2) {
                    try {
                        layout.put(Integer.parseInt(kv[0]), Integer.parseInt(kv[1]));
                    } catch (NumberFormatException ignored) {}
                }
            }
            if (!layout.isEmpty()) {
                p.getKitHotbarLayouts().put(kitAndSlots[0], layout);
            }
        }
    }
}
