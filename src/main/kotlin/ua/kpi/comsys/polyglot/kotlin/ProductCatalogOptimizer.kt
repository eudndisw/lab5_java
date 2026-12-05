package ua.kpi.comsys.polyglot.kotlin

import java.math.BigDecimal
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.future.future
import ua.kpi.comsys.polyglot.java.JavaProductRepository
import ua.kpi.comsys.polyglot.java.PricingSummary
import ua.kpi.comsys.polyglot.java.ProductBatchQuery

/**
 * Оптимізатор каталогу: паралельно читає ціни товарів із Java-репозиторію.
 *
 * Усі корутини виконуються на [LoomDispatcher] — диспатчері поверх віртуальних потоків Java,
 * тому блокуючі виклики репозиторію не вичерпують потоки операційної системи.
 */
class ProductCatalogOptimizer(
    private val repository: JavaProductRepository
) : AutoCloseable {

    // Диспатчер корутин поверх віртуальних потоків (по одному віртуальному потоку на завдання)
    private val LoomDispatcher: ExecutorCoroutineDispatcher =
        Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()

    suspend fun calculateBatchValue(
        query: ProductBatchQuery,
        defaultPrice: BigDecimal
    ): PricingSummary = coroutineScope {

        // Паралельне читання цін: по одній корутині (async) на кожен товар
        val prices: List<BigDecimal> = query.productIds()
            .map { id ->
                async(LoomDispatcher) {
                    // findBasePrice повертає null для невідомого товару (@Nullable в Java):
                    // у такому разі використовується ціна за замовчуванням (оператор Елвіса)
                    repository.findBasePrice(id) ?: defaultPrice
                }
            }
            .awaitAll()

        val sum = prices.fold(BigDecimal.ZERO) { total, price -> total.add(price) }
        PricingSummary(prices.size, sum, listOf(query.categoryFilter()))
    }

    /**
     * Java-friendly фасад: повертає [CompletableFuture] і не потребує знання про корутини.
     *
     * Завдяки [JvmOverloads] з Java доступні обидві перегрузки:
     * `calculateBatchValueAsync(ids)` та `calculateBatchValueAsync(ids, defaultPrice)`.
     *
     * @throws IllegalArgumentException якщо [defaultPrice] від'ємна
     */
    @JvmOverloads
    @Throws(IllegalArgumentException::class)
    fun calculateBatchValueAsync(
        productIds: List<Long>,
        defaultPrice: BigDecimal = BigDecimal.TEN
    ): CompletableFuture<PricingSummary> {
        require(defaultPrice.signum() >= 0) { "defaultPrice must not be negative" }
        val query = ProductBatchQuery(productIds, DEFAULT_CATEGORY)
        return CoroutineScope(LoomDispatcher).future {
            calculateBatchValue(query, defaultPrice)
        }
    }

    /** Зупиняє виконавця віртуальних потоків. */
    override fun close() {
        LoomDispatcher.close()
    }

    companion object {
        /** З Java: `ProductCatalogOptimizer.DEFAULT_CATEGORY` (статичне поле). */
        const val DEFAULT_CATEGORY: String = "ALL"

        /**
         * Фабрика. Завдяки [JvmStatic] викликається з Java без `.Companion`:
         * `ProductCatalogOptimizer.create(repo)` або `ProductCatalogOptimizer.create()`.
         */
        @JvmStatic
        @JvmOverloads
        fun create(repository: JavaProductRepository = JavaProductRepository()): ProductCatalogOptimizer =
            ProductCatalogOptimizer(repository)
    }
}
