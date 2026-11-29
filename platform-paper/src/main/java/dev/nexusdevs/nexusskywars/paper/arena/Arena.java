package dev.nexusdevs.nexusskywars.paper.arena;

import dev.nexusdevs.nexusskywars.api.model.ChestTier;
import dev.nexusdevs.nexusskywars.api.model.CombatProfile;
import dev.nexusdevs.nexusskywars.api.model.GameModeType;
import dev.nexusdevs.nexusskywars.core.model.ArenaBounds;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class Arena {
    private final String id;
    private String displayName;
    private String worldKey;
    private GameModeType mode = GameModeType.SOLO_NORMAL;
    private CombatProfile combatProfile = CombatProfile.MODERN;
    private boolean enabled;
    private int minPlayers = 2;
    private int maxPlayers = 12;
    private int heightLimitY = 220;
    private int voidY = 0;
    private ArenaBounds bounds;
    private Location spectatorSpawn;
    private final List<Location> islandSpawns = new CopyOnWriteArrayList<>();
    private final Map<Location, ChestTier> classifiedChests = new ConcurrentHashMap<>();

    public Arena(String id, String worldKey) {
        this.id = id;
        this.displayName = id;
        this.worldKey = worldKey;
    }

    public World resolveWorld() {
        NamespacedKey key = NamespacedKey.fromString(worldKey);
        return key != null ? Bukkit.getWorld(key) : null;
    }

    public void updateBounds(Location p1, Location p2) {
        this.worldKey = p1.getWorld().getKey().toString();
        this.bounds = new ArenaBounds(
                worldKey,
                p1.getBlockX(), p1.getBlockY(), p1.getBlockZ(),
                p2.getBlockX(), p2.getBlockY(), p2.getBlockZ()
        );
        this.voidY = this.bounds.minY() - 8;
        this.heightLimitY = this.bounds.maxY();
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getWorldKey() { return worldKey; }
    public void setWorldKey(String worldKey) { this.worldKey = worldKey; }
    public GameModeType getMode() { return mode; }
    public void setMode(GameModeType mode) { this.mode = mode; }
    public CombatProfile getCombatProfile() { return combatProfile; }
    public void setCombatProfile(CombatProfile combatProfile) { this.combatProfile = combatProfile; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public int getMinPlayers() { return minPlayers; }
    public void setMinPlayers(int minPlayers) { this.minPlayers = Math.max(2, minPlayers); }
    public int getMaxPlayers() {
        int spawnCapacity = islandSpawns.size() * Math.max(1, mode.getTeamSize());
        return Math.max(maxPlayers, spawnCapacity);
    }
    public void setMaxPlayers(int maxPlayers) { this.maxPlayers = Math.max(2, maxPlayers); }
    public int getHeightLimitY() { return heightLimitY; }
    public void setHeightLimitY(int heightLimitY) { this.heightLimitY = heightLimitY; }
    public int getVoidY() { return voidY; }
    public void setVoidY(int voidY) { this.voidY = voidY; }
    public ArenaBounds getBounds() { return bounds; }
    public void setBounds(ArenaBounds bounds) { this.bounds = bounds; }
    public Location getSpectatorSpawn() { return spectatorSpawn; }
    public void setSpectatorSpawn(Location spectatorSpawn) { this.spectatorSpawn = spectatorSpawn; }
    public List<Location> getIslandSpawns() { return islandSpawns; }
    public Map<Location, ChestTier> getClassifiedChests() { return classifiedChests; }
}
