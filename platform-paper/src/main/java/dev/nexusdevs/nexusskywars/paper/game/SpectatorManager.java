package dev.nexusdevs.nexusskywars.paper.game;

import dev.nexusdevs.nexusskywars.core.model.ArenaBounds;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Strictly isolated Spectator system solving legacy SkyWars leaks:
 * - Hides spectators from all alive players using Paper hideEntity API
 * - Disables collisions, item pickups, and physical block interactions
 * - Equips dedicated hotbar tools (Teleporter, Play Again, Leave)
 */
public final class SpectatorManager {
    private final NexusSkywarsPlugin plugin;
    private final Set<UUID> spectators = ConcurrentHashMap.newKeySet();

    public SpectatorManager(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isSpectator(UUID uuid) {
        return spectators.contains(uuid);
    }

    public void enterSpectator(Player player, GameMatch match) {
        spectators.add(player.getUniqueId());
        plugin.getScheduler().runForEntity(player, () -> {
            player.setGameMode(GameMode.ADVENTURE);
            player.setAllowFlight(true);
            player.setFlying(true);
            player.setCollidable(false);
            player.setCanPickupItems(false);
            player.setInvulnerable(true);
            player.setFireTicks(0);
            for (PotionEffect effect : player.getActivePotionEffects()) {
                player.removePotionEffect(effect.getType());
            }
            var maxHp = player.getAttribute(Attribute.MAX_HEALTH);
            if (maxHp != null) {
                player.setHealth(maxHp.getValue());
            }
            player.getInventory().clear();

            ItemStack tracker = plugin.getItemAdapter().buildGuiItem(
                    "COMPASS", "<aqua><bold>Teleporter <gray>(Right-Click)",
                    List.of("<gray>Click to spectate alive players."), Map.of(), false, null, null);
            ItemStack playAgain = plugin.getItemAdapter().buildGuiItem(
                    "PAPER", "<green><bold>Play Again <gray>(Right-Click)",
                    List.of("<gray>Instantly queue for the next match!"), Map.of(), true, null, null);
            ItemStack leave = plugin.getItemAdapter().buildGuiItem(
                    "RED_BED", "<red><bold>Return to Lobby <gray>(Right-Click)",
                    List.of("<gray>Leave this match."), Map.of(), false, null, null);

            player.getInventory().setItem(0, tracker);
            player.getInventory().setItem(7, playAgain);
            player.getInventory().setItem(8, leave);

            // Hide spectator from all alive players
            for (UUID aliveId : match.getAlivePlayers()) {
                Player alive = Bukkit.getPlayer(aliveId);
                if (alive != null && !alive.getUniqueId().equals(player.getUniqueId())) {
                    plugin.getScheduler().runForEntity(alive, () -> alive.hidePlayer(plugin, player));
                }
            }
            Location specLoc = match.getArena().getSpectatorSpawn();
            if (specLoc == null) {
                ArenaBounds b = match.getArena().getBounds();
                World w = match.getArena().resolveWorld();
                if (b != null && w != null) {
                    specLoc = new Location(w, b.centerX(), b.maxY() - 5.0, b.centerZ());
                }
            }
            if (specLoc != null) {
                player.teleportAsync(specLoc);
            }
        });
    }

    public void exitSpectator(Player player) {
        if (!spectators.remove(player.getUniqueId())) return;
        plugin.getScheduler().runForEntity(player, () -> {
            player.setAllowFlight(false);
            player.setFlying(false);
            player.setCollidable(true);
            player.setCanPickupItems(true);
            player.setInvulnerable(false);
            var maxHp = player.getAttribute(Attribute.MAX_HEALTH);
            if (maxHp != null) maxHp.setBaseValue(20.0);
            for (Player online : Bukkit.getOnlinePlayers()) {
                plugin.getScheduler().runForEntity(online, () -> online.showPlayer(plugin, player));
            }
        });
    }
}
