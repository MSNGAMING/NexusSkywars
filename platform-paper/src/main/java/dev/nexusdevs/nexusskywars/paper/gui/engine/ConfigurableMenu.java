package dev.nexusdevs.nexusskywars.paper.gui.engine;

import dev.nexusdevs.nexusskywars.core.model.MenuBlueprint;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

/**
 * Renders any YAML-defined MenuBlueprint with custom MiniMessage titles (preserving
 * ItemsAdder/Oraxen/Nexo font offsets), permission visibility, sounds, and action dispatch.
 */
public final class ConfigurableMenu extends NexusMenu {
    private final MenuBlueprint blueprint;
    private final ActionDispatcher dispatcher;

    @FunctionalInterface
    public interface ActionDispatcher {
        void dispatch(Player player, String action);
    }

    public ConfigurableMenu(NexusSkywarsPlugin plugin, Player viewer, MenuBlueprint blueprint, ActionDispatcher dispatcher) {
        super(plugin, viewer);
        this.blueprint = blueprint;
        this.dispatcher = dispatcher;
    }

    @Override
    public Component title() {
        return plugin.getTextEngine().parse(blueprint.getTitle());
    }

    @Override
    public int rows() {
        return blueprint.getRows();
    }

    @Override
    public void render() {
        fillBackground(blueprint.getFillMaterial());
        for (Map.Entry<Integer, MenuBlueprint.SlotSpec> entry : blueprint.getSlots().entrySet()) {
            MenuBlueprint.SlotSpec spec = entry.getValue();
            if (spec.getPermission() != null && !spec.getPermission().isBlank()
                    && !viewer.hasPermission(spec.getPermission())) {
                continue;
            }
            ItemStack item = plugin.getItemAdapter().buildGuiItem(
                    spec.getItemRef(),
                    spec.getDisplayName(),
                    spec.getLore(),
                    Map.of("player", viewer.getName()),
                    spec.isGlow(),
                    spec.getItemModel(),
                    spec.getCustomModelData()
            );
            setButton(entry.getKey(), item, e -> {
                playSound(spec.getSound());
                dispatcher.dispatch(viewer, spec.getAction());
            });
        }
    }
}
