package dev.nexusdevs.nexusskywars.paper.platform;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;

import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;

public final class WorldBorderAdapter {
    private final VersionSupport versionSupport;

    public WorldBorderAdapter(VersionSupport versionSupport) {
        this.versionSupport = versionSupport;
    }

    public void shrinkBorder(World world, Location center, double startDiameter, double endDiameter, long durationSeconds) {
        WorldBorder border = world.getWorldBorder();
        border.setCenter(center);
        border.setSize(startDiameter);
        border.setDamageAmount(0.5);
        border.setDamageBuffer(2.0);
        border.setWarningDistance(8);

        if (versionSupport.supportsTickWorldBorder()) {
            try {
                Method m = border.getClass().getMethod("changeSize", double.class, long.class);
                m.invoke(border, endDiameter, durationSeconds * 20L);
                return;
            } catch (Throwable ignored) {}
        }
        border.setSize(endDiameter, TimeUnit.SECONDS, durationSeconds);
    }

    public void resetBorder(World world) {
        world.getWorldBorder().reset();
    }
}
