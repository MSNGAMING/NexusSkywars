package dev.nexusdevs.nexusskywars.api.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

public final class ArenaResetCompleteEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final String arenaId;
    private final String strategyUsed;
    private final long elapsedMillis;
    private final int chunksProcessed;

    public ArenaResetCompleteEvent(String arenaId, String strategyUsed, long elapsedMillis, int chunksProcessed) {
        super(false);
        this.arenaId = arenaId;
        this.strategyUsed = strategyUsed;
        this.elapsedMillis = elapsedMillis;
        this.chunksProcessed = chunksProcessed;
    }

    public String getArenaId() {
        return arenaId;
    }

    public String getStrategyUsed() {
        return strategyUsed;
    }

    public long getElapsedMillis() {
        return elapsedMillis;
    }

    public int getChunksProcessed() {
        return chunksProcessed;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
