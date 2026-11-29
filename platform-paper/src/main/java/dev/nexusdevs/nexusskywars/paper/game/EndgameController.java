package dev.nexusdevs.nexusskywars.paper.game;

import dev.nexusdevs.nexusskywars.core.model.ArenaBounds;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.arena.Arena;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Arena-bounded Sudden Death events (bounded Ender Dragon patrol waypoints + shrinking
 * WorldBorder + TNT Rain) ensuring dragons never drift aimlessly away from players.
 */
public final class EndgameController {
    private final NexusSkywarsPlugin plugin;

    public EndgameController(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    public void triggerSuddenDeath(GameMatch match, String eventType) {
        Arena arena = match.getArena();
        World world = arena.resolveWorld();
        ArenaBounds bounds = arena.getBounds();
        if (world == null || bounds == null) return;

        Location center = new Location(world, bounds.centerX(), (bounds.minY() + bounds.maxY()) / 2.0, bounds.centerZ());

        // Always pair sudden death with a shrinking border so matches cleanly resolve
        plugin.getScheduler().runAtLocation(center, () ->
                plugin.getWorldBorderAdapter().shrinkBorder(world, center, bounds.spanDiameter(), 12.0, 90L));

        if ("DRAGON".equalsIgnoreCase(eventType)) {
            spawnBoundedDragon(match, world, bounds, center);
        } else if ("TNT_RAIN".equalsIgnoreCase(eventType)) {
            startTntRain(match, world, bounds);
        }
    }

    private void spawnBoundedDragon(GameMatch match, World world, ArenaBounds bounds, Location center) {
        Location spawnLoc = center.clone().add(0, 18, 0);
        plugin.getScheduler().runAtLocation(spawnLoc, () -> {
            EnderDragon dragon = world.spawn(spawnLoc, EnderDragon.class);
            dragon.setPhase(EnderDragon.Phase.CIRCLING);
            match.trackEndgameEntity(dragon);

            List<Location> waypoints = new ArrayList<>();
            double r = Math.max(12.0, bounds.spanDiameter() * 0.30);
            for (int deg = 0; deg < 360; deg += 45) {
                double rad = Math.toRadians(deg);
                waypoints.add(center.clone().add(Math.cos(rad) * r, 12, Math.sin(rad) * r));
            }

            final int[] wpIdx = {0};
            plugin.getScheduler().runForEntityTimer(dragon, task -> {
                if (!dragon.isValid() || match.isEndedOrResetting()) {
                    dragon.remove();
                    task.cancel();
                    return;
                }
                Location target = waypoints.get(wpIdx[0]);
                if (dragon.getLocation().distanceSquared(target) < 49) {
                    wpIdx[0] = (wpIdx[0] + 1) % waypoints.size();
                    target = waypoints.get(wpIdx[0]);
                }
                Vector pull = target.toVector().subtract(dragon.getLocation().toVector()).normalize().multiply(0.95);
                dragon.setVelocity(pull);
            }, 10L, 10L);
        });
    }

    private void startTntRain(GameMatch match, World world, ArenaBounds bounds) {
        Location center = new Location(world, bounds.centerX(), bounds.maxY() - 2, bounds.centerZ());
        plugin.getScheduler().runAtLocationDelayed(center, () -> {
            for (int i = 0; i < 6; i++) {
                double x = ThreadLocalRandom.current().nextDouble(bounds.minX() + 4, Math.max(bounds.minX() + 5, bounds.maxX() - 4));
                double z = ThreadLocalRandom.current().nextDouble(bounds.minZ() + 4, Math.max(bounds.minZ() + 5, bounds.maxZ() - 4));
                Location drop = new Location(world, x, bounds.maxY() - 2, z);
                plugin.getScheduler().runAtLocation(drop, () -> {
                    TNTPrimed tnt = world.spawn(drop, TNTPrimed.class);
                    tnt.setFuseTicks(60);
                });
            }
        }, 20L);
    }
}
