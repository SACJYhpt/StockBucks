package com.stockbucks.core.analysis;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerformanceTrackerTest {
    @Test
    void reportsReturnBenchmarkAndDrawdown() {
        PerformanceTracker tracker = new PerformanceTracker();
        tracker.record(LocalDate.of(2026, 1, 1), 100, 100);
        tracker.record(LocalDate.of(2026, 1, 2), 120, 105);
        tracker.record(LocalDate.of(2026, 1, 3), 90, 110);

        PerformanceTracker.PerformanceReport report = tracker.report();

        assertEquals(-0.10, report.totalReturn(), 0.0001);
        assertEquals(0.10, report.benchmarkReturn(), 0.0001);
        assertEquals(0.25, report.maxDrawdown(), 0.0001);
        assertTrue(report.annualizedVolatility() > 0);
    }

    @Test
    void reportsFlatAndSingleObservationWithoutInvalidNumbers() {
        PerformanceTracker tracker = new PerformanceTracker();
        tracker.record(LocalDate.of(2026, 1, 1), 100, 100);

        PerformanceTracker.PerformanceReport single = tracker.report();
        assertEquals(0, single.annualizedVolatility());
        assertEquals(0, single.sharpeRatio());
        assertEquals(0, single.positiveDayRate());

        tracker.record(LocalDate.of(2026, 1, 2), 100, 100);
        PerformanceTracker.PerformanceReport flat = tracker.report();
        assertEquals(0, flat.annualizedVolatility());
        assertEquals(0, flat.sharpeRatio());
        assertTrue(Double.isFinite(flat.sharpeRatio()));
    }
}
