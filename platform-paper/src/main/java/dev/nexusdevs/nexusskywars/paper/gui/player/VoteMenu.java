package dev.nexusdevs.nexusskywars.paper.gui.player;

import dev.nexusdevs.nexusskywars.api.model.VoteCategory;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.game.GameMatch;
import dev.nexusdevs.nexusskywars.paper.gui.engine.NexusMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;

public final class VoteMenu extends NexusMenu {
    private final GameMatch match;
    private final VoteCategory activeCategory;

    public VoteMenu(NexusSkywarsPlugin plugin, Player viewer, GameMatch match, VoteCategory activeCategory) {
        super(plugin, viewer);
        this.match = match;
        this.activeCategory = activeCategory;
    }

    @Override
    public Component title() {
        return plugin.getTextEngine().parse(activeCategory == null
                ? "<aqua><bold>Match Voting</bold>"
                : "<aqua><bold>Vote: " + activeCategory.getDisplayName());
    }

    @Override
    public int rows() {
        return 3;
    }

    @Override
    public void render() {
        fillBackground("GRAY_STAINED_GLASS_PANE");
        if (activeCategory == null) {
            int[] slots = {10, 11, 12, 13, 14, 15, 16};
            VoteCategory[] cats = VoteCategory.values();
            String[] icons = {"CHEST", "CLOCK", "WATER_BUCKET", "GOLDEN_APPLE", "BOW", "POTION", "DRAGON_HEAD"};
            for (int i = 0; i < cats.length && i < slots.length; i++) {
                VoteCategory cat = cats[i];
                String leading = match.getVoteSession().getWinner(cat);
                ItemStack item = plugin.getItemAdapter().buildGuiItem(
                        icons[i],
                        "<gold><bold>" + cat.getDisplayName(),
                        List.of("<gray>Leading: <green>" + leading, "", "<yellow>Click to vote!"),
                        Map.of(), false, null, null);
                setButton(slots[i], item, e -> new VoteMenu(plugin, viewer, match, cat).open());
            }
        } else {
            List<String> options = activeCategory.getOptions();
            int start = 11;
            for (int i = 0; i < options.size(); i++) {
                String opt = options.get(i);
                int totalVotes = match.getVoteSession().getOptionWeight(activeCategory, opt);
                ItemStack item = plugin.getItemAdapter().buildGuiItem(
                        "PAPER",
                        "<aqua><bold>" + opt,
                        List.of("<gray>Total Vote Weight: <white>" + totalVotes, "", "<yellow>Click to cast vote!"),
                        Map.of(), opt.equals(match.getVoteSession().getWinner(activeCategory)), null, null);
                setButton(start + i, item, e -> {
                    int weight = match.getVoteSession().resolveWeight(viewer, plugin.getConfigManager().getMainConfig());
                    match.getVoteSession().castVote(viewer.getUniqueId(), activeCategory, opt, weight);
                    playSound("ENTITY_EXPERIENCE_ORB_PICKUP");
                    plugin.getTextEngine().send(viewer, "vote-cast", Map.of(
                            "option", opt,
                            "category", activeCategory.getDisplayName(),
                            "weight", String.valueOf(weight)
                    ));
                    refresh();
                });
            }
            setButton(22, plugin.getItemAdapter().buildGuiItem("ARROW", "<yellow>Back to Categories",
                    List.of(), Map.of(), false, null, null), e -> new VoteMenu(plugin, viewer, match, null).open());
        }
    }
}
