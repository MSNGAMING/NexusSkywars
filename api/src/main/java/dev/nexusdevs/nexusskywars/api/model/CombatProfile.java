package dev.nexusdevs.nexusskywars.api.model;

public enum CombatProfile {
    MODERN("Modern 1.21-26.3 PvP"),
    LEGACY_1_8("Legacy 1.8 No-Cooldown");

    private final String displayName;

    CombatProfile(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
