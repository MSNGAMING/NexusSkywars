package dev.nexusdevs.nexusskywars.paper.arena;

import dev.nexusdevs.nexusskywars.api.model.ChestTier;
import dev.nexusdevs.nexusskywars.api.model.CombatProfile;
import dev.nexusdevs.nexusskywars.api.model.GameModeType;
import dev.nexusdevs.nexusskywars.core.model.ArenaBounds;
import dev.nexusdevs.nexusskywars.core.model.ChunkColumnKey;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class ArenaManager {
    private final NexusSkywarsPlugin plugin;
    private final File arenasDir;
    private final Map<String, Arena> arenas = new ConcurrentHashMap<>();

    public ArenaManager(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
        this.arenasDir = new File(plugin.getDataFolder(), "arenas");
        this.arenasDir.mkdirs();
    }

    public void loadAll() {
        arenas.clear();
        File[] files = arenasDir.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) return;
        for (File f : files) {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(f);
            String id = yaml.getString("id", f.getName().replace(".yml", ""));
            String worldKey = yaml.getString("world-key", "minecraft:overworld");
            Arena arena = new Arena(id, worldKey);
            arena.setDisplayName(yaml.getString("display-name", id));
            arena.setEnabled(yaml.getBoolean("enabled", false));
            arena.setMinPlayers(yaml.getInt("min-players", 2));
            arena.setMaxPlayers(yaml.getInt("max-players", 12));
            arena.setVoidY(yaml.getInt("void-y", 0));
            arena.setHeightLimitY(yaml.getInt("height-limit-y", 220));
            try {
                arena.setMode(GameModeType.valueOf(yaml.getString("mode", "SOLO_NORMAL")));
            } catch (IllegalArgumentException ignored) {}
            try {
                arena.setCombatProfile(CombatProfile.valueOf(yaml.getString("combat-profile", "MODERN")));
            } catch (IllegalArgumentException ignored) {}

            if (yaml.contains("bounds.minX")) {
                arena.setBounds(new ArenaBounds(
                        worldKey,
                        yaml.getInt("bounds.minX"), yaml.getInt("bounds.minY"), yaml.getInt("bounds.minZ"),
                        yaml.getInt("bounds.maxX"), yaml.getInt("bounds.maxY"), yaml.getInt("bounds.maxZ")
                ));
            }
            World world = arena.resolveWorld();
            if (world != null) {
                if (yaml.contains("spectator-spawn")) {
                    arena.setSpectatorSpawn(deserializeLoc(world, yaml.getString("spectator-spawn")));
                }
                for (String s : yaml.getStringList("island-spawns")) {
                    Location loc = deserializeLoc(world, s);
                    if (loc != null) arena.getIslandSpawns().add(loc);
                }
                for (String c : yaml.getStringList("chests")) {
                    String[] parts = c.split("\\|");
                    if (parts.length == 2) {
                        Location loc = deserializeLoc(world, parts[0]);
                        if (loc != null) {
                            try {
                                arena.getClassifiedChests().put(loc, ChestTier.valueOf(parts[1].toUpperCase()));
                            } catch (IllegalArgumentException ignored) {}
                        }
                    }
                }
            }
            arenas.put(id, arena);
        }
    }

    public Arena createArena(String id, World world) {
        Arena arena = new Arena(id, world.getKey().toString());
        arenas.put(id, arena);
        saveArena(arena);
        return arena;
    }

    public void saveArena(Arena a) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", a.getId());
        yaml.set("display-name", a.getDisplayName());
        yaml.set("world-key", a.getWorldKey());
        yaml.set("mode", a.getMode().name());
        yaml.set("combat-profile", a.getCombatProfile().name());
        yaml.set("enabled", a.isEnabled());
        yaml.set("min-players", a.getMinPlayers());
        yaml.set("max-players", a.getMaxPlayers());
        yaml.set("void-y", a.getVoidY());
        yaml.set("height-limit-y", a.getHeightLimitY());

        if (a.getBounds() != null) {
            ArenaBounds b = a.getBounds();
            yaml.set("bounds.minX", b.minX());
            yaml.set("bounds.minY", b.minY());
            yaml.set("bounds.minZ", b.minZ());
            yaml.set("bounds.maxX", b.maxX());
            yaml.set("bounds.maxY", b.maxY());
            yaml.set("bounds.maxZ", b.maxZ());
        }
        if (a.getSpectatorSpawn() != null) {
            yaml.set("spectator-spawn", serializeLoc(a.getSpectatorSpawn()));
        }
        List<String> spawns = new ArrayList<>();
        for (Location loc : a.getIslandSpawns()) spawns.add(serializeLoc(loc));
        yaml.set("island-spawns", spawns);

        List<String> chests = new ArrayList<>();
        for (var e : a.getClassifiedChests().entrySet()) {
            chests.add(serializeLoc(e.getKey()) + "|" + e.getValue().name());
        }
        yaml.set("chests", chests);

        try {
            yaml.save(new File(arenasDir, a.getId() + ".yml"));
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed saving arena " + a.getId() + ": " + ex.getMessage());
        }
    }

    /**
     * Folia-safe region-sliced chest scanner that classifies every chest inside arena bounds
     * into ISLAND, SEMI_MID, or CENTER based on radial distance from the arena center.
     */
    public void scanAndClassifyChests(Arena arena, Player feedbackPlayer) {
        World world = arena.resolveWorld();
        ArenaBounds bounds = arena.getBounds();
        if (world == null || bounds == null) return;

        arena.getClassifiedChests().clear();
        List<ChunkColumnKey> columns = bounds.chunkColumns();
        if (columns.isEmpty()) return;
        AtomicInteger remaining = new AtomicInteger(columns.size());
        Map<Location, ChestTier> discovered = new ConcurrentHashMap<>();

        double cx = bounds.centerX();
        double cz = bounds.centerZ();
        double radius = Math.max(10.0, bounds.spanDiameter() / 2.0);

        for (ChunkColumnKey col : columns) {
            plugin.getScheduler().runAtChunk(world, col.chunkX(), col.chunkZ(), () -> {
                int startX = Math.max(bounds.minX(), col.chunkX() << 4);
                int endX = Math.min(bounds.maxX(), (col.chunkX() << 4) + 15);
                int startZ = Math.max(bounds.minZ(), col.chunkZ() << 4);
                int endZ = Math.min(bounds.maxZ(), (col.chunkZ() << 4) + 15);

                for (int x = startX; x <= endX; x++) {
                    for (int z = startZ; z <= endZ; z++) {
                        for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                            Block b = world.getBlockAt(x, y, z);
                            if (b.getType() == Material.CHEST || b.getType() == Material.TRAPPED_CHEST) {
                                double distRatio = Math.hypot(x - cx, z - cz) / radius;
                                ChestTier tier = distRatio <= 0.28 ? ChestTier.CENTER
                                        : (distRatio <= 0.58 ? ChestTier.SEMI_MID : ChestTier.ISLAND);
                                discovered.put(b.getLocation(), tier);
                            }
                        }
                    }
                }

                if (remaining.decrementAndGet() == 0) {
                    plugin.getScheduler().runGlobal(() -> {
                        arena.getClassifiedChests().putAll(discovered);
                        saveArena(arena);
                        if (feedbackPlayer != null && feedbackPlayer.isOnline()) {
                            plugin.getScheduler().runForEntity(feedbackPlayer, () ->
                                    plugin.getTextEngine().sendRaw(feedbackPlayer,
                                            "<green>Classified <white>" + discovered.size() +
                                                    " <green>chests across Island / Semi-Mid / Center for <aqua>" + arena.getId() + "<green>!"));
                        }
                    });
                }
            });
        }
    }

    private String serializeLoc(Location l) {
        return l.getX() + "," + l.getY() + "," + l.getZ() + "," + l.getYaw() + "," + l.getPitch();
    }

    private Location deserializeLoc(World world, String s) {
        if (s == null || s.isBlank()) return null;
        String[] p = s.split(",");
        if (p.length < 3) return null;
        try {
            return new Location(world,
                    Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]),
                    p.length > 3 ? Float.parseFloat(p[3]) : 0f,
                    p.length > 4 ? Float.parseFloat(p[4]) : 0f);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public Map<String, Arena> getArenas() { return arenas; }
    public Arena getArena(String id) { return arenas.get(id); }
}
