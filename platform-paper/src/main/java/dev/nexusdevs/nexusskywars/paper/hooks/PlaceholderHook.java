package dev.nexusdevs.nexusskywars.paper.hooks;

import dev.nexusdevs.nexusskywars.core.model.PlayerProfile;
import dev.nexusdevs.nexusskywars.core.progression.LevelCalculator;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

public final class PlaceholderHook extends PlaceholderExpansion {
    private final NexusSkywarsPlugin plugin;

    public PlaceholderHook(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override public @NotNull String getIdentifier() { return "nexusskywars"; }
    @Override public @NotNull String getAuthor() { return "NexusDevs"; }
    @Override public @NotNull String getVersion() { return plugin.getPluginMeta().getVersion(); }
    @Override public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) return "";
        PlayerProfile p = plugin.getPlayerDataCache().get(player.getUniqueId());
        if (p == null) return "0";
        return switch (params.toLowerCase()) {
            case "wins" -> String.valueOf(p.getWins());
            case "kills" -> String.valueOf(p.getKills());
            case "deaths" -> String.valueOf(p.getDeaths());
            case "assists" -> String.valueOf(p.getAssists());
            case "coins" -> String.valueOf((long) p.getCoins());
            case "souls" -> String.valueOf(p.getSouls());
            case "level" -> String.valueOf(LevelCalculator.levelForXp(p.getXp()));
            case "rating" -> String.valueOf(p.getRankedRating());
            case "kit" -> p.getSelectedKit();
            default -> "";
        };
    }
}
