package dev.nexusdevs.nexusskywars.paper.game;

import dev.nexusdevs.nexusskywars.api.model.CombatProfile;
import dev.nexusdevs.nexusskywars.api.model.GameState;
import dev.nexusdevs.nexusskywars.core.model.ArenaBounds;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.gui.engine.NexusMenu;
import dev.nexusdevs.nexusskywars.paper.gui.player.KitSelectorMenu;
import dev.nexusdevs.nexusskywars.paper.gui.player.SpectatorTrackerMenu;
import dev.nexusdevs.nexusskywars.paper.gui.player.VoteMenu;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;

/**
 * Core gameplay, spectator isolation, height limit, hunger removal, Bridger perk,
 * block-diff tracking, and 1.21-26.3 safe event handlers (zero deprecated events).
 */
public final class GameEventListener implements Listener {
    private final NexusSkywarsPlugin plugin;

    public GameEventListener(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getPlayerDataCache().loadOnline(player);
        // Crash recovery: restore inventory if server crashed while player was mid-match
        plugin.getPlayerSnapshotStore().restoreIfPresent(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.getMatchManager().leaveMatch(player);
        plugin.getPlayerDataCache().unloadAndSave(player.getUniqueId());
    }

    private boolean isCombatPhase(GameState state) {
        return state == GameState.ACTIVE || state == GameState.REFILL || state == GameState.SUDDEN_DEATH;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player p = event.getPlayer();
        if (plugin.getSpectatorManager().isSpectator(p.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        GameMatch match = plugin.getMatchManager().getPlayerMatch(p.getUniqueId());
        if (match == null) return;
        if (!isCombatPhase(match.getState())) {
            event.setCancelled(true);
            return;
        }
        Block b = event.getBlock();
        ArenaBounds bounds = match.getArena().getBounds();
        if (bounds != null && !bounds.contains(b.getX(), b.getY(), b.getZ())) {
            event.setCancelled(true);
            return;
        }
        match.getBlockTracker().recordOriginalIfAbsent(b);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player p = event.getPlayer();
        if (plugin.getSpectatorManager().isSpectator(p.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        GameMatch match = plugin.getMatchManager().getPlayerMatch(p.getUniqueId());
        if (match == null) return;
        if (!isCombatPhase(match.getState())) {
            event.setCancelled(true);
            return;
        }
        Block placed = event.getBlockPlaced();
        if (placed.getY() > match.getArena().getHeightLimitY()) {
            event.setCancelled(true);
            plugin.getTextEngine().sendRaw(p, "<red>Build height limit reached!");
            return;
        }
        ArenaBounds bounds = match.getArena().getBounds();
        if (bounds != null && !bounds.contains(placed.getX(), placed.getY(), placed.getZ())) {
            event.setCancelled(true);
            plugin.getTextEngine().sendRaw(p, "<red>Arena build boundary reached!");
            return;
        }
        match.getBlockTracker().recordOriginalIfAbsent(
                placed.getX(), placed.getY(), placed.getZ(), event.getBlockReplacedState().getBlockData());

        // Bridger perk: chance to preserve placed block
        if (plugin.getPerkEngine().shouldSavePlacedBlock(p)) {
            ItemStack hand = event.getItemInHand();
            hand.setAmount(hand.getAmount() + 1);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        if (plugin.getMatchManager().getPlayerMatch(p.getUniqueId()) != null
                && plugin.getConfigManager().getMainConfig().getBoolean("gameplay.disable-hunger", true)) {
            event.setCancelled(true);
            p.setFoodLevel(20);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        if (plugin.getSpectatorManager().isSpectator(victim.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        GameMatch match = plugin.getMatchManager().getPlayerMatch(victim.getUniqueId());
        if (match == null) return;

        if (!isCombatPhase(match.getState())) {
            event.setCancelled(true);
            return;
        }
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL
                && plugin.getCombatManager().hasFallImmunity(victim.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        if (event.getCause() == EntityDamageEvent.DamageCause.VOID) {
            event.setCancelled(true);
            match.handleElimination(victim, true);
            return;
        }
        if (victim.getHealth() - event.getFinalDamage() <= 0.0) {
            event.setCancelled(true);
            match.handleElimination(victim, false);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        Player attacker = null;
        if (event.getDamager() instanceof Player p) {
            attacker = p;
        } else if (event.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            attacker = p;
        }
        if (attacker == null) return;

        if (plugin.getSpectatorManager().isSpectator(attacker.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        GameMatch match = plugin.getMatchManager().getPlayerMatch(victim.getUniqueId());
        if (match == null) return;
        if (match.areTeammates(victim.getUniqueId(), attacker.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        plugin.getCombatManager().recordHit(victim.getUniqueId(), attacker.getUniqueId());

        if (match.getArena().getCombatProfile() == CombatProfile.LEGACY_1_8 && event.getDamager() instanceof Player) {
            plugin.getCombatManager().applyLegacyKnockback(victim, attacker);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPearlTeleport(PlayerTeleportEvent event) {
        if (event.getCause() != PlayerTeleportEvent.TeleportCause.ENDER_PEARL) return;
        Player p = event.getPlayer();
        if (plugin.getMatchManager().getPlayerMatch(p.getUniqueId()) != null
                && !plugin.getConfigManager().getMainConfig().getBoolean("gameplay.ender-pearl-damage", false)) {
            event.setCancelled(true);
            p.teleportAsync(event.getTo());
        }
    }

    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity().getShooter() instanceof Player shooter) {
            if (plugin.getMatchManager().getPlayerMatch(shooter.getUniqueId()) != null) {
                plugin.getCosmeticEngine().attachProjectileTrail(shooter, event.getEntity());
            }
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (event.getFrom().getBlockY() == event.getTo().getBlockY()) return;
        Player p = event.getPlayer();
        GameMatch match = plugin.getMatchManager().getPlayerMatch(p.getUniqueId());
        if (match == null) return;
        if (event.getTo().getY() < match.getArena().getVoidY()) {
            if (plugin.getSpectatorManager().isSpectator(p.getUniqueId())) {
                Location specLoc = match.getArena().getSpectatorSpawn();
                if (specLoc == null) {
                    ArenaBounds b = match.getArena().getBounds();
                    World w = match.getArena().resolveWorld();
                    if (b != null && w != null) {
                        specLoc = new Location(w, b.centerX(), b.maxY() - 5.0, b.centerZ());
                    }
                }
                if (specLoc != null) {
                    p.teleportAsync(specLoc);
                }
            } else if (isCombatPhase(match.getState())) {
                match.handleElimination(p, true);
            }
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player p = event.getPlayer();
        GameMatch match = plugin.getMatchManager().getPlayerMatch(p.getUniqueId());
        if (match == null) return;

        // Block physical triggers (pressure plates, tripwires) for spectators
        if (plugin.getSpectatorManager().isSpectator(p.getUniqueId())) {
            event.setCancelled(true);
            ItemStack item = event.getItem();
            if (item == null) return;
            if (item.getType() == Material.COMPASS) {
                new SpectatorTrackerMenu(plugin, p, match).open();
            } else if (item.getType() == Material.PAPER) {
                plugin.getMatchManager().joinQuickMatch(p, match.getArena().getMode());
            } else if (item.getType() == Material.RED_BED) {
                plugin.getMatchManager().leaveMatch(p);
            }
            return;
        }

        if (match.getState() == GameState.WAITING || match.getState() == GameState.STARTING) {
            ItemStack item = event.getItem();
            if (item == null) return;
            event.setCancelled(true);
            if (item.getType() == Material.BOW) {
                new KitSelectorMenu(plugin, p).open();
            } else if (item.getType() == Material.NETHER_STAR) {
                new VoteMenu(plugin, p, match, null).open();
            } else if (item.getType() == Material.RED_BED) {
                plugin.getMatchManager().leaveMatch(p);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player p && plugin.getSpectatorManager().isSpectator(p.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (isHotbarLocked(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        if (isHotbarLocked(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player p)) return;
        if (event.getView().getTopInventory().getHolder() instanceof NexusMenu) return;
        if (isHotbarLocked(p)) {
            event.setCancelled(true);
        }
    }

    private boolean isHotbarLocked(Player p) {
        if (plugin.getSpectatorManager().isSpectator(p.getUniqueId())) return true;
        GameMatch match = plugin.getMatchManager().getPlayerMatch(p.getUniqueId());
        return match != null && (match.getState() == GameState.WAITING || match.getState() == GameState.STARTING);
    }
}
