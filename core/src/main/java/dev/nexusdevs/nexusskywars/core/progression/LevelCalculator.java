package dev.nexusdevs.nexusskywars.core.progression;

public final class LevelCalculator {
    private static final int[] EARLY_THRESHOLDS = {0, 20, 70, 150, 250, 500, 1000, 2000, 3500, 6000, 10000};
    private static final long XP_PER_LEVEL_AFTER_10 = 10_000L;

    private LevelCalculator() {}

    public static int levelForXp(long xp) {
        if (xp < 0) return 1;
        for (int i = EARLY_THRESHOLDS.length - 1; i >= 0; i--) {
            if (xp >= EARLY_THRESHOLDS[i]) {
                if (i == EARLY_THRESHOLDS.length - 1) {
                    long extra = (xp - EARLY_THRESHOLDS[i]) / XP_PER_LEVEL_AFTER_10;
                    return (int) Math.min(10_000, 11 + extra);
                }
                return i + 1;
            }
        }
        return 1;
    }

    public static String prestigeColorTag(int level) {
        if (level >= 100) return "<gradient:#ff55ff:#55ffff>";
        if (level >= 50) return "<light_purple>";
        if (level >= 40) return "<red>";
        if (level >= 30) return "<dark_green>";
        if (level >= 20) return "<aqua>";
        if (level >= 15) return "<gold>";
        if (level >= 10) return "<white>";
        return "<gray>";
    }

    public static String rankedDivision(int rating) {
        if (rating >= 2000) return "<dark_red>Masters";
        if (rating >= 1500) return "<aqua>Diamond";
        if (rating >= 1000) return "<gold>Gold";
        if (rating >= 500) return "<white>Iron";
        return "<gray>Stone";
    }
}
