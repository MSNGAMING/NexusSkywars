package dev.nexusdevs.nexusskywars.paper.game;

import dev.nexusdevs.nexusskywars.api.event.GameEndEvent;
import dev.nexusdevs.nexusskywars.api.event.GameStartEvent;
import dev.nexusdevs.nexusskywars.api.event.SkywarsKillEvent;
import dev.nexusdevs.nexusskywars.api.model.GameState;
import dev.nexusdevs.nexusskywars.api.model.VoteCategory;
import dev.nexusdevs.nexusskywars.core.model.KitDefinition;
import dev.nexusdevs.nexusskywars.core.model.PlayerProfile;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.arena.Arena;
import dev.nexusdevs.nexusskywars.paper.arena.reset.BlockChangeTracker;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class GameMatch {
    private final NexusSkywarsPlugin plugin;
    private final Arena arena;
    private final VoteSession voteSession = new VoteSession();
    private final BlockChangeTracker blockTracker = new BlockChangeTracker();

    private final Object stateLock = new Object();
    private volatile GameState state = GameState.WAITING;
    private final Set<UUID> alivePlayers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> allParticipants = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Integer> playerTeams = new ConcurrentHashMap<>();
    private final Map<Integer, Set<UUID>> teamRosters = new ConcurrentHashMap<>();
    private final Map<Integer, Location> teamCages = new ConcurrentHashMap<>();
    private final Map<UUID, Location> assignedCages = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> matchKills = new ConcurrentHashMap<>();
    private final Map<UUID, Double> lastKnownHealth = new ConcurrentHashMap<>();
    private final List<Entity> endgameEntities = new CopyOnWriteArrayList<>();

    private int countdownSeconds;
    private int elapsedGameSeconds;
    private int refillIntervalSeconds;
    private int suddenDeathSeconds;
    private long startedAtMillis;

    public GameMatch(NexusSkywarsPlugin plugin, Arena arena) {
        this.plugin = plugin;
        this.arena = arena;
        this.countdownSeconds = plugin.getConfigManager().getMainConfig().getInt("gameplay.countdown-seconds", 10);
        this.refillIntervalSeconds = plugin.getConfigManager().getMainConfig().getInt("gameplay.refill-interval-seconds", 120);
        this.suddenDeathSeconds = plugin.getConfigManager().getMainConfig().getInt("gameplay.sudden-death-seconds", 300);
    }

    public boolean addPlayer(Player player) {
        Location cageLoc;
        boolean needBuildCage;
        int teamId;
        List<String> teammateNames = new ArrayList<>();

        synchronized (stateLock) {
            if (!arena.isEnabled() || (state != GameState.WAITING && state != GameState.STARTING)) return false;
            if (allParticipants.contains(player.getUniqueId())) return false;
            if (alivePlayers.size() >= arena.getMaxPlayers()) return false;
            if (arena.getIslandSpawns().isEmpty()) return false;

            teamId = allocateTeamSlot();
            if (teamId < 0 || teamId >= arena.getIslandSpawns().size()) return false;

            cageLoc = arena.getIslandSpawns().get(teamId);
            alivePlayers.add(player.getUniqueId());
            allParticipants.add(player.getUniqueId());
            playerTeams.put(player.getUniqueId(), teamId);

            Set<UUID> roster = teamRosters.computeIfAbsent(teamId, k -> ConcurrentHashMap.newKeySet());
            for (UUID mateId : roster) {
                Player mate = Bukkit.getPlayer(mateId);
                if (mate != null) teammateNames.add(mate.getName());
            }
            roster.add(player.getUniqueId());
            assignedCages.put(player.getUniqueId(), cageLoc);
            needBuildCage = (teamCages.putIfAbsent(teamId, cageLoc) == null);

            int teamSize = Math.max(1, arena.getMode().getTeamSize());
            boolean enoughTeams = teamSize == 1 || getAliveTeamCount() >= 2 || arena.getIslandSpawns().size() < 2;
            if (state == GameState.WAITING && alivePlayers.size() >= arena.getMinPlayers() && enoughTeams) {
                state = GameState.STARTING;
                countdownSeconds = plugin.getConfigManager().getMainConfig().getInt("gameplay.countdown-seconds", 10);
            }
        }

        if (plugin.getConfigManager().getMainConfig().getBoolean("storage.snapshot-players-on-join", true)) {
            plugin.getPlayerSnapshotStore().capture(player);
        }

        if (needBuildCage) {
            Material cageMat = plugin.getCosmeticEngine().resolveCageMaterial(player);
            plugin.getCageBuilder().buildCage(cageLoc, cageMat, blockTracker);
        }

        plugin.getScheduler().runForEntity(player, () -> {
            player.getInventory().clear();
            player.setGameMode(GameMode.ADVENTURE);
            player.setHealth(20.0);
            player.setFoodLevel(20);
            player.getInventory().setItem(0, plugin.getItemAdapter().buildGuiItem(
                    "BOW", "<yellow><bold>Select Kit <gray>(Right-Click)", List.of(), Map.of(), false, null, null));
            player.getInventory().setItem(1, plugin.getItemAdapter().buildGuiItem(
                    "NETHER_STAR", "<aqua><bold>Vote Modifiers <gray>(Right-Click)", List.of(), Map.of(), false, null, null));
            player.getInventory().setItem(8, plugin.getItemAdapter().buildGuiItem(
                    "RED_BED", "<red><bold>Leave Match <gray>(Right-Click)", List.of(), Map.of(), false, null, null));
            player.teleportAsync(cageLoc.clone().add(0.5, 0.2, 0.5));
            if (!teammateNames.isEmpty()) {
                plugin.getTextEngine().sendRaw(player,
                        "<light_purple>Team #" + (teamId + 1) + " <gray>— paired with <white>" + String.join(", ", teammateNames));
            }
        });

        broadcastKey("joined-arena", Map.of(
                "player", player.getName(),
                "arena", arena.getDisplayName(),
                "count", String.valueOf(alivePlayers.size()),
                "max", String.valueOf(arena.getMaxPlayers())
        ));
        return true;
    }

    private int allocateTeamSlot() {
        int teamSize = Math.max(1, arena.getMode().getTeamSize());
        int spawnCount = arena.getIslandSpawns().size();
        if (teamSize > 1) {
            for (int i = 0; i < spawnCount; i++) {
                Set<UUID> roster = teamRosters.get(i);
                if (roster != null && !roster.isEmpty() && roster.size() < teamSize) {
                    return i;
                }
            }
        }
        for (int i = 0; i < spawnCount; i++) {
            Set<UUID> roster = teamRosters.get(i);
            if (roster == null || roster.isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    public void removePlayer(Player player, boolean restoreState) {
        UUID id = player.getUniqueId();
        boolean online = player.isOnline();
        boolean wasActiveAlive = false;

        synchronized (stateLock) {
            boolean wasAlive = alivePlayers.remove(id);
            allParticipants.remove(id);
            lastKnownHealth.remove(id);
            Integer teamId = playerTeams.remove(id);
            if (teamId != null) {
                Set<UUID> roster = teamRosters.get(teamId);
                if (roster != null) roster.remove(id);
            }

            if (wasAlive && (state == GameState.ACTIVE || state == GameState.REFILL || state == GameState.SUDDEN_DEATH)) {
                wasActiveAlive = true;
            } else {
                Location cage = assignedCages.remove(id);
                if (teamId != null && cage != null && (state == GameState.WAITING || state == GameState.STARTING)) {
                    Set<UUID> roster = teamRosters.get(teamId);
                    if (roster == null || roster.isEmpty()) {
                        teamCages.remove(teamId);
                        plugin.getCageBuilder().breakCage(cage);
                    }
                }
            }
        }

        plugin.getSpectatorManager().exitSpectator(player);
        plugin.getSidebarManager().clearHud(player);
        plugin.getCombatManager().clearPlayer(id);

        if (wasActiveAlive) {
            handleEliminationInternal(player, true, false);
        } else {
            broadcastKey("left-arena", Map.of("player", player.getName()));
        }

        // Only restore & teleport if online; offline players keep their snapshot in DB until rejoin.
        if (restoreState && online) {
            player.teleportAsync(plugin.getConfigManager().getLobbySpawn()).thenRun(() ->
                    plugin.getPlayerSnapshotStore().restoreIfPresent(player));
        }
    }

    public void tickSecond() {
        updateAllHuds();
        boolean shouldStart = false;
        synchronized (stateLock) {
            switch (state) {
                case STARTING -> {
                    int teamSize = Math.max(1, arena.getMode().getTeamSize());
                    boolean enoughTeams = teamSize == 1 || getAliveTeamCount() >= 2 || arena.getIslandSpawns().size() < 2;
                    if (alivePlayers.size() < arena.getMinPlayers() || !enoughTeams) {
                        state = GameState.WAITING;
                        return;
                    }
                    if (countdownSeconds <= 5 && countdownSeconds > 0) {
                        broadcastKey("match-starting", Map.of("seconds", String.valueOf(countdownSeconds)));
                    }
                    if (countdownSeconds <= 0) {
                        state = GameState.ACTIVE;
                        elapsedGameSeconds = 0;
                        startedAtMillis = System.currentTimeMillis();
                        shouldStart = true;
                    } else {
                        countdownSeconds--;
                    }
                }
                case ACTIVE, REFILL, SUDDEN_DEATH -> {
                    elapsedGameSeconds++;
                    int toRefill = getSecondsUntilNextEvent();
                    plugin.getHologramDisplayManager().updateArenaHolograms(
                            arena.getId(), "<aqua>Refill in <white>" + toRefill + "s");

                    if (elapsedGameSeconds > 0 && elapsedGameSeconds % refillIntervalSeconds == 0) {
                        String chestVote = voteSession.getWinner(VoteCategory.CHEST_TIER);
                        boolean regen = plugin.getConfigManager().getMainConfig()
                                .getBoolean("gameplay.regenerate-broken-chests-on-refill", true);
                        plugin.getSmartLootEngine().populateArenaChests(arena, chestVote, regen);
                        broadcastKey("chests-refilled", Map.of());
                    }

                    if (state != GameState.SUDDEN_DEATH && elapsedGameSeconds >= suddenDeathSeconds) {
                        state = GameState.SUDDEN_DEATH;
                        String endgame = voteSession.getWinner(VoteCategory.ENDGAME);
                        broadcastKey("sudden-death", Map.of("event", endgame));
                        plugin.getEndgameController().triggerSuddenDeath(this, endgame);
                    }
                }
                default -> {}
            }
        }
        if (shouldStart) {
            startMatch();
        } else if (state == GameState.ACTIVE || state == GameState.REFILL || state == GameState.SUDDEN_DEATH) {
            checkWinCondition();
        }
    }

    private void startMatch() {
        plugin.getResetEngine().getJournal().markDirty(arena.getId());

        String chestTier = voteSession.getWinner(VoteCategory.CHEST_TIER);
        String healthVote = voteSession.getWinner(VoteCategory.HEALTH);
        String modVote = voteSession.getWinner(VoteCategory.MODIFIER);

        plugin.getSmartLootEngine().populateArenaChests(arena, chestTier, true);
        for (Location chestLoc : arena.getClassifiedChests().keySet()) {
            plugin.getHologramDisplayManager().spawnChestHologram(arena.getId(), chestLoc, "<aqua>Looted");
        }

        int fallImmunity = plugin.getConfigManager().getMainConfig()
                .getInt("gameplay.cage-drop-fall-immunity-seconds", 5);

        for (Location cage : teamCages.values()) {
            plugin.getCageBuilder().breakCage(cage);
        }

        double maxHearts = switch (healthVote) {
            case "HEARTS_15" -> 30.0;
            case "HEARTS_20" -> 40.0;
            default -> 20.0;
        };

        for (UUID id : alivePlayers) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            plugin.getAntiCheatBridge().grantTemporaryExemption(p, fallImmunity);
            plugin.getCombatManager().grantFallImmunity(id, fallImmunity);
            PlayerProfile profile = plugin.getPlayerDataCache().getOrCreate(id, p.getName());
            profile.incrementGamesPlayed();

            plugin.getScheduler().runForEntity(p, () -> {
                p.setGameMode(GameMode.SURVIVAL);
                p.getInventory().clear();
                var hpAttr = p.getAttribute(Attribute.MAX_HEALTH);
                if (hpAttr != null) hpAttr.setBaseValue(maxHearts);
                p.setHealth(maxHearts);
                p.setFoodLevel(20);
                plugin.getCombatManager().applyCombatProfile(p, arena.getCombatProfile());
                applySelectedKit(p, profile);
                applyVotedModifier(p, modVote);
            });
        }

        broadcastKey("match-started", Map.of());
        Bukkit.getPluginManager().callEvent(new GameStartEvent(arena.getId(), arena.getMode(), alivePlayers));
    }

    private void applySelectedKit(Player player, PlayerProfile profile) {
        KitDefinition kit = plugin.getConfigManager().getKits().getOrDefault(
                profile.getSelectedKit(), plugin.getConfigManager().getKits().get("default"));
        if (kit != null && (!isKitPermitted(player, kit) || !isKitAllowedInMode(kit))) {
            kit = plugin.getConfigManager().getKits().get("default");
        }
        if (kit == null) return;
        Map<Integer, Integer> customLayout = profile.getKitHotbarLayouts().getOrDefault(kit.getId(), Map.of());

        for (var entry : kit.getSerializedSlotItems().entrySet()) {
            int slot = customLayout.getOrDefault(entry.getKey(), entry.getKey());
            String val = entry.getValue();
            ItemStack item;
            if (val.startsWith("b64:")) {
                item = plugin.getItemAdapter().resolveItem(val, 1);
            } else {
                String[] parts = val.split(":");
                int amt = 1;
                if (parts.length > 1) {
                    try { amt = Math.max(1, Integer.parseInt(parts[1])); } catch (NumberFormatException ignored) {}
                }
                item = plugin.getItemAdapter().resolveItem(parts[0], amt);
            }
            if (slot >= 0 && slot < player.getInventory().getSize()) {
                player.getInventory().setItem(slot, item);
            } else {
                player.getInventory().addItem(item);
            }
        }
    }

    private boolean isKitPermitted(Player player, KitDefinition kit) {
        String perm = kit.getPermission();
        return perm == null || perm.isBlank() || player.hasPermission(perm);
    }

    private boolean isKitAllowedInMode(KitDefinition kit) {
        String scope = kit.getModeScope();
        if (scope == null || scope.isBlank() || scope.equalsIgnoreCase("ALL")) return true;
        String modeName = arena.getMode().name();
        return modeName.contains(scope.toUpperCase());
    }

    private void applyVotedModifier(Player p, String mod) {
        switch (mod) {
            case "SPEED" -> p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 600, 1));
            case "JUMP" -> p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 20 * 600, 1));
            case "STRENGTH" -> p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 20 * 600, 0));
            default -> {}
        }
    }

    public void handleElimination(Player victim, boolean voidKill) {
        if (!alivePlayers.remove(victim.getUniqueId())) return;
        handleEliminationInternal(victim, voidKill, true);
    }

    private void handleEliminationInternal(Player victim, boolean voidKill, boolean enterSpectator) {
        Optional<UUID> killerOpt = plugin.getCombatManager().getLastAttacker(victim.getUniqueId());
        UUID killerId = killerOpt.orElse(null);
        Set<UUID> assists = plugin.getCombatManager().getAssists(victim.getUniqueId(), killerId);

        PlayerProfile victimProfile = plugin.getPlayerDataCache().getOrCreate(victim.getUniqueId(), victim.getName());
        victimProfile.incrementDeaths();
        if (arena.getMode().isRanked()) victimProfile.applyRankedDelta(-15);
        plugin.getPlayerDataCache().save(victim.getUniqueId());

        var cfg = plugin.getConfigManager().getMainConfig();
        if (killerId != null) {
            Player killer = Bukkit.getPlayer(killerId);
            String killerName = killer != null ? killer.getName() : "Opponent";
            matchKills.merge(killerId, 1, Integer::sum);
            PlayerProfile kp = plugin.getPlayerDataCache().getOrCreate(killerId, killerName);
            kp.incrementKills();
            kp.addCoins(cfg.getDouble("gameplay.rewards.kill-coins", 25));
            kp.addXp(cfg.getLong("gameplay.rewards.kill-xp", 15));
            kp.addSouls(cfg.getInt("gameplay.rewards.kill-souls", 1));
            if (arena.getMode().isRanked()) kp.applyRankedDelta(12);
            plugin.getPlayerDataCache().save(killerId);

            if (killer != null) {
                Location deathLoc = victim.getLocation().clone();
                plugin.getScheduler().runForEntity(killer, () -> plugin.getPerkEngine().triggerOnKill(killer, voidKill));
                plugin.getCosmeticEngine().playKillEffect(killer, deathLoc);
            }
            broadcastKey(voidKill ? "player-void-killed" : "player-killed",
                    Map.of("victim", victim.getName(), "killer", killerName));
        } else {
            broadcastKey("player-fell", Map.of("victim", victim.getName()));
        }

        for (UUID assistId : assists) {
            PlayerProfile ap = plugin.getPlayerDataCache().get(assistId);
            if (ap != null) {
                ap.incrementAssists();
                ap.addCoins(cfg.getDouble("gameplay.rewards.assist-coins", 10));
                ap.addXp(cfg.getLong("gameplay.rewards.assist-xp", 5));
                plugin.getPlayerDataCache().save(assistId);
            }
        }

        plugin.getScheduler().runGlobal(() ->
                Bukkit.getPluginManager().callEvent(new SkywarsKillEvent(arena.getId(), victim.getUniqueId(), killerId, assists, voidKill)));

        if (enterSpectator && victim.isOnline()) {
            plugin.getSpectatorManager().enterSpectator(victim, this);
            Component playAgainLink = plugin.getTextEngine()
                    .parse(plugin.getTextEngine().raw("play-again-prompt", victim.locale()))
                    .clickEvent(ClickEvent.runCommand("/sw quickjoin " + arena.getMode().name()));
            plugin.getScheduler().runForEntity(victim, () -> victim.sendMessage(playAgainLink));
        }

        checkWinCondition();
    }

    private void checkWinCondition() {
        Set<UUID> winners = null;
        synchronized (stateLock) {
            if (state != GameState.ACTIVE && state != GameState.REFILL && state != GameState.SUDDEN_DEATH) return;
            int aliveTeams = getAliveTeamCount();
            if (aliveTeams <= 1) {
                state = GameState.ENDING;
                if (alivePlayers.isEmpty()) {
                    winners = Set.of();
                } else {
                    UUID sample = alivePlayers.iterator().next();
                    Integer winTeam = playerTeams.get(sample);
                    if (winTeam != null) {
                        Set<UUID> roster = teamRosters.getOrDefault(winTeam, Set.of());
                        Set<UUID> resolved = new HashSet<>();
                        for (UUID member : roster) {
                            if (allParticipants.contains(member)) resolved.add(member);
                        }
                        winners = resolved.isEmpty() ? Set.copyOf(alivePlayers) : Set.copyOf(resolved);
                    } else {
                        winners = Set.copyOf(alivePlayers);
                    }
                }
            }
        }
        if (winners != null) {
            endMatch(winners);
        }
    }

    private void endMatch(Set<UUID> winners) {
        long duration = System.currentTimeMillis() - startedAtMillis;
        var cfg = plugin.getConfigManager().getMainConfig();

        List<String> winnerNames = new ArrayList<>();
        for (UUID winId : winners) {
            Player wp = Bukkit.getPlayer(winId);
            String name = wp != null ? wp.getName() : winId.toString();
            winnerNames.add(name);
            PlayerProfile profile = plugin.getPlayerDataCache().getOrCreate(winId, name);
            profile.incrementWins();
            profile.addCoins(cfg.getDouble("gameplay.rewards.win-coins", 150));
            profile.addXp(cfg.getLong("gameplay.rewards.win-xp", 100));
            profile.addSouls(cfg.getInt("gameplay.rewards.win-souls", 5));
            if (arena.getMode().isRanked()) profile.applyRankedDelta(30);
            plugin.getPlayerDataCache().save(winId);
            if (wp != null) {
                plugin.getScheduler().runForEntity(wp, () -> plugin.getCosmeticEngine().playVictoryDance(wp));
            }
        }

        broadcastKey("match-victory", Map.of("winners", winnerNames.isEmpty() ? "Nobody" : String.join(", ", winnerNames)));
        plugin.getScheduler().runGlobal(() ->
                Bukkit.getPluginManager().callEvent(new GameEndEvent(arena.getId(), winners, duration)));

        // After victory celebration, teleport everyone out & run Folia-native arena reset
        plugin.getScheduler().runGlobalDelayed(this::cleanupAndReset, 120L);
    }

    private void cleanupAndReset() {
        synchronized (stateLock) {
            state = GameState.RESETTING;
        }
        plugin.getHologramDisplayManager().clearArenaHolograms(arena.getId());
        for (Entity e : endgameEntities) {
            if (e.isValid()) plugin.getScheduler().runForEntity(e, e::remove);
        }
        endgameEntities.clear();

        World w = arena.resolveWorld();
        if (w != null && arena.getBounds() != null) {
            Location center = new Location(w, arena.getBounds().centerX(), 80, arena.getBounds().centerZ());
            plugin.getScheduler().runAtLocation(center, () -> plugin.getWorldBorderAdapter().resetBorder(w));
        }

        for (UUID id : Set.copyOf(allParticipants)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                plugin.getSpectatorManager().exitSpectator(p);
                plugin.getSidebarManager().clearHud(p);
                plugin.getCombatManager().clearPlayer(id);
                plugin.getMatchManager().untrackPlayer(id);
                p.teleportAsync(plugin.getConfigManager().getLobbySpawn()).thenRun(() ->
                        plugin.getPlayerSnapshotStore().restoreIfPresent(p));
            }
        }

        synchronized (stateLock) {
            alivePlayers.clear();
            allParticipants.clear();
            playerTeams.clear();
            teamRosters.clear();
            teamCages.clear();
            assignedCages.clear();
            matchKills.clear();
            lastKnownHealth.clear();
            voteSession.reset();
        }

        plugin.getResetEngine().resetArena(arena, blockTracker, false, () -> {
            blockTracker.clear();
            synchronized (stateLock) {
                state = GameState.WAITING;
            }
        });
    }

    private void updateAllHuds() {
        for (UUID id : allParticipants) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) {
                plugin.getScheduler().runForEntity(p, () -> {
                    lastKnownHealth.put(p.getUniqueId(), p.getHealth());
                    plugin.getSidebarManager().updateMatchHud(p, this);
                });
            }
        }
    }

    public void broadcastKey(String key, Map<String, String> placeholders) {
        for (UUID id : allParticipants) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) {
                plugin.getTextEngine().send(p, key, placeholders);
            }
        }
    }

    public Arena getArena() { return arena; }
    public GameState getState() { return state; }
    public VoteSession getVoteSession() { return voteSession; }
    public BlockChangeTracker getBlockTracker() { return blockTracker; }
    public Set<UUID> getAlivePlayers() { return alivePlayers; }
    public Set<UUID> getAllParticipants() { return allParticipants; }
    public int getCountdownSeconds() { return countdownSeconds; }
    public int getSecondsUntilNextEvent() {
        int rem = refillIntervalSeconds - (elapsedGameSeconds % refillIntervalSeconds);
        return rem == 0 ? refillIntervalSeconds : rem;
    }
    public boolean isEndedOrResetting() {
        return state == GameState.ENDING || state == GameState.RESETTING || state == GameState.WAITING;
    }
    public boolean areTeammates(UUID a, UUID b) {
        if (a == null || b == null || a.equals(b)) return false;
        Integer ta = playerTeams.get(a);
        Integer tb = playerTeams.get(b);
        return ta != null && ta.equals(tb);
    }

    public int getTeamId(UUID playerId) {
        return playerTeams.getOrDefault(playerId, -1);
    }

    public int getAliveTeamCount() {
        Set<Integer> aliveTeams = new HashSet<>();
        for (UUID id : alivePlayers) {
            Integer t = playerTeams.get(id);
            if (t != null) aliveTeams.add(t);
        }
        return aliveTeams.size();
    }

    public double getLastKnownHealth(UUID playerId) {
        return lastKnownHealth.getOrDefault(playerId, 20.0);
    }

    public void trackEndgameEntity(Entity entity) {
        endgameEntities.add(entity);
    }
}
