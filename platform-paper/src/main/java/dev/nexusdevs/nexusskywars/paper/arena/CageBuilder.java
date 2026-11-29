package dev.nexusdevs.nexusskywars.paper.arena;

import dev.nexusdevs.nexusskywars.paper.arena.reset.BlockChangeTracker;
import dev.nexusdevs.nexusskywars.paper.platform.PlatformScheduler;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

/**
 * Builds and removes 3x3 glass spawn cages strictly on Folia's RegionScheduler
 * with applyPhysics=false to eliminate cross-region block update cascades.
 */
public final class CageBuilder {
    private final PlatformScheduler scheduler;

    public CageBuilder(PlatformScheduler scheduler) {
        this.scheduler = scheduler;
    }

    public void buildCage(Location spawn, Material glassMat) {
        buildCage(spawn, glassMat, null);
    }

    public void buildCage(Location spawn, Material glassMat, BlockChangeTracker tracker) {
        Material mat = (glassMat != null && glassMat.isBlock()) ? glassMat : Material.GLASS;
        World w = spawn.getWorld();
        if (w == null) return;
        int bx = spawn.getBlockX();
        int by = spawn.getBlockY();
        int bz = spawn.getBlockZ();

        scheduler.runAtLocation(spawn, () -> {
            // Floor (3x3 at y-1) & Roof (3x3 at y+3)
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    setTrackedBlock(w.getBlockAt(bx + dx, by - 1, bz + dz), mat, tracker);
                    setTrackedBlock(w.getBlockAt(bx + dx, by + 3, bz + dz), mat, tracker);
                }
            }
            // Walls (y..y+2)
            for (int dy = 0; dy <= 2; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        Material target = (Math.abs(dx) == 1 || Math.abs(dz) == 1) ? mat : Material.AIR;
                        setTrackedBlock(w.getBlockAt(bx + dx, by + dy, bz + dz), target, tracker);
                    }
                }
            }
        });
    }

    private void setTrackedBlock(Block block, Material target, BlockChangeTracker tracker) {
        if (tracker != null) {
            tracker.recordOriginalIfAbsent(block);
        }
        block.setType(target, false);
    }

    public void breakCage(Location spawn) {
        World w = spawn.getWorld();
        if (w == null) return;
        int bx = spawn.getBlockX();
        int by = spawn.getBlockY();
        int bz = spawn.getBlockZ();

        scheduler.runAtLocation(spawn, () -> {
            for (int dy = -1; dy <= 3; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        w.getBlockAt(bx + dx, by + dy, bz + dz).setType(Material.AIR, false);
                    }
                }
            }
        });
    }
}
