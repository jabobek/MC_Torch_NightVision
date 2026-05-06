package cz.minicraft.minicrafttorchnv;

import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

public final class MinicraftTorchNV extends JavaPlugin implements Listener {

    private DatabaseManager databaseManager;
    private TorchManager torchManager;
    private FileConfiguration lang;

    @Override
    public void onEnable() {
        getLogger().info("Initializing MinicraftTorchNV...");
        saveDefaultConfig();
        loadLang();

        getLogger().info("Connecting to database...");
        databaseManager = new DatabaseManager(this);
        databaseManager.init();

        getLogger().info("Starting TorchManager...");
        torchManager = new TorchManager(this);
        torchManager.startTask();

        getServer().getPluginManager().registerEvents(this, this);

        if (getCommand("torchvision") != null) {
            getCommand("torchvision").setExecutor((sender, command, label, args) -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("This command is only for players.");
                    return true;
                }

                if (!player.hasPermission(getConfig().getString("permission", "minicrafttorchnv.use"))) {
                    player.sendMessage(getMessage("no-permission"));
                    return true;
                }

                torchManager.toggleState(player);
                return true;
            });
            getLogger().info("Command /torchvision registered.");
        } else {
            getLogger().severe("Command /torchvision NOT found in plugin.yml!");
        }
        getLogger().info("MinicraftTorchNV enabled successfully!");
    }

    @Override
    public void onDisable() {
        if (databaseManager != null) {
            databaseManager.close();
        }
    }

    private void loadLang() {
        File langFile = new File(getDataFolder(), "lang.yml");
        if (!langFile.exists()) {
            saveResource("lang.yml", false);
        }
        lang = YamlConfiguration.loadConfiguration(langFile);
    }

    public String getMessage(String path) {
        String msg = lang.getString(path, path);
        String prefix = lang.getString("prefix", "");
        return ChatColor.translateAlternateColorCodes('&', prefix + msg);
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        // Prefetch data
        torchManager.checkPlayer(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        torchManager.clearCache(event.getPlayer().getUniqueId());
    }
}
