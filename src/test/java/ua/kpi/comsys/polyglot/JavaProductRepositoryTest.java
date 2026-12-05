package ua.kpi.comsys.polyglot;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import ua.kpi.comsys.polyglot.java.JavaProductRepository;

@Timeout(10)
class JavaProductRepositoryTest {

    @Test
    void returnsPriceOfKnownProduct() {
        BigDecimal price = new JavaProductRepository().findBasePrice(1L);
        assertNotNull(price);
        assertEquals(0, new BigDecimal("19.99").compareTo(price));
    }

    @Test
    void returnsNullForUnknownProduct() {
        assertNull(new JavaProductRepository().findBasePrice(999L));
    }

    @Test
    void simulatesBlockingDelayOfAtLeast150Ms() {
        JavaProductRepository repository = new JavaProductRepository();
        long start = System.nanoTime();
        repository.findBasePrice(1L);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        assertTrue(elapsedMs >= 149, "elapsed = " + elapsedMs);
        assertTrue(elapsedMs < 1000, "elapsed = " + elapsedMs);
    }

    @Test
    void customRepositoryUsesGivenPricesAndNoDelay() {
        JavaProductRepository repository = new JavaProductRepository(Map.of(7L, new BigDecimal("1.50")), 0, 0);
        assertEquals(0, new BigDecimal("1.50").compareTo(repository.findBasePrice(7L)));
        assertNull(repository.findBasePrice(1L));
    }

    @Test
    void exposesStoreLocation() {
        assertEquals("KPI-COMSYS-MAIN", new JavaProductRepository().getStoreLocation());
    }

    @Test
    void constructorValidatesArguments() {
        assertThrows(NullPointerException.class, () -> new JavaProductRepository(null, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new JavaProductRepository(Map.of(), -1, 5));
        assertThrows(IllegalArgumentException.class, () -> new JavaProductRepository(Map.of(), 10, 5));
    }

    @Test
    void interruptedThreadCausesIllegalStateExceptionAndKeepsInterruptFlag() {
        JavaProductRepository repository = new JavaProductRepository();
        Thread.currentThread().interrupt();
        try {
            assertThrows(IllegalStateException.class, () -> repository.findBasePrice(1L));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted(); // скинути прапорець, щоб не вплинути на інші тести
        }
    }
}
