package dev.nexusdevs.nexusskywars.paper.storage;

import dev.nexusdevs.nexusskywars.core.model.PlayerProfile;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerDataCache {
    private final SqlStorageManager storage;
    private final Map<UUID, PlayerProfile> profiles = new ConcurrentHashMap<>();
    private final Set<UUID> activeSessions = ConcurrentHashMap.newKeySet();

    public PlayerDataCache(SqlStorageManager storage) {
        this.storage = storage;
    }

    public CompletableFuture<PlayerProfile> loadOnline(Player player) {
        UUID uuid = player.getUniqueId();
        activeSessions.add(uuid);
        return storage.loadProfile(uuid, player.getName())
                .thenApply(loaded -> {
                    if (!activeSessions.contains(uuid) || !player.isOnline()) {
                        return loaded;
                    }
                    loaded.setLastKnownName(player.getName());
                    return profiles.compute(uuid, (id, temp) -> {
                        if (temp == null) return loaded;
                        loaded.addCoins(temp.getCoins());
                        loaded.addXp(temp.getXp());
                        loaded.addSouls(temp.getSouls());
                        loaded.setWins(loaded.getWins() + temp.getWins());
                        loaded.setKills(loaded.getKills() + temp.getKills());
                        loaded.setDeaths(loaded.getDeaths() + temp.getDeaths());
                        loaded.setAssists(loaded.getAssists() + temp.getAssists());
                        loaded.setGamesPlayed(loaded.getGamesPlayed() + temp.getGamesPlayed());
                        return loaded;
                    });
                });
    }

    public PlayerProfile getOrCreate(UUID uuid, String name) {
        return profiles.computeIfAbsent(uuid, id -> new PlayerProfile(id, name));
    }

    public PlayerProfile get(UUID uuid) {
        return profiles.get(uuid);
    }

    public void save(UUID uuid) {
        PlayerProfile profile = profiles.get(uuid);
        if (profile != null) {
            storage.saveProfileQueued(profile);
        }
    }

    public void unloadAndSave(UUID uuid) {
        activeSessions.remove(uuid);
        PlayerProfile profile = profiles.remove(uuid);
        if (profile != null) {
            storage.saveProfileQueued(profile);
        }
    }

    public void saveAll() {
        for (PlayerProfile p : profiles.values()) {
            storage.saveProfileQueued(p);
        }
    }
}
