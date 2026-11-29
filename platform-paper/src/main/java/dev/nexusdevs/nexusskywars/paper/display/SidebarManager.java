package dev.nexusdevs.nexusskywars.paper.display;

import dev.nexusdevs.nexusskywars.api.model.GameState;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.game.GameMatch;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 100% Folia-safe Adventure HUD (BossBar + ActionBar status) with zero Bukkit Scoreboard API
 * calls (since Bukkit Scoreboards crash on Folia due to unthread-safe global state).
 * Ready to pair with scoreboard-library or PacketEvents when installed.
 */
public final class SidebarManager {
    private final NexusSkywarsPlugin plugin;
    private final Map<UUID, BossBar> playerBars = new ConcurrentHashMap<>();

    public SidebarManager(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    public void updateMatchHud(Player player, GameMatch match) {
        GameState state = match.getState();
        String teamTag = "";
        if (match.getArena().getMode().getTeamSize() > 1) {
            int teamId = match.getTeamId(player.getUniqueId());
            if (teamId >= 0) {
                teamTag = " <dark_gray>| <light_purple>Team #" + (teamId + 1);
            }
        }
        String barText = switch (state) {
            case WAITING -> "<aqua><bold>NexusSkywars</bold> <dark_gray>| <gray>Waiting: <white>" +
                    match.getAlivePlayers().size() + "/" + match.getArena().getMaxPlayers() + teamTag;
            case STARTING -> "<gold><bold>Starting in " + match.getCountdownSeconds() + "s</bold> <dark_gray>| <white>" +
                    match.getArena().getDisplayName() + teamTag;
            case ACTIVE, REFILL -> "<green><bold>Alive: " + match.getAlivePlayers().size() +
                    " (" + match.getAliveTeamCount() + " teams)" +
                    "</bold> <dark_gray>| <aqua>Next Refill: <white>" + match.getSecondsUntilNextEvent() + "s" + teamTag;
            case SUDDEN_DEATH -> "<red><bold>SUDDEN DEATH</bold> <dark_gray>| <green>Alive: " + match.getAlivePlayers().size() + teamTag;
            default -> "<yellow>Match Ending...";
        };

        float progress = switch (state) {
            case STARTING -> Math.max(0f, Math.min(1f, match.getCountdownSeconds() / 10f));
            case ACTIVE, REFILL -> Math.max(0f, Math.min(1f, match.getSecondsUntilNextEvent() / 120f));
            default -> 1.0f;
        };

        BossBar.Color color = switch (state) {
            case SUDDEN_DEATH -> BossBar.Color.RED;
            case STARTING -> BossBar.Color.YELLOW;
            case ACTIVE, REFILL -> BossBar.Color.BLUE;
            default -> BossBar.Color.GREEN;
        };

        Component title = plugin.getTextEngine().parse(barText);
        BossBar bar = playerBars.computeIfAbsent(player.getUniqueId(), id -> {
            BossBar created = BossBar.bossBar(title, progress, color, BossBar.Overlay.PROGRESS);
            player.showBossBar(created);
            return created;
        });

        synchronized (bar) {
            bar.name(title);
            bar.progress(progress);
            bar.color(color);
        }
    }

    public void clearHud(Player player) {
        BossBar bar = playerBars.remove(player.getUniqueId());
        if (bar != null) {
            player.hideBossBar(bar);
        }
    }
}
