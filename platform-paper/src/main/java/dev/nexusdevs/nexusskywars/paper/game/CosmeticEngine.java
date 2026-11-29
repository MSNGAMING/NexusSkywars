package dev.nexusdevs.nexusskywars.paper.game;

import dev.nexusdevs.nexusskywars.core.model.CosmeticDefinition;
import dev.nexusdevs.nexusskywars.core.model.PlayerProfile;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import org.bukkit.*;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.inventory.meta.FireworkMeta;

import java.util.concurrent.ThreadLocalRandom;

public final class CosmeticEngine {
    private final NexusSkywarsPlugin plugin;

    public CosmeticEngine(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    public Material resolveCageMaterial(Player player) {
        PlayerProfile p = plugin.getPlayerDataCache().get(player.getUniqueId());
        if (p == null) return Material.GLASS;
        String id = p.getEquippedCosmetic(CosmeticDefinition.Category.CAGE);
        CosmeticDefinition def = id != null ? plugin.getConfigManager().getCosmetics().get(id) : null;
        if (def == null) return Material.GLASS;
        Material mat = Material.matchMaterial(def.valueData());
        return (mat != null && mat.isBlock()) ? mat : Material.GLASS;
    }

    public void playKillEffect(Player killer, Location victimLocation) {
        PlayerProfile p = plugin.getPlayerDataCache().get(killer.getUniqueId());
        if (p == null) return;
        String id = p.getEquippedCosmetic(CosmeticDefinition.Category.KILL_EFFECT);
        CosmeticDefinition def = id != null ? plugin.getConfigManager().getCosmetics().get(id) : null;
        if (def == null) return;

        plugin.getScheduler().runAtLocation(victimLocation, () -> {
            if ("LIGHTNING".equalsIgnoreCase(def.valueData())) {
                victimLocation.getWorld().strikeLightningEffect(victimLocation);
            } else if ("HEART_BURST".equalsIgnoreCase(def.valueData())) {
                victimLocation.getWorld().spawnParticle(Particle.HEART, victimLocation.clone().add(0, 1, 0), 20, 0.6, 0.6, 0.6);
            }
        });
    }

    public void attachProjectileTrail(Player shooter, Projectile projectile) {
        PlayerProfile p = plugin.getPlayerDataCache().get(shooter.getUniqueId());
        if (p == null) return;
        String id = p.getEquippedCosmetic(CosmeticDefinition.Category.PROJECTILE_TRAIL);
        CosmeticDefinition def = id != null ? plugin.getConfigManager().getCosmetics().get(id) : null;
        if (def == null) return;

        Particle particle;
        try {
            particle = Particle.valueOf(def.valueData().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return;
        }

        plugin.getScheduler().runForEntityTimer(projectile, task -> {
            if (!projectile.isValid() || projectile.isOnGround() || projectile.isDead()) {
                task.cancel();
                return;
            }
            projectile.getWorld().spawnParticle(particle, projectile.getLocation(), 2, 0.05, 0.05, 0.05, 0.01);
        }, 1L, 2L);
    }

    /**
     * Plays a Victory Dance respecting Bedrock/Geyser mount-safety rules (always uses
     * non-mounting particle/firework spectacles for Bedrock players).
     */
    public void playVictoryDance(Player winner) {
        boolean bedrock = plugin.getBedrockFormBridge().isBedrockPlayer(winner);
        PlayerProfile p = plugin.getPlayerDataCache().get(winner.getUniqueId());
        String id = p != null ? p.getEquippedCosmetic(CosmeticDefinition.Category.VICTORY_DANCE) : "firework_frenzy";
        CosmeticDefinition def = id != null ? plugin.getConfigManager().getCosmetics().get(id) : null;
        boolean useFireworks = bedrock || def == null || !def.bedrockMountSafe()
                || "FIREWORKS".equalsIgnoreCase(def.valueData());

        for (int i = 0; i < 6; i++) {
            plugin.getScheduler().runForEntityDelayed(winner, () -> {
                if (!winner.isOnline()) return;
                Location loc = winner.getLocation().clone().add(
                        ThreadLocalRandom.current().nextDouble(-3, 3), 1.0,
                        ThreadLocalRandom.current().nextDouble(-3, 3));
                if (useFireworks) {
                    Firework fw = loc.getWorld().spawn(loc, Firework.class);
                    FireworkMeta meta = fw.getFireworkMeta();
                    meta.addEffect(FireworkEffect.builder()
                            .withColor(Color.AQUA, Color.YELLOW, Color.FUCHSIA)
                            .with(FireworkEffect.Type.STAR)
                            .withTrail().build());
                    meta.setPower(1);
                    fw.setFireworkMeta(meta);
                } else {
                    loc.getWorld().spawnParticle(Particle.FLAME, loc.add(0, 2, 0), 35, 1.2, 0.6, 1.2, 0.05);
                    loc.getWorld().playSound(loc, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.0f, 1.0f);
                }
            }, (i + 1) * 15L);
        }
    }
}
