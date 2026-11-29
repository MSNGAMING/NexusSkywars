package dev.nexusdevs.nexusskywars.api.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

public final class SkywarsKillEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final String arenaId;
    private final UUID victimId;
    private final @Nullable UUID killerId;
    private final Set<UUID> assists;
    private final boolean voidKill;

    public SkywarsKillEvent(String arenaId, UUID victimId, @Nullable UUID killerId, Set<UUID> assists, boolean voidKill) {
        super(false);
        this.arenaId = arenaId;
        this.victimId = victimId;
        this.killerId = killerId;
        this.assists = Set.copyOf(assists);
        this.voidKill = voidKill;
    }

    public String getArenaId() {
        return arenaId;
    }

    public UUID getVictimId() {
        return victimId;
    }

    public @Nullable UUID getKillerId() {
        return killerId;
    }

    public Set<UUID> getAssists() {
        return assists;
    }

    public boolean isVoidKill() {
        return voidKill;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
