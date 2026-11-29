package dev.nexusdevs.nexusskywars.paper.game;

import dev.nexusdevs.nexusskywars.core.model.PerkDefinition;
import dev.nexusdevs.nexusskywars.core.model.PlayerProfile;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.concurrent.ThreadLocalRandom;

public final class PerkEngine {
    private final NexusSkywarsPlugin plugin;

    public PerkEngine(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    public void triggerOnKill(Player killer, boolean voidKill) {
        PlayerProfile p = plugin.getPlayerDataCache().get(killer.getUniqueId());
        if (p == null) return;

        // Juggernaut: Regeneration on kill
        int jugTier = p.getPerkTier("juggernaut");
        PerkDefinition jug = plugin.getConfigManager().getPerks().get("juggernaut");
        if (jugTier > 0 && jug != null) {
            int ticks = (int) (jug.valueAtTier(jugTier) * 20);
            killer.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, ticks, 0));
        }

        // Anti-Clean: Instant heal on kill
        int acTier = p.getPerkTier("anti_clean");
        PerkDefinition ac = plugin.getConfigManager().getPerks().get("anti_clean");
        if (acTier > 0 && ac != null) {
            double maxHp = killer.getAttribute(Attribute.MAX_HEALTH) != null
                    ? killer.getAttribute(Attribute.MAX_HEALTH).getValue() : 20.0;
            killer.setHealth(Math.min(maxHp, killer.getHealth() + ac.valueAtTier(acTier)));
        }

        // Adrenaline Boost: Speed II
        int adrTier = p.getPerkTier("adrenaline_boost");
        PerkDefinition adr = plugin.getConfigManager().getPerks().get("adrenaline_boost");
        if (adrTier > 0 && adr != null) {
            int ticks = (int) (adr.valueAtTier(adrTier) * 20);
            killer.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, 1));
        }

        // Black Magic: Ender Pearl chance on void kill
        if (voidKill) {
            int bmTier = p.getPerkTier("black_magic");
            PerkDefinition bm = plugin.getConfigManager().getPerks().get("black_magic");
            if (bmTier > 0 && bm != null && ThreadLocalRandom.current().nextDouble(100.0) < bm.valueAtTier(bmTier)) {
                killer.getInventory().addItem(new ItemStack(Material.ENDER_PEARL, 1));
            }
        }

        // Lucky Charm: Golden Apple chance
        int lcTier = p.getPerkTier("lucky_charm");
        PerkDefinition lc = plugin.getConfigManager().getPerks().get("lucky_charm");
        if (lcTier > 0 && lc != null && ThreadLocalRandom.current().nextDouble(100.0) < lc.valueAtTier(lcTier)) {
            killer.getInventory().addItem(new ItemStack(Material.GOLDEN_APPLE, 1));
        }
    }

    public boolean shouldSavePlacedBlock(Player player) {
        PlayerProfile p = plugin.getPlayerDataCache().get(player.getUniqueId());
        if (p == null) return false;
        int tier = p.getPerkTier("bridger");
        PerkDefinition def = plugin.getConfigManager().getPerks().get("bridger");
        return tier > 0 && def != null && ThreadLocalRandom.current().nextDouble(100.0) < def.valueAtTier(tier);
    }
}
