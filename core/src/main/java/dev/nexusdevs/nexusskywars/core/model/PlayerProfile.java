package dev.nexusdevs.nexusskywars.core.model;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerProfile {
    private final UUID uuid;
    private String lastKnownName;
    private long version;
    private double coins;
    private int souls;
    private long xp;
    private int wins;
    private int kills;
    private int deaths;
    private int assists;
    private int gamesPlayed;
    private int rankedRating;
    private String selectedKit = "default";
    private String prestigeScheme = "STONE";
    private String prestigeEmblem = "STAR";
    private final Set<String> unlockedKits = ConcurrentHashMap.newKeySet();
    private final Set<String> favoriteKits = ConcurrentHashMap.newKeySet();
    private final Set<String> unlockedCosmetics = ConcurrentHashMap.newKeySet();
    private final Map<CosmeticDefinition.Category, String> equippedCosmetics = new ConcurrentHashMap<>();
    private final Map<String, Integer> perkTiers = new ConcurrentHashMap<>();
    private final Map<String, Map<Integer, Integer>> kitHotbarLayouts = new ConcurrentHashMap<>();
    private final Map<String, Integer> headCollection = new ConcurrentHashMap<>();

    public PlayerProfile(UUID uuid, String lastKnownName) {
        this.uuid = uuid;
        this.lastKnownName = lastKnownName;
        this.unlockedKits.add("default");
        this.equippedCosmetics.put(CosmeticDefinition.Category.CAGE, "glass_default");
        this.equippedCosmetics.put(CosmeticDefinition.Category.VICTORY_DANCE, "firework_frenzy");
    }

    public UUID getUuid() { return uuid; }
    public String getLastKnownName() { return lastKnownName; }
    public void setLastKnownName(String name) { this.lastKnownName = name; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public double getCoins() { return coins; }
    public void setCoins(double coins) { this.coins = Math.max(0, coins); }
    public void addCoins(double delta) { this.coins = Math.max(0, this.coins + delta); }
    public int getSouls() { return souls; }
    public void setSouls(int souls) { this.souls = Math.max(0, souls); }
    public void addSouls(int delta) { this.souls = Math.max(0, Math.min(250, this.souls + delta)); }
    public long getXp() { return xp; }
    public void setXp(long xp) { this.xp = Math.max(0, xp); }
    public void addXp(long delta) { this.xp = Math.max(0, this.xp + delta); }
    public int getWins() { return wins; }
    public void setWins(int wins) { this.wins = wins; }
    public void incrementWins() { this.wins++; }
    public int getKills() { return kills; }
    public void setKills(int kills) { this.kills = kills; }
    public void incrementKills() { this.kills++; }
    public int getDeaths() { return deaths; }
    public void setDeaths(int deaths) { this.deaths = deaths; }
    public void incrementDeaths() { this.deaths++; }
    public int getAssists() { return assists; }
    public void setAssists(int assists) { this.assists = assists; }
    public void incrementAssists() { this.assists++; }
    public int getGamesPlayed() { return gamesPlayed; }
    public void setGamesPlayed(int gamesPlayed) { this.gamesPlayed = gamesPlayed; }
    public void incrementGamesPlayed() { this.gamesPlayed++; }
    public int getRankedRating() { return rankedRating; }
    public void setRankedRating(int rating) { this.rankedRating = Math.max(0, rating); }
    public String getSelectedKit() { return selectedKit; }
    public void setSelectedKit(String selectedKit) { this.selectedKit = selectedKit; }
    public String getPrestigeScheme() { return prestigeScheme; }
    public void setPrestigeScheme(String prestigeScheme) { this.prestigeScheme = prestigeScheme; }
    public String getPrestigeEmblem() { return prestigeEmblem; }
    public void setPrestigeEmblem(String prestigeEmblem) { this.prestigeEmblem = prestigeEmblem; }
    public Set<String> getUnlockedKits() { return unlockedKits; }
    public Set<String> getFavoriteKits() { return favoriteKits; }
    public Set<String> getUnlockedCosmetics() { return unlockedCosmetics; }
    public Map<CosmeticDefinition.Category, String> getEquippedCosmetics() { return equippedCosmetics; }
    public Map<String, Integer> getPerkTiers() { return perkTiers; }
    public Map<String, Map<Integer, Integer>> getKitHotbarLayouts() { return kitHotbarLayouts; }
    public Map<String, Integer> getHeadCollection() { return headCollection; }

    public int getPerkTier(String perkId) {
        return perkTiers.getOrDefault(perkId, 0);
    }

    public String getEquippedCosmetic(CosmeticDefinition.Category category) {
        return equippedCosmetics.get(category);
    }

    /**
     * Ranked rating floor every 100 points up to 1000.
     */
    public void applyRankedDelta(int delta) {
        if (delta >= 0) {
            this.rankedRating += delta;
        } else {
            int floor = Math.min(1000, (this.rankedRating / 100) * 100);
            this.rankedRating = Math.max(floor, this.rankedRating + delta);
        }
    }
}
