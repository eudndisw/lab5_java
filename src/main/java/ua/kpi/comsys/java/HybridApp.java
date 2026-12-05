package ua.kpi.comsys.java;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import ua.kpi.comsys.polyglot.java.JavaProductRepository;
import ua.kpi.comsys.polyglot.java.PricingSummary;
import ua.kpi.comsys.polyglot.kotlin.ProductCatalogOptimizer;
import ua.kpi.comsys.polyglot.kotlin.ProductExtensionsKt;

public class HybridApp {
    public static void main(String[] args) {
        System.out.println("=== Java 25 - Kotlin Polyglot Interop Application ===");

        // 1. Створення Java-репозиторію
        var repo = new JavaProductRepository();

        // 2. Виклик Kotlin extension-функції як статичного методу класу ProductExtensionsKt
        String badge = ProductExtensionsKt.storeHeader(repo);
        System.out.println("Extension Result: " + badge);

        // 3. Ініціалізація Kotlin-сервісу з репозиторієм
        try (var service = new ProductCatalogOptimizer(repo)) {
            // Товар 999 невідомий репозиторію, тому для нього буде використано ціну за замовчуванням
            List<Long> ids = List.of(1L, 2L, 3L, 4L, 5L, 999L);

            // 4. Виклик асинхронного Kotlin-фасаду з аргументами за замовчуванням (defaultPrice = 10)
            CompletableFuture<PricingSummary> future = service.calculateBatchValueAsync(ids);

            var result = future.join();
            System.out.println("Processed result; " + result);

            // Те саме з явною ціною за замовчуванням
            var custom = service.calculateBatchValueAsync(ids, new BigDecimal("1.00")).join();
            System.out.println("With defaultPrice=1.00; " + custom);
        }

        // Java-friendly ABI без .Companion: статичний метод і константа
        System.out.println("Default category: " + ProductCatalogOptimizer.DEFAULT_CATEGORY);
    }
}
