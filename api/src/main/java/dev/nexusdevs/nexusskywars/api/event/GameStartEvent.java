package dev.nexusdevs.nexusskywars.api.event;

import dev.nexusdevs.nexusskywars.api.model.GameModeType;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.UUID;

public final class GameStartEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final String arenaId;
    private final GameModeType mode;
    private final Set<UUID> participants;

    public GameStartEvent(String arenaId, GameModeType mode, Set<UUID> participants) {
        super(false);
        this.arenaId = arenaId;
        this.mode = mode;
        this.participants = Set.copyOf(participants);
    }

    public String getArenaId() {
        return arenaId;
    }

    public GameModeType getMode() {
        return mode;
    }

    public Set<UUID> getParticipants() {
        return participants;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
