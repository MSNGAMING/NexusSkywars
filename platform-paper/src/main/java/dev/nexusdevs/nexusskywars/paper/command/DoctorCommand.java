package dev.nexusdevs.nexusskywars.paper.command;

import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.arena.Arena;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

/**
 * Automated setup validator (/sw doctor) auditing Folia readiness, arena spacing,
 * snapshots, spawns, chests, database health, and detected soft integrations.
 */
public final class DoctorCommand {
    private final NexusSkywarsPlugin plugin;

    public DoctorCommand(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    public void runDiagnostics(CommandSender sender) {
        var te = plugin.getTextEngine();
        te.sendRaw(sender, "<gradient:#38bdf8:#818cf8><bold>=== NexusSkywars Doctor (by NexusDevs) ===</bold></gradient>");
        te.sendRaw(sender, "<gray>Runtime: <white>" + plugin.getVersionSupport().getServerBrandSummary());
        te.sendRaw(sender, "<gray>Native Dialogs (1.21.7+): " +
                (plugin.getInputBridge().isNativeDialogsActive() ? "<green>ACTIVE" : "<yellow>Chat Fallback"));
        te.sendRaw(sender, "<gray>Database Pool: " +
                (plugin.getStorageManager().isHealthy() ? "<green>HEALTHY" : "<red>UNHEALTHY"));
        te.sendRaw(sender, "<gray>Bedrock Floodgate: " +
                (plugin.getBedrockFormBridge().isFloodgatePresent() ? "<green>HOOKED" : "<gray>Not Installed"));
        te.sendRaw(sender, "<gray>Custom Asset Packs: <aqua>" + plugin.getCustomAssetResolver().getDetectedSummary());
        te.sendRaw(sender, "<gray>Anti-Cheat Bridges: <aqua>" + plugin.getAntiCheatBridge().getDetectedSummary());

        int issues = 0;
        List<Arena> arenaList = new ArrayList<>(plugin.getArenaManager().getArenas().values());
        int recommendedSpacing = plugin.getConfigManager().getMainConfig()
                .getInt("reset-engine.recommended-arena-spacing-blocks", 512);

        for (Arena a : arenaList) {
            if (a.getBounds() == null) {
                te.sendRaw(sender, " <red>✖ Arena '" + a.getId() + "': Missing bounds (use Visual Arena Wizard wand).");
                issues++;
            }
            if (a.getIslandSpawns().size() < 2) {
                te.sendRaw(sender, " <red>✖ Arena '" + a.getId() + "': Fewer than 2 island spawns set.");
                issues++;
            }
            if (a.getClassifiedChests().isEmpty()) {
                te.sendRaw(sender, " <yellow>⚠ Arena '" + a.getId() + "': No chests scanned yet.");
                issues++;
            }
            if (!plugin.getResetEngine().hasSnapshot(a.getId())) {
                te.sendRaw(sender, " <red>✖ Arena '" + a.getId() + "': Missing ZSTD reset snapshot.");
                issues++;
            }
        }

        // Check Folia arena spacing in shared worlds
        if (plugin.getVersionSupport().isFolia() && arenaList.size() >= 2) {
            for (int i = 0; i < arenaList.size(); i++) {
                for (int j = i + 1; j < arenaList.size(); j++) {
                    Arena a1 = arenaList.get(i);
                    Arena a2 = arenaList.get(j);
                    if (a1.getBounds() != null && a2.getBounds() != null
                            && a1.getWorldKey().equals(a2.getWorldKey())) {
                        double dist = Math.hypot(
                                a1.getBounds().centerX() - a2.getBounds().centerX(),
                                a1.getBounds().centerZ() - a2.getBounds().centerZ());
                        if (dist < recommendedSpacing) {
                            te.sendRaw(sender, " <yellow>⚠ Folia Spacing Warning: '" + a1.getId() + "' and '" + a2.getId() +
                                    "' are only " + (int) dist + " blocks apart (recommended >= " + recommendedSpacing + ").");
                            issues++;
                        }
                    }
                }
            }
        }

        te.sendRaw(sender, issues == 0
                ? "<green><bold>✔ All diagnostics passed! Zero issues detected."
                : "<gold>Diagnostics finished with <white>" + issues + " <gold>warning(s)/error(s).");
    }
}
