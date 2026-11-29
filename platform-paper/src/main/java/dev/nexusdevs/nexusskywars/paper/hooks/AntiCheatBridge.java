package dev.nexusdevs.nexusskywars.paper.hooks;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe exemption window bridge for Vulcan, GrimAC, Polar, and Matrix
 * during cage drops, TNT jumps, and Wind Charge/Slime launches.
 * Safe for inspection from GrimAC Netty threads via ConcurrentHashMap.
 */
public final class AntiCheatBridge {
    private final Map<UUID, Long> exemptUntilMs = new ConcurrentHashMap<>();
    private final boolean vulcan = Bukkit.getPluginManager().isPluginEnabled("Vulcan");
    private final boolean grim = Bukkit.getPluginManager().isPluginEnabled("GrimAC");
    private final boolean polar = Bukkit.getPluginManager().isPluginEnabled("PolarLoader");

    public void grantTemporaryExemption(Player player, int seconds) {
        exemptUntilMs.put(player.getUniqueId(), System.currentTimeMillis() + (seconds * 1000L));
    }

    public boolean isExempt(UUID playerId) {
        Long until = exemptUntilMs.get(playerId);
        return until != null && System.currentTimeMillis() <= until;
    }

    public String getDetectedSummary() {
        StringBuilder sb = new StringBuilder();
        if (vulcan) sb.append("Vulcan ");
        if (grim) sb.append("GrimAC ");
        if (polar) sb.append("Polar ");
        return sb.isEmpty() ? "None detected" : sb.toString().trim();
    }
}
