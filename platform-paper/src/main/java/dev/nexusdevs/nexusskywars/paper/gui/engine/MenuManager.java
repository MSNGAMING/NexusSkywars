package dev.nexusdevs.nexusskywars.paper.gui.engine;

import dev.nexusdevs.nexusskywars.api.model.GameModeType;
import dev.nexusdevs.nexusskywars.core.model.MenuBlueprint;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.gui.admin.*;
import dev.nexusdevs.nexusskywars.paper.gui.player.*;
import org.bukkit.entity.Player;

public final class MenuManager {
    private final NexusSkywarsPlugin plugin;

    public MenuManager(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    public void openPlayMenu(Player player) {
        if (plugin.getBedrockFormBridge().isBedrockPlayer(player)
                && plugin.getConfigManager().getMainConfig().getBoolean("bedrock.use-cumulus-forms", true)) {
            if (plugin.getBedrockFormBridge().openPlayForm(player)) {
                return;
            }
        }
        MenuBlueprint bp = plugin.getConfigManager().getMenuBlueprints().get("play_menu");
        if (bp != null) {
            new ConfigurableMenu(plugin, player, bp, this::handleAction).open();
        } else {
            new PlayMenu(plugin, player).open();
        }
    }

    public void openAdminHub(Player player) {
        if (!player.hasPermission("nexusskywars.admin")) {
            plugin.getTextEngine().send(player, "no-permission");
            return;
        }
        MenuBlueprint bp = plugin.getConfigManager().getMenuBlueprints().get("admin_hub");
        if (bp != null) {
            new ConfigurableMenu(plugin, player, bp, this::handleAction).open();
        } else {
            new AdminHubMenu(plugin, player).open();
        }
    }

    public void handleAction(Player player, String action) {
        if (action == null || action.isBlank() || action.equalsIgnoreCase("NONE")) return;
        if (action.startsWith("QUICK_JOIN:")) {
            String modeStr = action.substring("QUICK_JOIN:".length());
            try {
                GameModeType mode = GameModeType.valueOf(modeStr.toUpperCase());
                player.closeInventory();
                plugin.getMatchManager().joinQuickMatch(player, mode);
            } catch (IllegalArgumentException ignored) {}
        } else if (action.equalsIgnoreCase("OPEN_ARENA_BROWSER")) {
            new PlayMenu(plugin, player).open();
        } else if (action.equalsIgnoreCase("OPEN_MENU:KITS")) {
            new KitSelectorMenu(plugin, player).open();
        } else if (action.equalsIgnoreCase("OPEN_MENU:COSMETICS")) {
            new CosmeticsShopMenu(plugin, player, null).open();
        } else if (action.equalsIgnoreCase("OPEN_MENU:PERKS")) {
            new PerksMenu(plugin, player).open();
        } else if (action.equalsIgnoreCase("OPEN_MENU:PROGRESSION")) {
            new ProgressionMenu(plugin, player).open();
        } else if (action.equalsIgnoreCase("ADMIN:ARENA_WIZARD")) {
            new ArenaWizardMenu(plugin, player, null).open();
        } else if (action.equalsIgnoreCase("ADMIN:LOOT_EDITOR")) {
            new LootTableEditorMenu(plugin, player, null).open();
        } else if (action.equalsIgnoreCase("ADMIN:KIT_CREATOR")) {
            new KitCreatorMenu(plugin, player).open();
        } else if (action.equalsIgnoreCase("ADMIN:MENU_DESIGNER")) {
            new LiveMenuDesignerMenu(plugin, player, "play_menu").open();
        } else if (action.equalsIgnoreCase("ADMIN:DOCTOR")) {
            player.closeInventory();
            plugin.getDoctorCommand().runDiagnostics(player);
        }
    }
}
