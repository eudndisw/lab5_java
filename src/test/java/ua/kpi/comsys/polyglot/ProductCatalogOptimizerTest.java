package ua.kpi.comsys.polyglot;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import ua.kpi.comsys.polyglot.java.JavaProductRepository;
import ua.kpi.comsys.polyglot.java.PricingSummary;
import ua.kpi.comsys.polyglot.kotlin.ProductCatalogOptimizer;
import ua.kpi.comsys.polyglot.kotlin.ProductExtensionsKt;

/**
 * Перевіряє Kotlin-сервіс "з боку Java": ідіоматичний виклик без .Companion,
 * перегрузки за замовчуванням, extension-функція як статичний метод, віртуальні потоки.
 */
@Timeout(15)
class ProductCatalogOptimizerTest {

    private final List<ProductCatalogOptimizer> toClose = new ArrayList<>();

    /** Швидкий репозиторій без затримки: товар 1 = 10.50, товар 2 = 20.25. */
    private static JavaProductRepository fastRepository() {
        return new JavaProductRepository(Map.of(1L, new BigDecimal("10.50"), 2L, new BigDecimal("20.25")), 0, 0);
    }

    private ProductCatalogOptimizer optimizer(JavaProductRepository repository) {
        ProductCatalogOptimizer optimizer = new ProductCatalogOptimizer(repository);
        toClose.add(optimizer);
        return optimizer;
    }

    @AfterEach
    void tearDown() {
        toClose.forEach(ProductCatalogOptimizer::close);
    }

    // результати

    @Test
    void sumsKnownPrices() {
        PricingSummary summary = optimizer(fastRepository()).calculateBatchValueAsync(List.of(1L, 2L)).join();
        assertEquals(2, summary.processedCount());
        assertEquals(0, new BigDecimal("30.75").compareTo(summary.totalCatalogValue()));
    }

    @Test
    void unknownProductFallsBackToGivenDefaultPrice() {
        PricingSummary summary = optimizer(fastRepository())
                .calculateBatchValueAsync(List.of(1L, 99L), new BigDecimal("5.00")).join();
        assertEquals(2, summary.processedCount());
        assertEquals(0, new BigDecimal("15.50").compareTo(summary.totalCatalogValue()));
    }

    @Test
    void javaOverloadWithoutDefaultPriceUsesTen() {
        // перегрузка calculateBatchValueAsync(List) згенерована завдяки @JvmOverloads
        PricingSummary summary = optimizer(fastRepository()).calculateBatchValueAsync(List.of(99L)).join();
        assertEquals(0, BigDecimal.TEN.compareTo(summary.totalCatalogValue()));
    }

    @Test
    void emptyListGivesEmptySummary() {
        PricingSummary summary = optimizer(fastRepository()).calculateBatchValueAsync(List.of()).join();
        assertEquals(0, summary.processedCount());
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.totalCatalogValue()));
    }

    @Test
    void summaryContainsDefaultCategory() {
        PricingSummary summary = optimizer(fastRepository()).calculateBatchValueAsync(List.of(1L)).join();
        assertEquals(List.of(ProductCatalogOptimizer.DEFAULT_CATEGORY), summary.categories());
        assertEquals("ALL", ProductCatalogOptimizer.DEFAULT_CATEGORY);
    }

    // валідація

    @Test
    void negativeDefaultPriceIsRejectedSynchronously() {
        ProductCatalogOptimizer optimizer = optimizer(fastRepository());
        assertThrows(IllegalArgumentException.class,
                () -> optimizer.calculateBatchValueAsync(List.of(1L), new BigDecimal("-0.01")));
    }

    @Test
    void zeroDefaultPriceIsAllowed() {
        PricingSummary summary = optimizer(fastRepository())
                .calculateBatchValueAsync(List.of(99L), BigDecimal.ZERO).join();
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.totalCatalogValue()));
    }

    // паралельність і віртуальні потоки

    @Test
    void readsPricesInParallel() {
        List<Long> ids = new ArrayList<>();
        for (long i = 1; i <= 20; i++) {
            ids.add(i);
        }
        ProductCatalogOptimizer optimizer = optimizer(new JavaProductRepository());

        long start = System.nanoTime();
        PricingSummary summary = optimizer.calculateBatchValueAsync(ids).join();
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertEquals(20, summary.processedCount());
        assertTrue(elapsedMs < 1500, "elapsed = " + elapsedMs);
    }

    @Test
    void repositoryIsCalledOnVirtualThreads() {
        ConcurrentLinkedQueue<Boolean> onVirtualThread = new ConcurrentLinkedQueue<>();
        JavaProductRepository recording = new JavaProductRepository(Map.of(), 0, 0) {
            @Override
            public BigDecimal findBasePrice(long productId) {
                onVirtualThread.add(Thread.currentThread().isVirtual());
                return super.findBasePrice(productId);
            }
        };

        optimizer(recording).calculateBatchValueAsync(List.of(1L, 2L, 3L, 4L, 5L)).join();

        assertEquals(5, onVirtualThread.size());
        assertTrue(onVirtualThread.stream().allMatch(Boolean::booleanValue));
    }

    @Test
    void thousandsOfBlockingReadsFinishQuicklyOnVirtualThreads() {
        List<Long> ids = new ArrayList<>();
        for (long i = 1000; i < 6000; i++) {
            ids.add(i);
        }
        ProductCatalogOptimizer optimizer = optimizer(new JavaProductRepository());

        PricingSummary summary = optimizer.calculateBatchValueAsync(ids, BigDecimal.ONE).join();

        assertEquals(5000, summary.processedCount());
        assertEquals(0, new BigDecimal("5000").compareTo(summary.totalCatalogValue()));
    }

    // помилки репозиторію

    @Test
    void repositoryFailureCompletesFutureExceptionally() {
        JavaProductRepository failing = new JavaProductRepository(Map.of(), 0, 0) {
            @Override
            public BigDecimal findBasePrice(long productId) {
                throw new IllegalStateException("db down");
            }
        };

        CompletableFuture<PricingSummary> future = optimizer(failing).calculateBatchValueAsync(List.of(1L, 2L));

        CompletionException e = assertThrows(CompletionException.class, future::join);
        assertTrue(e.getCause() instanceof IllegalStateException, String.valueOf(e.getCause()));
        assertTrue(e.getCause().getMessage().contains("db down"));
    }

    // Java-friendly ABI

    @Test
    void staticFactoryIsCallableWithoutCompanion() {
        // ProductCatalogOptimizer.create(...) - це @JvmStatic
        ProductCatalogOptimizer withRepository = ProductCatalogOptimizer.create(fastRepository());
        ProductCatalogOptimizer withDefaultRepository = ProductCatalogOptimizer.create();
        try {
            assertEquals(0, new BigDecimal("10.50").compareTo(
                    withRepository.calculateBatchValueAsync(List.of(1L)).join().totalCatalogValue()));
            assertEquals(0, new BigDecimal("19.99").compareTo(
                    withDefaultRepository.calculateBatchValueAsync(List.of(1L)).join().totalCatalogValue()));
        } finally {
            withRepository.close();
            withDefaultRepository.close();
        }
    }

    @Test
    void extensionFunctionIsStaticMethodOfGeneratedKtClass() {
        assertEquals("<< STORE: KPI-COMSYS-MAIN >>", ProductExtensionsKt.storeHeader(new JavaProductRepository()));
    }
}
