package dev.nexusdevs.nexusskywars.paper.game;

import dev.nexusdevs.nexusskywars.api.model.CombatProfile;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages Modern 1.21-26.3 vs Legacy 1.8 no-cooldown combat profiles, knockback tuning,
 * void-kill attribution windows, assist tracking, and cage-drop fall immunity.
 */
public final class CombatManager {
    private record DamageStamp(UUID attackerId, long timestampMs) {}

    private final NexusSkywarsPlugin plugin;
    private final Map<UUID, List<DamageStamp>> damageHistory = new ConcurrentHashMap<>();
    private final Map<UUID, Long> fallImmunityUntil = new ConcurrentHashMap<>();

    public CombatManager(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    public void applyCombatProfile(Player player, CombatProfile profile) {
        AttributeInstance attackSpeed = player.getAttribute(Attribute.ATTACK_SPEED);
        if (attackSpeed != null) {
            attackSpeed.setBaseValue(profile == CombatProfile.LEGACY_1_8 ? 16.0 : 4.0);
        }
    }

    public void applyLegacyKnockback(Player victim, Player attacker) {
        double horiz = plugin.getConfigManager().getMainConfig().getDouble("gameplay.legacy-kb.horizontal", 0.42);
        double vert = plugin.getConfigManager().getMainConfig().getDouble("gameplay.legacy-kb.vertical", 0.36);
        Vector dir = victim.getLocation().toVector().subtract(attacker.getLocation().toVector()).setY(0);
        if (dir.lengthSquared() > 0.001) {
            dir.normalize().multiply(horiz).setY(vert);
            victim.setVelocity(dir);
        }
    }

    public void grantFallImmunity(UUID playerId, int seconds) {
        fallImmunityUntil.put(playerId, System.currentTimeMillis() + (seconds * 1000L));
    }

    public boolean hasFallImmunity(UUID playerId) {
        Long until = fallImmunityUntil.get(playerId);
        return until != null && System.currentTimeMillis() <= until;
    }

    public void recordHit(UUID victimId, UUID attackerId) {
        if (victimId.equals(attackerId)) return;
        damageHistory.computeIfAbsent(victimId, k -> Collections.synchronizedList(new ArrayList<>()))
                .add(new DamageStamp(attackerId, System.currentTimeMillis()));
    }

    public Optional<UUID> getLastAttacker(UUID victimId) {
        long windowMs = plugin.getConfigManager().getMainConfig()
                .getLong("gameplay.void-kill-attribution-seconds", 10L) * 1000L;
        List<DamageStamp> list = damageHistory.get(victimId);
        if (list == null || list.isEmpty()) return Optional.empty();
        long now = System.currentTimeMillis();
        synchronized (list) {
            for (int i = list.size() - 1; i >= 0; i--) {
                DamageStamp s = list.get(i);
                if (now - s.timestampMs() <= windowMs) {
                    return Optional.of(s.attackerId());
                }
            }
        }
        return Optional.empty();
    }

    public Set<UUID> getAssists(UUID victimId, UUID killerId) {
        long windowMs = plugin.getConfigManager().getMainConfig()
                .getLong("gameplay.assist-window-seconds", 12L) * 1000L;
        List<DamageStamp> list = damageHistory.get(victimId);
        if (list == null) return Set.of();
        long now = System.currentTimeMillis();
        Set<UUID> assists = new HashSet<>();
        synchronized (list) {
            for (DamageStamp s : list) {
                if (now - s.timestampMs() <= windowMs && !s.attackerId().equals(killerId)) {
                    assists.add(s.attackerId());
                }
            }
        }
        return assists;
    }

    public void clearPlayer(UUID playerId) {
        damageHistory.remove(playerId);
        fallImmunityUntil.remove(playerId);
    }
}
