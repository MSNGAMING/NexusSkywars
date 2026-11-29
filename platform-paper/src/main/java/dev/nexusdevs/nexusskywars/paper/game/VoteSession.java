package dev.nexusdevs.nexusskywars.paper.game;

import dev.nexusdevs.nexusskywars.api.model.VoteCategory;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class VoteSession {
    private record VoteChoice(String option, int weight) {}

    private final Map<VoteCategory, Map<UUID, VoteChoice>> votes = new EnumMap<>(VoteCategory.class);

    public VoteSession() {
        for (VoteCategory cat : VoteCategory.values()) {
            votes.put(cat, new HashMap<>());
        }
    }

    public int resolveWeight(Player player, YamlConfiguration cfg) {
        int best = 1;
        ConfigurationSection sec = cfg.getConfigurationSection("voting.vip-weight-permissions");
        if (sec != null) {
            for (String perm : sec.getKeys(false)) {
                if (player.hasPermission(perm)) {
                    best = Math.max(best, sec.getInt(perm, 1));
                }
            }
        }
        return best;
    }

    public void castVote(UUID playerId, VoteCategory category, String option, int weight) {
        votes.get(category).put(playerId, new VoteChoice(option, Math.max(1, weight)));
    }

    public int getOptionWeight(VoteCategory category, String option) {
        int total = 0;
        for (VoteChoice c : votes.get(category).values()) {
            if (c.option().equalsIgnoreCase(option)) total += c.weight();
        }
        return total;
    }

    public String getWinner(VoteCategory category) {
        String bestOpt = category.getOptions().getFirst();
        if (category == VoteCategory.CHEST_TIER) bestOpt = "NORMAL";
        else if (category == VoteCategory.TIME) bestOpt = "NOON";
        else if (category == VoteCategory.WEATHER) bestOpt = "SUN";
        else if (category == VoteCategory.HEALTH) bestOpt = "HEARTS_10";
        else if (category == VoteCategory.PROJECTILES) bestOpt = "NORMAL";
        else if (category == VoteCategory.MODIFIER) bestOpt = "NONE";
        else if (category == VoteCategory.ENDGAME) bestOpt = "BORDER_SHRINK";

        int bestScore = 0;
        for (String opt : category.getOptions()) {
            int score = getOptionWeight(category, opt);
            if (score > bestScore) {
                bestScore = score;
                bestOpt = opt;
            }
        }
        return bestOpt;
    }

    public void reset() {
        for (Map<UUID, VoteChoice> map : votes.values()) map.clear();
    }
}
