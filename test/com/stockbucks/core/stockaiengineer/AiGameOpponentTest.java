package com.stockbucks.core.stockaiengineer;

import com.stockbucks.core.stockhistory.StockData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiGameOpponentTest {
    @Test
    void snapshotExposesDailyActionAndPortfolio() {
        List<StockData> history = decisionHistory(115);

        AiGameOpponent.OpponentSnapshot firstDay =
                AiGameOpponent.INTERMEDIATE.snapshot(history, 0);
        AiGameOpponent.OpponentSnapshot secondDay =
                AiGameOpponent.INTERMEDIATE.snapshot(history, 1);

        assertTrue(firstDay.action().startsWith("買入"));
        assertTrue(firstDay.shares() > 0);
        assertEquals("續抱", secondDay.action());
        assertTrue(secondDay.equity() > 0);
    }

    @Test
    void openingDecisionDoesNotLookAtCurrentDayClose() {
        AiGameOpponent.OpponentSnapshot rising =
                AiGameOpponent.STRONG.snapshot(decisionHistory(160), 3);
        AiGameOpponent.OpponentSnapshot falling =
                AiGameOpponent.STRONG.snapshot(decisionHistory(40), 3);

        assertEquals(rising.action(), falling.action());
        assertEquals(rising.shares(), falling.shares());
        assertEquals(rising.cash(), falling.cash(), 0.001);
    }

    private List<StockData> decisionHistory(double currentClose) {
        List<StockData> rows = new ArrayList<>();
        double[] closes = {100, 105, 110, currentClose};
        for (int i = 0; i < closes.length; i++) {
            String open = i == 3 ? "112" : String.valueOf(closes[i]);
            rows.add(new StockData(
                    "GAME", "遊戲市場", "2026-01-%02d".formatted(i + 1),
                    open, "170", "30", String.valueOf(closes[i]),
                    "10000", "0", "0", "1"));
        }
        return rows;
    }
}
