package dev.nexusdevs.nexusskywars.paper.command;

import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import org.bukkit.command.CommandSender;

public final class PerfCommand {
    private final NexusSkywarsPlugin plugin;

    public PerfCommand(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    public void showPerf(CommandSender sender) {
        var te = plugin.getTextEngine();
        var re = plugin.getResetEngine();
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        long maxMb = rt.maxMemory() / (1024 * 1024);

        te.sendRaw(sender, "<gradient:#38bdf8:#818cf8><bold>=== NexusSkywars Performance ===</bold></gradient>");
        te.sendRaw(sender, "<gray>Active Arenas: <white>" + plugin.getArenaManager().getArenas().size());
        te.sendRaw(sender, "<gray>Active Reset Jobs: <aqua>" + re.getActiveResets());
        te.sendRaw(sender, "<gray>Total Resets Completed: <green>" + re.getTotalResetsCompleted());
        te.sendRaw(sender, "<gray>Avg Reset Duration: <yellow>" + String.format("%.1f ms", re.getAverageResetMs()));
        te.sendRaw(sender, "<gray>JVM Heap: <white>" + usedMb + " MB / " + maxMb + " MB");
    }
}
