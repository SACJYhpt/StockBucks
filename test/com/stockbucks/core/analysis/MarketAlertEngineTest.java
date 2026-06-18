package com.stockbucks.core.analysis;

import com.stockbucks.core.stockhistory.StockData;
import com.stockbucks.core.stocklive.StockQuote;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MarketAlertEngineTest {
    @Test
    void triggersMatchingPriceAlertOnly() {
        StockData previous = new StockData("2330", "2026-01-01", "99", "101", "98", "100");
        StockQuote quote = new StockQuote("2330", "台積電", 110, 100, 111, 99, 10_000, "test");
        List<AlertRule> rules = List.of(
                AlertRule.create("2330", AlertRule.Type.PRICE_ABOVE, 105),
                AlertRule.create("0050", AlertRule.Type.PRICE_ABOVE, 50)
        );

        List<AlertEvent> events = new MarketAlertEngine().evaluate(quote, List.of(previous), rules);

        assertEquals(1, events.size());
        assertEquals("2330", events.get(0).stockId());
    }
}
