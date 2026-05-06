package cz.minicraft.minicrafttorchnv;

import org.bukkit.plugin.java.JavaPlugin;

import java.sql.*;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class DatabaseManager {

    private final JavaPlugin plugin;
    private Connection connection;

    public DatabaseManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void init() {
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            connection = DriverManager.getConnection("jdbc:sqlite:" + plugin.getDataFolder() + "/database.db");
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE TABLE IF NOT EXISTS player_settings (uuid VARCHAR(36) PRIMARY KEY, enabled BOOLEAN, notified BOOLEAN DEFAULT 0)");
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Could not initialize SQLite database: " + e.getMessage());
        }
    }

    public static class PlayerData {
        public final boolean enabled;
        public final boolean notified;
        public PlayerData(boolean enabled, boolean notified) {
            this.enabled = enabled;
            this.notified = notified;
        }
    }

    public CompletableFuture<PlayerData> getPlayerData(UUID uuid) {
        return CompletableFuture.supplyAsync(() -> {
            try (PreparedStatement ps = connection.prepareStatement("SELECT enabled, notified FROM player_settings WHERE uuid = ?")) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return new PlayerData(rs.getBoolean("enabled"), rs.getBoolean("notified"));
                    }
                }
            } catch (SQLException e) {
                plugin.getLogger().severe("Error querying database for player " + uuid + ": " + e.getMessage());
            }
            return new PlayerData(true, false); // Default values
        });
    }

    public void setEnabled(UUID uuid, boolean enabled) {
        CompletableFuture.runAsync(() -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO player_settings (uuid, enabled) VALUES (?, ?) ON CONFLICT(uuid) DO UPDATE SET enabled = ?")) {
                ps.setString(1, uuid.toString());
                ps.setBoolean(2, enabled);
                ps.setBoolean(3, enabled);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().severe("Error updating enabled state for player " + uuid + ": " + e.getMessage());
            }
        });
    }

    public void setNotified(UUID uuid, boolean notified) {
        CompletableFuture.runAsync(() -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO player_settings (uuid, notified) VALUES (?, ?) ON CONFLICT(uuid) DO UPDATE SET notified = ?")) {
                ps.setString(1, uuid.toString());
                ps.setBoolean(2, notified);
                ps.setBoolean(3, notified);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().severe("Error updating notified state for player " + uuid + ": " + e.getMessage());
            }
        });
    }

    public void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Error closing database connection: " + e.getMessage());
        }
    }
}
