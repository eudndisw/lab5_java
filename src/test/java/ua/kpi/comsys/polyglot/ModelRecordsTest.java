package ua.kpi.comsys.polyglot;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import ua.kpi.comsys.polyglot.java.PricingSummary;
import ua.kpi.comsys.polyglot.java.ProductBatchQuery;

class ModelRecordsTest {

    @Test
    void productBatchQueryRejectsNulls() {
        assertThrows(NullPointerException.class, () -> new ProductBatchQuery(null, "ALL"));
        assertThrows(NullPointerException.class, () -> new ProductBatchQuery(List.of(1L), null));
    }

    @Test
    void productBatchQueryRejectsNullElements() {
        assertThrows(NullPointerException.class, () -> new ProductBatchQuery(Arrays.asList(1L, null), "ALL"));
    }

    @Test
    void productBatchQueryIsImmutable() {
        List<Long> source = new ArrayList<>(List.of(1L, 2L));
        ProductBatchQuery query = new ProductBatchQuery(source, "ALL");

        source.add(3L);

        assertEquals(List.of(1L, 2L), query.productIds());
        assertThrows(UnsupportedOperationException.class, () -> query.productIds().add(4L));
    }

    @Test
    void productBatchQueryAcceptsEmptyList() {
        assertTrue(new ProductBatchQuery(List.of(), "ALL").productIds().isEmpty());
    }

    @Test
    void pricingSummaryRejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> new PricingSummary(-1, BigDecimal.ZERO, List.of()));
        assertThrows(NullPointerException.class, () -> new PricingSummary(0, null, List.of()));
        assertThrows(NullPointerException.class, () -> new PricingSummary(0, BigDecimal.ZERO, null));
    }

    @Test
    void pricingSummaryIsImmutableAndComparableByValue() {
        List<String> categories = new ArrayList<>(List.of("ALL"));
        PricingSummary summary = new PricingSummary(2, new BigDecimal("30.75"), categories);

        categories.add("EXTRA");

        assertEquals(List.of("ALL"), summary.categories());
        assertThrows(UnsupportedOperationException.class, () -> summary.categories().add("X"));
        assertEquals(summary, new PricingSummary(2, new BigDecimal("30.75"), List.of("ALL")));
        assertEquals(2, summary.processedCount());
    }
}
