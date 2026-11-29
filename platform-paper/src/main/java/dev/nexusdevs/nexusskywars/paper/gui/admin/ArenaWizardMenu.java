package dev.nexusdevs.nexusskywars.paper.gui.admin;

import dev.nexusdevs.nexusskywars.api.model.CombatProfile;
import dev.nexusdevs.nexusskywars.api.model.GameModeType;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.arena.Arena;
import dev.nexusdevs.nexusskywars.paper.gui.engine.NexusMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

public final class ArenaWizardMenu extends NexusMenu {
    private final String arenaId;

    public ArenaWizardMenu(NexusSkywarsPlugin plugin, Player viewer, String arenaId) {
        super(plugin, viewer);
        this.arenaId = arenaId;
    }

    @Override
    public Component title() {
        return plugin.getTextEngine().parse(arenaId == null
                ? "<gold><bold>Arena Wizard: Select or Create"
                : "<gold><bold>Editing Arena: " + arenaId);
    }

    @Override
    public int rows() {
        return 4;
    }

    @Override
    public void render() {
        fillBackground("BLACK_STAINED_GLASS_PANE");
        if (arenaId == null) {
            int slot = 10;
            for (Arena a : plugin.getArenaManager().getArenas().values()) {
                if (slot > 25) break;
                setButton(slot++, plugin.getItemAdapter().buildGuiItem(
                        a.isEnabled() ? "EMERALD_BLOCK" : "REDSTONE_BLOCK",
                        "<aqua>" + a.getDisplayName(),
                        List.of("<gray>ID: " + a.getId(),
                                "<gray>Spawns: " + a.getIslandSpawns().size(),
                                "<gray>Chests: " + a.getClassifiedChests().size(),
                                "<yellow>Click to open visual wizard!"),
                        Map.of(), false, null, null
                ), e -> new ArenaWizardMenu(plugin, viewer, a.getId()).open());
            }
            setButton(31, plugin.getItemAdapter().buildGuiItem("ANVIL", "<green><bold>+ Create New Arena",
                    List.of("<gray>Uses Native Dialog (1.21.7+) or chat input."), Map.of(), true, null, null), e -> {
                plugin.getInputBridge().promptText(viewer, "Create SkyWars Arena", "Arena ID (no spaces)", "sky_isle_1", raw -> {
                    String cleanId = raw.toLowerCase().replaceAll("[^a-z0-9_-]", "");
                    if (cleanId.isEmpty()) return;
                    plugin.getArenaManager().createArena(cleanId, viewer.getWorld());
                    new ArenaWizardMenu(plugin, viewer, cleanId).open();
                });
            });
            setButton(27, plugin.getItemAdapter().buildGuiItem("ARROW", "<yellow>Back", List.of(), Map.of(), false, null, null),
                    e -> plugin.getMenuManager().openAdminHub(viewer));
            return;
        }

        Arena arena = plugin.getArenaManager().getArena(arenaId);
        if (arena == null) return;

        setButton(10, plugin.getItemAdapter().buildGuiItem("BLAZE_ROD", "<gold>Get Bounds Setup Wand",
                List.of("<gray>Left/Right click corners to set arena bounds.",
                        "<gray>Bounds: " + (arena.getBounds() != null ? "Set" : "<red>Not Set")),
                Map.of(), false, null, null), e -> {
            viewer.closeInventory();
            plugin.getArenaSetupWand().giveWand(viewer, arenaId);
        });

        setButton(11, plugin.getItemAdapter().buildGuiItem("ENDER_EYE", "<aqua>Add Island Spawn (Here)",
                List.of("<gray>Current spawns: <white>" + arena.getIslandSpawns().size(),
                        "<yellow>Click to add your current location."),
                Map.of(), false, null, null), e -> {
            arena.getIslandSpawns().add(viewer.getLocation().clone());
            plugin.getArenaManager().saveArena(arena);
            playSound("ENTITY_EXPERIENCE_ORB_PICKUP");
            refresh();
        });

        setButton(12, plugin.getItemAdapter().buildGuiItem("COMPASS", "<green>Set Waiting/Spectator Spawn",
                List.of("<yellow>Click to set waiting & spectator spawn here."), Map.of(), false, null, null), e -> {
            arena.setSpectatorSpawn(viewer.getLocation().clone());
            plugin.getArenaManager().saveArena(arena);
            playSound("ENTITY_EXPERIENCE_ORB_PICKUP");
            refresh();
        });

        setButton(13, plugin.getItemAdapter().buildGuiItem("CHEST", "<yellow>Auto-Scan & Classify Chests",
                List.of("<gray>Automatically detects chests inside bounds and",
                        "<gray>classifies Island / Semi-Mid / Center by distance.",
                        "<gray>Found: <white>" + arena.getClassifiedChests().size()),
                Map.of(), false, null, null), e -> {
            if (arena.getBounds() == null) {
                plugin.getTextEngine().sendRaw(viewer, "<red>Set arena bounds with the wand first!");
                return;
            }
            viewer.closeInventory();
            plugin.getArenaManager().scanAndClassifyChests(arena, viewer);
        });

        setButton(14, plugin.getItemAdapter().buildGuiItem("DIAMOND_SWORD", "<light_purple>Toggle Combat Profile",
                List.of("<gray>Current: <white>" + arena.getCombatProfile().getDisplayName(),
                        "<yellow>Click to switch Modern 1.21-26.3 / Legacy 1.8."),
                Map.of(), false, null, null), e -> {
            arena.setCombatProfile(arena.getCombatProfile() == CombatProfile.MODERN
                    ? CombatProfile.LEGACY_1_8 : CombatProfile.MODERN);
            plugin.getArenaManager().saveArena(arena);
            playSound("UI_BUTTON_CLICK");
            refresh();
        });

        setButton(15, plugin.getItemAdapter().buildGuiItem("NETHER_STAR", "<aqua>Cycle Game Mode",
                List.of("<gray>Current: <white>" + arena.getMode().getDisplayName(),
                        "<yellow>Click to cycle Solo/Doubles/Ranked/Lab."),
                Map.of(), false, null, null), e -> {
            GameModeType[] vals = GameModeType.values();
            arena.setMode(vals[(arena.getMode().ordinal() + 1) % vals.length]);
            plugin.getArenaManager().saveArena(arena);
            playSound("UI_BUTTON_CLICK");
            refresh();
        });

        setButton(16, plugin.getItemAdapter().buildGuiItem("OBSIDIAN", "<green><bold>Capture ZSTD Snapshot",
                List.of("<gray>Saves Folia-native chunk-column snapshot",
                        "<gray>for zero-dependency DIFF / FULL resets."),
                Map.of(), true, null, null), e -> {
            if (arena.getBounds() == null) {
                plugin.getTextEngine().sendRaw(viewer, "<red>Set arena bounds first!");
                return;
            }
            viewer.closeInventory();
            plugin.getResetEngine().captureSnapshot(arena, viewer);
        });

        setButton(22, plugin.getItemAdapter().buildGuiItem(
                arena.isEnabled() ? "LIME_DYE" : "RED_DYE",
                arena.isEnabled() ? "<green><bold>ARENA ENABLED" : "<red><bold>ARENA DISABLED",
                List.of("<yellow>Click to toggle playable status."), Map.of(), arena.isEnabled(), null, null), e -> {
            arena.setEnabled(!arena.isEnabled());
            plugin.getArenaManager().saveArena(arena);
            if (arena.isEnabled()) {
                plugin.getMatchManager().ensureMatchInitialized(arena);
            }
            playSound("UI_BUTTON_CLICK");
            refresh();
        });

        setButton(31, plugin.getItemAdapter().buildGuiItem("ARROW", "<yellow>Back to Arenas",
                List.of(), Map.of(), false, null, null), e -> new ArenaWizardMenu(plugin, viewer, null).open());
    }
}
