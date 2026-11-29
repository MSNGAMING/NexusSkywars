package dev.nexusdevs.nexusskywars.paper.platform;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public final class PlatformScheduler {
    private final Plugin plugin;

    public PlatformScheduler(Plugin plugin) {
        this.plugin = plugin;
    }

    public ScheduledTask runGlobal(Runnable task) {
        return Bukkit.getGlobalRegionScheduler().run(plugin, t -> task.run());
    }

    public ScheduledTask runGlobalDelayed(Runnable task, long delayTicks) {
        return Bukkit.getGlobalRegionScheduler().runDelayed(plugin, t -> task.run(), Math.max(1L, delayTicks));
    }

    public ScheduledTask runGlobalTimer(Consumer<ScheduledTask> task, long initialDelayTicks, long periodTicks) {
        return Bukkit.getGlobalRegionScheduler().runAtFixedRate(
                plugin, task, Math.max(1L, initialDelayTicks), Math.max(1L, periodTicks));
    }

    public ScheduledTask runAtLocation(Location location, Runnable task) {
        return Bukkit.getRegionScheduler().run(plugin, location, t -> task.run());
    }

    public ScheduledTask runAtLocationDelayed(Location location, Runnable task, long delayTicks) {
        return Bukkit.getRegionScheduler().runDelayed(plugin, location, t -> task.run(), Math.max(1L, delayTicks));
    }

    public ScheduledTask runAtChunk(World world, int chunkX, int chunkZ, Runnable task) {
        return Bukkit.getRegionScheduler().run(plugin, world, chunkX, chunkZ, t -> task.run());
    }

    public ScheduledTask runAtChunkDelayed(World world, int chunkX, int chunkZ, Runnable task, long delayTicks) {
        return Bukkit.getRegionScheduler().runDelayed(plugin, world, chunkX, chunkZ, t -> task.run(), Math.max(1L, delayTicks));
    }

    public boolean runForEntity(Entity entity, Runnable task) {
        if (entity == null || !entity.isValid()) return false;
        ScheduledTask scheduled = entity.getScheduler().run(plugin, t -> task.run(), null);
        return scheduled != null;
    }

    public boolean runForEntityDelayed(Entity entity, Runnable task, long delayTicks) {
        if (entity == null || !entity.isValid()) return false;
        ScheduledTask scheduled = entity.getScheduler().runDelayed(plugin, t -> task.run(), null, Math.max(1L, delayTicks));
        return scheduled != null;
    }

    public ScheduledTask runForEntityTimer(Entity entity, Consumer<ScheduledTask> task, long delayTicks, long periodTicks) {
        return entity.getScheduler().runAtFixedRate(plugin, task, null, Math.max(1L, delayTicks), Math.max(1L, periodTicks));
    }

    public ScheduledTask runAsync(Runnable task) {
        return Bukkit.getAsyncScheduler().runNow(plugin, t -> task.run());
    }

    public ScheduledTask runAsyncDelayed(Runnable task, long delay, TimeUnit unit) {
        return Bukkit.getAsyncScheduler().runDelayed(plugin, t -> task.run(), delay, unit);
    }

    public ScheduledTask runAsyncTimer(Consumer<ScheduledTask> task, long initialDelay, long period, TimeUnit unit) {
        return Bukkit.getAsyncScheduler().runAtFixedRate(plugin, task, initialDelay, period, unit);
    }

    public void cancelAll() {
        Bukkit.getGlobalRegionScheduler().cancelTasks(plugin);
        Bukkit.getAsyncScheduler().cancelTasks(plugin);
    }
}
