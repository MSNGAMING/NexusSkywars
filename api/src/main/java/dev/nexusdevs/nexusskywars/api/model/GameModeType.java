package dev.nexusdevs.nexusskywars.api.model;

public enum GameModeType {
    SOLO_NORMAL("Solo Normal", 1, 12, false, false),
    SOLO_INSANE("Solo Insane", 1, 12, true, false),
    DOUBLES_NORMAL("Doubles Normal", 2, 24, false, false),
    DOUBLES_INSANE("Doubles Insane", 2, 24, true, false),
    RANKED_MINI("Ranked Mini", 1, 4, true, true),
    DUELS("SkyWars Duels", 1, 2, false, false),
    LAB_TNT_MADNESS("Lab: TNT Madness", 1, 12, true, false),
    LAB_LUCKY_BLOCKS("Lab: Lucky Blocks", 1, 12, true, false),
    LAB_SLIME("Lab: Slime", 1, 12, true, false),
    LAB_RUSH("Lab: Rush", 1, 12, true, false),
    LAB_FLOOR_IS_LAVA("Lab: Floor is Lava", 1, 12, true, false),
    PRIVATE_HOST("Private Game", 1, 12, false, false);

    private final String displayName;
    private final int teamSize;
    private final int defaultMaxPlayers;
    private final boolean insaneLoot;
    private final boolean ranked;

    GameModeType(String displayName, int teamSize, int defaultMaxPlayers, boolean insaneLoot, boolean ranked) {
        this.displayName = displayName;
        this.teamSize = teamSize;
        this.defaultMaxPlayers = defaultMaxPlayers;
        this.insaneLoot = insaneLoot;
        this.ranked = ranked;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getTeamSize() {
        return teamSize;
    }

    public int getDefaultMaxPlayers() {
        return defaultMaxPlayers;
    }

    public boolean isInsaneLoot() {
        return insaneLoot;
    }

    public boolean isRanked() {
        return ranked;
    }
}
