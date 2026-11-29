package dev.nexusdevs.nexusskywars.paper.arena.reset;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/**
 * Crash-recovery journal marking arenas that were mid-match or mid-reset during an unclean
 * shutdown so they are guaranteed a full snapshot restore on next startup.
 */
public final class ResetJournal {
    private final Path journalDir;

    public ResetJournal(Path dataFolder) {
        this.journalDir = dataFolder.resolve("reset-journal");
        try {
            Files.createDirectories(journalDir);
        } catch (IOException ignored) {}
    }

    public void markDirty(String arenaId) {
        try {
            Files.writeString(journalDir.resolve(arenaId + ".dirty"), String.valueOf(System.currentTimeMillis()));
        } catch (IOException ignored) {}
    }

    public void markClean(String arenaId) {
        try {
            Files.deleteIfExists(journalDir.resolve(arenaId + ".dirty"));
        } catch (IOException ignored) {}
    }

    public Set<String> findDirtyArenas() {
        Set<String> dirty = new HashSet<>();
        try (var stream = Files.list(journalDir)) {
            stream.filter(p -> p.getFileName().toString().endsWith(".dirty"))
                    .forEach(p -> dirty.add(p.getFileName().toString().replace(".dirty", "")));
        } catch (IOException ignored) {}
        return dirty;
    }
}
