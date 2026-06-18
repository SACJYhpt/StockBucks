package com.stockbucks.core.analysis;

import com.stockbucks.core.stockhistory.StockData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TechnicalIndicatorServiceTest {
    @Test
    void calculatesMovingAveragesAndMomentum() {
        List<StockData> rows = new ArrayList<>();
        for (int i = 1; i <= 30; i++) {
            rows.add(row(i, 100 + i, 1_000 + i * 100));
        }

        TechnicalIndicatorService.IndicatorSnapshot result =
                TechnicalIndicatorService.analyze(rows);

        assertEquals(128, result.sma5(), 0.001);
        assertEquals(120.5, result.sma20(), 0.001);
        assertEquals(115.5, result.sma60(), 0.001);
        assertEquals(100, result.rsi14(), 0.001);
        assertTrue(result.macd() > 0);
        assertTrue(result.volumeRatio() > 1);
    }

    @Test
    void ignoresMissingAndInvalidCloseRows() {
        List<StockData> rows = new ArrayList<>();
        rows.add(null);
        rows.add(row(1, 0, 1_000));
        rows.add(row(2, 100, 1_100));
        rows.add(row(3, 110, 1_200));

        TechnicalIndicatorService.IndicatorSnapshot result =
                TechnicalIndicatorService.analyze(rows);

        assertEquals(105, result.sma5(), 0.001);
        assertEquals(100, result.rsi14(), 0.001);
        assertTrue(result.macd() > 0);
        assertTrue(result.macdSignal() > 0);
    }

    private StockData row(int day, double close, long volume) {
        return new StockData(
                "2330", "台積電", "2026-01-%02d".formatted(day),
                String.valueOf(close - 1), String.valueOf(close + 1),
                String.valueOf(close - 2), String.valueOf(close),
                String.valueOf(volume), "0", "0", "1");
    }
}
