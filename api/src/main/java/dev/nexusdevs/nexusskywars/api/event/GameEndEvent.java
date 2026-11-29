package dev.nexusdevs.nexusskywars.api.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.UUID;

public final class GameEndEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final String arenaId;
    private final Set<UUID> winners;
    private final long durationMillis;

    public GameEndEvent(String arenaId, Set<UUID> winners, long durationMillis) {
        super(false);
        this.arenaId = arenaId;
        this.winners = Set.copyOf(winners);
        this.durationMillis = durationMillis;
    }

    public String getArenaId() {
        return arenaId;
    }

    public Set<UUID> getWinners() {
        return winners;
    }

    public long getDurationMillis() {
        return durationMillis;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
