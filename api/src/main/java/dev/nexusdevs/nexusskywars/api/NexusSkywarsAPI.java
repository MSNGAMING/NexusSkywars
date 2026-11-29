package dev.nexusdevs.nexusskywars.api;

import dev.nexusdevs.nexusskywars.api.model.GameModeType;
import dev.nexusdevs.nexusskywars.api.model.GameState;
import org.bukkit.entity.Player;

import java.util.Optional;
import java.util.UUID;

public interface NexusSkywarsAPI {
    boolean isInGame(UUID playerId);
    Optional<String> getArenaId(UUID playerId);
    Optional<GameState> getArenaState(String arenaId);
    boolean joinQuickMatch(Player player, GameModeType mode);
    boolean leaveMatch(Player player);
    String getPluginVersion();
}
