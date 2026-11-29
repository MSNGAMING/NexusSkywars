package dev.nexusdevs.nexusskywars.paper.gui.player;

import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.game.GameMatch;
import dev.nexusdevs.nexusskywars.paper.gui.engine.NexusMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SpectatorTrackerMenu extends NexusMenu {
    private final GameMatch match;

    public SpectatorTrackerMenu(NexusSkywarsPlugin plugin, Player viewer, GameMatch match) {
        super(plugin, viewer);
        this.match = match;
    }

    @Override
    public Component title() {
        return plugin.getTextEngine().parse("<aqua><bold>Teleport to Player</bold>");
    }

    @Override
    public int rows() {
        return 3;
    }

    @Override
    public void render() {
        fillBackground("GRAY_STAINED_GLASS_PANE");
        int slot = 0;
        for (UUID id : match.getAlivePlayers()) {
            Player target = Bukkit.getPlayer(id);
            if (target == null || slot >= 27) continue;
            int teamId = match.getTeamId(id);
            double hp = match.getLastKnownHealth(id);
            String teamLine = teamId >= 0 && match.getArena().getMode().getTeamSize() > 1
                    ? "<gray>Team: <light_purple>#" + (teamId + 1) : "";
            List<String> lore = teamLine.isEmpty()
                    ? List.of("<gray>Health: <red>" + String.format("%.1f", hp),
                              "<yellow>Click to teleport asynchronously!")
                    : List.of(teamLine, "<gray>Health: <red>" + String.format("%.1f", hp),
                              "<yellow>Click to teleport asynchronously!");
            setButton(slot++, plugin.getItemAdapter().buildGuiItem(
                    "PLAYER_HEAD",
                    "<green>" + target.getName(),
                    lore,
                    Map.of(), false, null, null
            ), e -> {
                viewer.closeInventory();
                viewer.teleportAsync(target.getLocation());
            });
        }
    }
}
