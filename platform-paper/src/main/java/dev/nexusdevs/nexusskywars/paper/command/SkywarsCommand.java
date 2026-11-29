package dev.nexusdevs.nexusskywars.paper.command;

import dev.nexusdevs.nexusskywars.api.model.GameModeType;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.gui.player.KitSelectorMenu;
import dev.nexusdevs.nexusskywars.paper.gui.player.PerksMenu;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;

/**
 * Paper Brigadier BasicCommand (/sw, /skywars, /nexusskywars) supporting 1.21-26.3 cleanly.
 */
@SuppressWarnings("UnstableApiUsage")
public final class SkywarsCommand implements BasicCommand {
    private final NexusSkywarsPlugin plugin;

    public SkywarsCommand(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        CommandSender sender = stack.getSender();
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                plugin.getTextEngine().send(sender, "player-only");
                return;
            }
            plugin.getMenuManager().openPlayMenu(player);
            return;
        }

        switch (args[0].toLowerCase()) {
            case "admin", "studio", "editor" -> {
                if (!(sender instanceof Player p)) { plugin.getTextEngine().send(sender, "player-only"); return; }
                plugin.getMenuManager().openAdminHub(p);
            }
            case "kits" -> {
                if (sender instanceof Player p) new KitSelectorMenu(plugin, p).open();
            }
            case "perks" -> {
                if (sender instanceof Player p) new PerksMenu(plugin, p).open();
            }
            case "leave", "lobby" -> {
                if (sender instanceof Player p) plugin.getMatchManager().leaveMatch(p);
            }
            case "quickjoin" -> {
                if (sender instanceof Player p) {
                    GameModeType mode = GameModeType.SOLO_NORMAL;
                    if (args.length > 1) {
                        try { mode = GameModeType.valueOf(args[1].toUpperCase()); } catch (IllegalArgumentException ignored) {}
                    }
                    plugin.getMatchManager().joinQuickMatch(p, mode);
                }
            }
            case "setlobby" -> {
                if (!sender.hasPermission("nexusskywars.admin")) { plugin.getTextEngine().send(sender, "no-permission"); return; }
                if (sender instanceof Player p) {
                    plugin.getConfigManager().setLobbySpawn(p.getLocation());
                    plugin.getTextEngine().sendRaw(p, "<green>Lobby spawn updated!");
                }
            }
            case "doctor" -> {
                if (!sender.hasPermission("nexusskywars.admin")) { plugin.getTextEngine().send(sender, "no-permission"); return; }
                plugin.getDoctorCommand().runDiagnostics(sender);
            }
            case "perf" -> {
                if (!sender.hasPermission("nexusskywars.admin")) { plugin.getTextEngine().send(sender, "no-permission"); return; }
                plugin.getPerfCommand().showPerf(sender);
            }
            case "reload" -> {
                if (!sender.hasPermission("nexusskywars.admin")) { plugin.getTextEngine().send(sender, "no-permission"); return; }
                plugin.getConfigManager().reloadAll();
                plugin.getArenaManager().loadAll();
                plugin.getMatchManager().refreshArenasAfterReload();
                plugin.getTextEngine().send(sender, "reloaded");
            }
            default -> {
                if (sender instanceof Player p) plugin.getMenuManager().openPlayMenu(p);
            }
        }
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (args.length <= 1) {
            List<String> cmds = new java.util.ArrayList<>(List.of("kits", "perks", "quickjoin", "leave"));
            if (stack.getSender().hasPermission("nexusskywars.admin")) {
                cmds.addAll(List.of("admin", "setlobby", "doctor", "perf", "reload"));
            }
            return cmds;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("quickjoin")) {
            return java.util.Arrays.stream(GameModeType.values()).map(Enum::name).toList();
        }
        return List.of();
    }
}
