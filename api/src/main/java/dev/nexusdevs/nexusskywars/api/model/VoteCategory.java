package dev.nexusdevs.nexusskywars.api.model;

import java.util.List;

public enum VoteCategory {
    CHEST_TIER("Chest Loot", List.of("BASIC", "NORMAL", "OVERPOWERED")),
    TIME("World Time", List.of("DAWN", "NOON", "SUNSET", "NIGHT")),
    WEATHER("Weather", List.of("SUN", "RAIN", "THUNDER")),
    HEALTH("Max Health", List.of("HEARTS_10", "HEARTS_15", "HEARTS_20", "UHC")),
    PROJECTILES("Projectiles", List.of("NONE", "NORMAL", "SOFT_BREAK", "EXPLOSIVE")),
    MODIFIER("Game Modifier", List.of("NONE", "SPEED", "JUMP", "STRENGTH")),
    ENDGAME("Endgame Event", List.of("DRAGON", "BORDER_SHRINK", "TNT_RAIN", "WITHER"));

    private final String displayName;
    private final List<String> options;

    VoteCategory(String displayName, List<String> options) {
        this.displayName = displayName;
        this.options = options;
    }

    public String getDisplayName() {
        return displayName;
    }

    public List<String> getOptions() {
        return options;
    }
}
