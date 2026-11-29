package dev.nexusdevs.nexusskywars.api.provider;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface EconomyProvider {
    CompletableFuture<BigDecimal> getBalance(UUID playerId);
    CompletableFuture<Boolean> deposit(UUID playerId, BigDecimal amount);
    CompletableFuture<Boolean> withdraw(UUID playerId, BigDecimal amount);
}
