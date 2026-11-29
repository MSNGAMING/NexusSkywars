package dev.nexusdevs.nexusskywars.paper.game;

import dev.nexusdevs.nexusskywars.api.model.GameModeType;
import dev.nexusdevs.nexusskywars.api.model.GameState;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.arena.Arena;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MatchManager {
    private final NexusSkywarsPlugin plugin;
    private final Map<String, GameMatch> matches = new ConcurrentHashMap<>();
    private final Map<UUID, GameMatch> playerToMatch = new ConcurrentHashMap<>();

    public MatchManager(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    public void initializeArenas() {
        for (Arena arena : plugin.getArenaManager().getArenas().values()) {
            ensureMatchInitialized(arena);
        }
        // GlobalRegionScheduler 1-second heartbeat for all match lifecycles
        plugin.getScheduler().runGlobalTimer(task -> {
            for (GameMatch match : matches.values()) {
                match.tickSecond();
            }
        }, 20L, 20L);
    }

    public void ensureMatchInitialized(Arena arena) {
        matches.computeIfAbsent(arena.getId(), id -> new GameMatch(plugin, arena));
    }

    public void refreshArenasAfterReload() {
        var loaded = plugin.getArenaManager().getArenas();
        for (Arena arena : loaded.values()) {
            GameMatch existing = matches.get(arena.getId());
            if (existing == null || (existing.getState() == GameState.WAITING && existing.getAllParticipants().isEmpty())) {
                matches.put(arena.getId(), new GameMatch(plugin, arena));
            }
        }
    }

    public boolean joinQuickMatch(Player player, GameModeType mode) {
        Optional<GameMatch> best = matches.values().stream()
                .filter(m -> m.getArena().isEnabled())
                .filter(m -> m.getArena().getMode() == mode)
                .filter(m -> m.getState() == GameState.WAITING || m.getState() == GameState.STARTING)
                .filter(m -> m.getAlivePlayers().size() < m.getArena().getMaxPlayers())
                .max(Comparator.comparingInt(m -> m.getAlivePlayers().size()));

        if (best.isEmpty()) {
            plugin.getTextEngine().sendRaw(player, "<red>No available arenas for <white>" + mode.getDisplayName() + "<red> right now.");
            return false;
        }
        return joinArena(player, best.get().getArena().getId());
    }

    public boolean joinArena(Player player, String arenaId) {
        if (playerToMatch.containsKey(player.getUniqueId())) {
            leaveMatch(player);
        }
        GameMatch match = matches.get(arenaId);
        if (match == null) return false;
        boolean ok = match.addPlayer(player);
        if (ok) {
            playerToMatch.put(player.getUniqueId(), match);
        }
        return ok;
    }

    public boolean leaveMatch(Player player) {
        GameMatch match = playerToMatch.remove(player.getUniqueId());
        if (match == null) return false;
        match.removePlayer(player, true);
        return true;
    }

    public void untrackPlayer(UUID uuid) {
        playerToMatch.remove(uuid);
    }

    public GameMatch getPlayerMatch(UUID uuid) { return playerToMatch.get(uuid); }
    public GameMatch getMatch(String arenaId) { return matches.get(arenaId); }
    public Map<String, GameMatch> getMatches() { return matches; }
}
