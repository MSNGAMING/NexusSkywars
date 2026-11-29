package dev.nexusdevs.nexusskywars.paper.gui.admin;

import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.arena.Arena;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-game visual setup wand storing state safely in PersistentDataContainer (zero deprecated Metadata API).
 */
public final class ArenaSetupWand implements Listener {
    private final NexusSkywarsPlugin plugin;
    private final NamespacedKey wandKey;
    private final Map<UUID, String> activeArenaEdit = new ConcurrentHashMap<>();
    private final Map<UUID, Location> pos1Map = new ConcurrentHashMap<>();
    private final Map<UUID, Location> pos2Map = new ConcurrentHashMap<>();

    public ArenaSetupWand(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
        this.wandKey = new NamespacedKey(plugin, "arena_setup_wand");
    }

    public void giveWand(Player admin, String arenaId) {
        activeArenaEdit.put(admin.getUniqueId(), arenaId);
        ItemStack wand = plugin.getItemAdapter().buildGuiItem(
                "BLAZE_ROD",
                "<gold><bold>Nexus Arena Wand <gray>(" + arenaId + ")",
                List.of(
                        "<yellow>Left-Click Block: <white>Set Pos 1",
                        "<yellow>Right-Click Block: <white>Set Pos 2",
                        "<aqua>Shift + Right-Click Air: <white>Open Arena Wizard"
                ), Map.of(), true, null, null);
        ItemMeta meta = wand.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(wandKey, PersistentDataType.STRING, arenaId);
            wand.setItemMeta(meta);
        }
        admin.getInventory().addItem(wand);
        plugin.getTextEngine().sendRaw(admin, "<green>Given Arena Setup Wand for <white>" + arenaId + "<green>.");
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        ItemStack item = event.getItem();
        if (item == null || item.getType() != Material.BLAZE_ROD || !item.hasItemMeta()) return;
        String arenaId = item.getItemMeta().getPersistentDataContainer().get(wandKey, PersistentDataType.STRING);
        if (arenaId == null) return;

        Player player = event.getPlayer();
        if (!player.hasPermission("nexusskywars.admin")) return;
        event.setCancelled(true);

        Arena arena = plugin.getArenaManager().getArena(arenaId);
        if (arena == null) return;

        if (player.isSneaking() && (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK)) {
            new ArenaWizardMenu(plugin, player, arenaId).open();
            return;
        }

        Block block = event.getClickedBlock();
        if (block == null) return;
        Location loc = block.getLocation();

        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            pos1Map.put(player.getUniqueId(), loc);
            plugin.getTextEngine().sendRaw(player, "<aqua>Pos 1 set to " + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ());
        } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            pos2Map.put(player.getUniqueId(), loc);
            plugin.getTextEngine().sendRaw(player, "<aqua>Pos 2 set to " + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ());
        }

        Location p1 = pos1Map.get(player.getUniqueId());
        Location p2 = pos2Map.get(player.getUniqueId());
        if (p1 != null && p2 != null && p1.getWorld() != null && p1.getWorld().equals(p2.getWorld())) {
            arena.updateBounds(p1, p2);
            plugin.getArenaManager().saveArena(arena);
            plugin.getTextEngine().sendRaw(player, "<green>Updated bounds for <white>" + arenaId +
                    " <gray>(" + arena.getBounds().chunkColumns().size() + " chunk columns).");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        activeArenaEdit.remove(id);
        pos1Map.remove(id);
        pos2Map.remove(id);
    }
}
