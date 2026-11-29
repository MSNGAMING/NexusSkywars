package dev.nexusdevs.nexusskywars.paper;

import dev.nexusdevs.nexusskywars.api.NexusSkywarsAPI;
import dev.nexusdevs.nexusskywars.api.model.GameModeType;
import dev.nexusdevs.nexusskywars.api.model.GameState;
import dev.nexusdevs.nexusskywars.paper.arena.Arena;
import dev.nexusdevs.nexusskywars.paper.arena.ArenaManager;
import dev.nexusdevs.nexusskywars.paper.arena.CageBuilder;
import dev.nexusdevs.nexusskywars.paper.arena.HologramDisplayManager;
import dev.nexusdevs.nexusskywars.paper.arena.reset.ChunkColumnResetEngine;
import dev.nexusdevs.nexusskywars.paper.command.DoctorCommand;
import dev.nexusdevs.nexusskywars.paper.command.PerfCommand;
import dev.nexusdevs.nexusskywars.paper.command.SkywarsCommand;
import dev.nexusdevs.nexusskywars.paper.config.ConfigManager;
import dev.nexusdevs.nexusskywars.paper.display.SidebarManager;
import dev.nexusdevs.nexusskywars.paper.game.*;
import dev.nexusdevs.nexusskywars.paper.gui.admin.ArenaSetupWand;
import dev.nexusdevs.nexusskywars.paper.gui.bedrock.BedrockFormBridge;
import dev.nexusdevs.nexusskywars.paper.gui.engine.MenuListener;
import dev.nexusdevs.nexusskywars.paper.gui.engine.MenuManager;
import dev.nexusdevs.nexusskywars.paper.gui.input.ChatInputFallback;
import dev.nexusdevs.nexusskywars.paper.gui.input.InputBridge;
import dev.nexusdevs.nexusskywars.paper.hooks.AntiCheatBridge;
import dev.nexusdevs.nexusskywars.paper.hooks.CustomAssetResolver;
import dev.nexusdevs.nexusskywars.paper.hooks.PlaceholderHook;
import dev.nexusdevs.nexusskywars.paper.platform.*;
import dev.nexusdevs.nexusskywars.paper.storage.PlayerDataCache;
import dev.nexusdevs.nexusskywars.paper.storage.PlayerSnapshotStore;
import dev.nexusdevs.nexusskywars.paper.storage.SqlStorageManager;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class NexusSkywarsPlugin extends JavaPlugin implements NexusSkywarsAPI {

    private VersionSupport versionSupport;
    private PlatformScheduler scheduler;
    private TextEngine textEngine;
    private CustomAssetResolver customAssetResolver;
    private AntiCheatBridge antiCheatBridge;
    private ItemAdapter itemAdapter;
    private WorldBorderAdapter worldBorderAdapter;
    private ConfigManager configManager;
    private SqlStorageManager storageManager;
    private PlayerDataCache playerDataCache;
    private PlayerSnapshotStore playerSnapshotStore;
    private BedrockFormBridge bedrockFormBridge;
    private InputBridge inputBridge;
    private MenuManager menuManager;
    private ArenaSetupWand arenaSetupWand;
    private ArenaManager arenaManager;
    private CageBuilder cageBuilder;
    private HologramDisplayManager hologramDisplayManager;
    private ChunkColumnResetEngine resetEngine;
    private SmartLootEngine smartLootEngine;
    private CombatManager combatManager;
    private SpectatorManager spectatorManager;
    private PerkEngine perkEngine;
    private CosmeticEngine cosmeticEngine;
    private EndgameController endgameController;
    private SidebarManager sidebarManager;
    private MatchManager matchManager;
    private DoctorCommand doctorCommand;
    private PerfCommand perfCommand;

    @Override
    public void onEnable() {
        this.versionSupport = new VersionSupport();
        this.scheduler = new PlatformScheduler(this);
        this.textEngine = new TextEngine();
        this.customAssetResolver = new CustomAssetResolver();
        this.antiCheatBridge = new AntiCheatBridge();
        this.itemAdapter = new ItemAdapter(versionSupport, textEngine, customAssetResolver);
        this.worldBorderAdapter = new WorldBorderAdapter(versionSupport);

        this.configManager = new ConfigManager(this, textEngine);
        this.configManager.reloadAll();

        this.storageManager = new SqlStorageManager(this);
        this.storageManager.initialize(configManager.getMainConfig());
        this.playerDataCache = new PlayerDataCache(storageManager);
        this.playerSnapshotStore = new PlayerSnapshotStore(storageManager, itemAdapter, scheduler);

        this.bedrockFormBridge = new BedrockFormBridge(this);
        ChatInputFallback chatFallback = new ChatInputFallback(this);
        this.inputBridge = new InputBridge(this, chatFallback);
        this.menuManager = new MenuManager(this);
        this.arenaSetupWand = new ArenaSetupWand(this);

        this.arenaManager = new ArenaManager(this);
        this.arenaManager.loadAll();
        this.cageBuilder = new CageBuilder(scheduler);
        this.hologramDisplayManager = new HologramDisplayManager(this);
        this.resetEngine = new ChunkColumnResetEngine(this);
        this.smartLootEngine = new SmartLootEngine(this);
        this.combatManager = new CombatManager(this);
        this.spectatorManager = new SpectatorManager(this);
        this.perkEngine = new PerkEngine(this);
        this.cosmeticEngine = new CosmeticEngine(this);
        this.endgameController = new EndgameController(this);
        this.sidebarManager = new SidebarManager(this);
        this.matchManager = new MatchManager(this);
        this.doctorCommand = new DoctorCommand(this);
        this.perfCommand = new PerfCommand(this);

        // Register listeners
        var pm = Bukkit.getPluginManager();
        pm.registerEvents(new MenuListener(this), this);
        pm.registerEvents(chatFallback, this);
        pm.registerEvents(arenaSetupWand, this);
        pm.registerEvents(new GameEventListener(this), this);

        // Register Paper Brigadier commands (/sw, /skywars, /nexusskywars)
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            SkywarsCommand cmd = new SkywarsCommand(this);
            event.registrar().register("sw", "NexusSkywars main command", List.of("skywars", "nexusskywars"), cmd);
        });

        // Recover any arenas marked dirty from a previous unclean shutdown
        Set<String> dirtyArenas = resetEngine.getJournal().findDirtyArenas();
        for (String arenaId : dirtyArenas) {
            Arena arena = arenaManager.getArena(arenaId);
            if (arena != null && resetEngine.hasSnapshot(arenaId)) {
                getLogger().warning("Crash-recovery restoring dirty arena: " + arenaId);
                resetEngine.resetArena(arena, null, true, () -> getLogger().info("Recovered arena: " + arenaId));
            }
        }

        // Start match engine
        matchManager.initializeArenas();

        // Register optional PlaceholderAPI hook
        if (pm.isPluginEnabled("PlaceholderAPI")) {
            new PlaceholderHook(this).register();
        }

        // Expose public API service
        Bukkit.getServicesManager().register(NexusSkywarsAPI.class, this, this, ServicePriority.Normal);

        getLogger().info("NexusSkywars v" + getPluginMeta().getVersion() + " by NexusDevs enabled on " +
                versionSupport.getServerBrandSummary());
    }

    @Override
    public void onDisable() {
        if (playerDataCache != null) playerDataCache.saveAll();
        if (scheduler != null) scheduler.cancelAll();
        if (storageManager != null) storageManager.shutdown();
    }

    // --- Public API ---
    @Override public boolean isInGame(UUID playerId) { return matchManager.getPlayerMatch(playerId) != null; }
    @Override public Optional<String> getArenaId(UUID playerId) {
        GameMatch m = matchManager.getPlayerMatch(playerId);
        return m == null ? Optional.empty() : Optional.of(m.getArena().getId());
    }
    @Override public Optional<GameState> getArenaState(String arenaId) {
        GameMatch m = matchManager.getMatch(arenaId);
        return m == null ? Optional.empty() : Optional.of(m.getState());
    }
    @Override public boolean joinQuickMatch(Player player, GameModeType mode) { return matchManager.joinQuickMatch(player, mode); }
    @Override public boolean leaveMatch(Player player) { return matchManager.leaveMatch(player); }
    @Override public String getPluginVersion() { return getPluginMeta().getVersion(); }

    // --- Internal Accessors ---
    public VersionSupport getVersionSupport() { return versionSupport; }
    public PlatformScheduler getScheduler() { return scheduler; }
    public TextEngine getTextEngine() { return textEngine; }
    public CustomAssetResolver getCustomAssetResolver() { return customAssetResolver; }
    public AntiCheatBridge getAntiCheatBridge() { return antiCheatBridge; }
    public ItemAdapter getItemAdapter() { return itemAdapter; }
    public WorldBorderAdapter getWorldBorderAdapter() { return worldBorderAdapter; }
    public ConfigManager getConfigManager() { return configManager; }
    public SqlStorageManager getStorageManager() { return storageManager; }
    public PlayerDataCache getPlayerDataCache() { return playerDataCache; }
    public PlayerSnapshotStore getPlayerSnapshotStore() { return playerSnapshotStore; }
    public BedrockFormBridge getBedrockFormBridge() { return bedrockFormBridge; }
    public InputBridge getInputBridge() { return inputBridge; }
    public MenuManager getMenuManager() { return menuManager; }
    public ArenaSetupWand getArenaSetupWand() { return arenaSetupWand; }
    public ArenaManager getArenaManager() { return arenaManager; }
    public CageBuilder getCageBuilder() { return cageBuilder; }
    public HologramDisplayManager getHologramDisplayManager() { return hologramDisplayManager; }
    public ChunkColumnResetEngine getResetEngine() { return resetEngine; }
    public SmartLootEngine getSmartLootEngine() { return smartLootEngine; }
    public CombatManager getCombatManager() { return combatManager; }
    public SpectatorManager getSpectatorManager() { return spectatorManager; }
    public PerkEngine getPerkEngine() { return perkEngine; }
    public CosmeticEngine getCosmeticEngine() { return cosmeticEngine; }
    public EndgameController getEndgameController() { return endgameController; }
    public SidebarManager getSidebarManager() { return sidebarManager; }
    public MatchManager getMatchManager() { return matchManager; }
    public DoctorCommand getDoctorCommand() { return doctorCommand; }
    public PerfCommand getPerfCommand() { return perfCommand; }
}
