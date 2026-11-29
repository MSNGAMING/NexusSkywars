package dev.nexusdevs.nexusskywars.paper.arena;

import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Built-in Display Entity (TextDisplay) floating chest-refill countdown holograms.
 * Zero required hologram plugin dependencies and 100% Folia RegionScheduler-safe.
 */
public final class HologramDisplayManager {
    private final NexusSkywarsPlugin plugin;
    private final Map<String, List<TextDisplay>> arenaDisplays = new ConcurrentHashMap<>();

    public HologramDisplayManager(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    public void spawnChestHologram(String arenaId, Location chestLoc, String miniText) {
        World w = chestLoc.getWorld();
        if (w == null) return;
        Location holoLoc = chestLoc.clone().add(0.5, 1.35, 0.5);
        plugin.getScheduler().runAtLocation(holoLoc, () -> {
            TextDisplay td = w.spawn(holoLoc, TextDisplay.class, display -> {
                display.text(plugin.getTextEngine().parse(miniText));
                display.setBillboard(Display.Billboard.CENTER);
                display.setBackgroundColor(Color.fromARGB(120, 15, 23, 42));
                display.setSeeThrough(false);
                display.setShadowed(true);
                display.setPersistent(false);
            });
            arenaDisplays.computeIfAbsent(arenaId, k -> new CopyOnWriteArrayList<>()).add(td);
        });
    }

    public void updateArenaHolograms(String arenaId, String miniText) {
        List<TextDisplay> list = arenaDisplays.get(arenaId);
        if (list == null) return;
        for (TextDisplay td : list) {
            if (!td.isValid()) continue;
            plugin.getScheduler().runForEntity(td, () -> td.text(plugin.getTextEngine().parse(miniText)));
        }
    }

    public void clearArenaHolograms(String arenaId) {
        List<TextDisplay> list = arenaDisplays.remove(arenaId);
        if (list == null) return;
        for (TextDisplay td : list) {
            if (td.isValid()) {
                plugin.getScheduler().runForEntity(td, td::remove);
            }
        }
    }
}
