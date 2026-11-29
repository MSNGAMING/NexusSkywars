package dev.nexusdevs.nexusskywars.paper.gui.admin;

import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.gui.engine.NexusMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

public final class AdminHubMenu extends NexusMenu {
    public AdminHubMenu(NexusSkywarsPlugin plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    public Component title() {
        return plugin.getTextEngine().parse("<gradient:#f43f5e:#f97316><bold>NexusSkywars Admin Studio</bold></gradient>");
    }

    @Override
    public int rows() {
        return 3;
    }

    @Override
    public void render() {
        fillBackground("BLACK_STAINED_GLASS_PANE");
        setButton(10, plugin.getItemAdapter().buildGuiItem("BLAZE_ROD", "<gold>Arena Wizard",
                List.of("<gray>Visual arena creation & snapshots."), Map.of(), false, null, null),
                e -> new ArenaWizardMenu(plugin, viewer, null).open());
        setButton(12, plugin.getItemAdapter().buildGuiItem("CHEST", "<aqua>Loot Table Editor",
                List.of("<gray>Visual loot tuning & Drop Simulator."), Map.of(), false, null, null),
                e -> new LootTableEditorMenu(plugin, viewer, null).open());
        setButton(14, plugin.getItemAdapter().buildGuiItem("ARMOR_STAND", "<green>Kit Creator",
                List.of("<gray>Capture inventory into a kit."), Map.of(), false, null, null),
                e -> new KitCreatorMenu(plugin, viewer).open());
        setButton(16, plugin.getItemAdapter().buildGuiItem("PAINTING", "<light_purple>Live Menu Designer",
                List.of("<gray>Edit menu slots, titles & actions live."), Map.of(), false, null, null),
                e -> new LiveMenuDesignerMenu(plugin, viewer, "play_menu").open());
    }
}
