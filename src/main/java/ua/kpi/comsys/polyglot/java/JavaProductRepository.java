package ua.kpi.comsys.polyglot.java;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import org.jspecify.annotations.Nullable;

/**
 * Репозиторій цін товарів. Імітує блокуючий запит до бази даних (150-250 мс).
 */
public class JavaProductRepository {

    private static final int DEFAULT_MIN_DELAY_MS = 150;
    private static final int DEFAULT_MAX_DELAY_MS = 250;

    private final Map<Long, BigDecimal> basePrices;
    private final int minDelayMs;
    private final int maxDelayMs;

    /**
     * Репозиторій зі стандартним набором товарів (id 1-10) та затримкою 150-250 мс.
     */
    public JavaProductRepository() {
        this(defaultPrices(), DEFAULT_MIN_DELAY_MS, DEFAULT_MAX_DELAY_MS);
    }

    public JavaProductRepository(Map<Long, BigDecimal> basePrices, int minDelayMs, int maxDelayMs) {
        Objects.requireNonNull(basePrices, "Base prices required");
        if (minDelayMs < 0 || maxDelayMs < minDelayMs) {
            throw new IllegalArgumentException("Invalid delay range");
        }
        this.basePrices = Map.copyOf(basePrices);
        this.minDelayMs = minDelayMs;
        this.maxDelayMs = maxDelayMs;
    }

    /**
     * Повертає базову ціну товару або {@code null}, якщо товар невідомий.
     */
    public @Nullable BigDecimal findBasePrice(long productId) {
        simulateBlockingIo();
        return basePrices.get(productId);
    }

    public String getStoreLocation() {
        return "KPI-COMSYS-MAIN";
    }

    private void simulateBlockingIo() {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextInt(minDelayMs, maxDelayMs + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while reading product price", e);
        }
    }

    private static Map<Long, BigDecimal> defaultPrices() {
        return Map.of(
                1L, new BigDecimal("19.99"),
                2L, new BigDecimal("49.50"),
                3L, new BigDecimal("5.25"),
                4L, new BigDecimal("120.00"),
                5L, new BigDecimal("75.10"),
                6L, new BigDecimal("9.99"),
                7L, new BigDecimal("249.90"),
                8L, new BigDecimal("15.00"),
                9L, new BigDecimal("33.33"),
                10L, new BigDecimal("60.00"));
    }
}
