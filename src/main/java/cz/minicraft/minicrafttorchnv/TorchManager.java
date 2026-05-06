package cz.minicraft.minicrafttorchnv;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class TorchManager {

    private final MinicraftTorchNV plugin;
    private final Map<UUID, Boolean> playerStates = new HashMap<>();
    private final Map<UUID, Boolean> playerNotified = new HashMap<>();

    public TorchManager(MinicraftTorchNV plugin) {
        this.plugin = plugin;
    }

    public void startTask() {
        int interval = plugin.getConfig().getInt("check-interval-ticks", 10);
        Bukkit.getScheduler().runTaskTimer(plugin, this::checkAllPlayers, 0, interval);
    }

    private void checkAllPlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            checkPlayer(player);
        }
    }

    public void checkPlayer(Player player) {
        UUID uuid = player.getUniqueId();
        
        // If not in cache, load from DB
        if (!playerStates.containsKey(uuid)) {
            plugin.getDatabaseManager().getPlayerData(uuid).thenAccept(data -> {
                playerStates.put(uuid, data.enabled);
                playerNotified.put(uuid, data.notified);
                // Re-check on next tick after loading
                Bukkit.getScheduler().runTask(plugin, () -> checkPlayer(player));
            });
            return;
        }

        boolean enabled = playerStates.get(uuid);
        boolean hasPerm = player.hasPermission(plugin.getConfig().getString("permission", "minicrafttorchnv.use"));
        boolean holdingTorch = isHoldingTorch(player);

        if (enabled && hasPerm && holdingTorch) {
            applyNightVision(player);
            if (!playerNotified.getOrDefault(uuid, false)) {
                player.sendMessage(plugin.getMessage("first-use"));
                playerNotified.put(uuid, true);
                plugin.getDatabaseManager().setNotified(uuid, true);
            }
        } else {
            removeNightVisionIfApplied(player);
        }
    }

    private boolean isHoldingTorch(Player player) {
        return player.getInventory().getItemInMainHand().getType() == Material.TORCH ||
               player.getInventory().getItemInOffHand().getType() == Material.TORCH ||
               (player.getInventory().getHelmet() != null && player.getInventory().getHelmet().getType() == Material.TORCH);
    }

    private void applyNightVision(Player player) {
        // Apply for 20 seconds (enough for the interval check to refresh it)
        // ambient=false, particles=false, icon=false
        player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 20 * 20, 0, false, false, false));
    }

    private void removeNightVisionIfApplied(Player player) {
        // We only remove if it's the one we applied (no particles, no icon, not ambient)
        PotionEffect effect = player.getPotionEffect(PotionEffectType.NIGHT_VISION);
        if (effect != null && !effect.hasParticles() && !effect.hasIcon() && !effect.isAmbient()) {
            player.removePotionEffect(PotionEffectType.NIGHT_VISION);
        }
    }

    public void toggleState(Player player) {
        UUID uuid = player.getUniqueId();
        boolean newState = !playerStates.getOrDefault(uuid, true);
        playerStates.put(uuid, newState);
        plugin.getDatabaseManager().setEnabled(uuid, newState);
        
        String msgPath = newState ? "toggle-on" : "toggle-off";
        player.sendMessage(plugin.getMessage(msgPath));
        
        // Immediate check
        checkPlayer(player);
    }
    
    public void clearCache(UUID uuid) {
        playerStates.remove(uuid);
        playerNotified.remove(uuid);
    }
}
