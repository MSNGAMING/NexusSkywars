package dev.nexusdevs.nexusskywars.core.model;

import java.util.List;

public record CosmeticDefinition(
        String id,
        Category category,
        String displayName,
        String iconMaterial,
        String valueData,
        double price,
        String rarity,
        boolean bedrockMountSafe,
        List<String> lore
) {
    public enum Category {
        CAGE("Cages"),
        BALLOON("Cage Balloons"),
        KILL_EFFECT("Kill Effects"),
        DEATH_CRY("Death Cries"),
        KILL_MESSAGE("Kill Messages"),
        PROJECTILE_TRAIL("Projectile Trails"),
        VICTORY_DANCE("Victory Dances"),
        WIN_BLOCK("Win Blocks"),
        TAUNT("Taunts");

        private final String displayName;
        Category(String displayName) { this.displayName = displayName; }
        public String getDisplayName() { return displayName; }
    }
}
