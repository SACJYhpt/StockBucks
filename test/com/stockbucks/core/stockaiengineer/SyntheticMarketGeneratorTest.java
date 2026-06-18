package com.stockbucks.core.stockaiengineer;

import com.stockbucks.core.stockhistory.StockData;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyntheticMarketGeneratorTest {
    @Test
    void generatesRequestedNumberOfValidTradingDays() {
        List<StockData> rows = SyntheticMarketGenerator.generate("GAME", 30, AiGameDifficulty.HARD);

        assertEquals(30, rows.size());
        assertTrue(rows.stream().allMatch(row -> row.getOpen() > 0 && row.getClose() > 0));
        assertTrue(rows.stream().allMatch(row -> row.getHigh() >= Math.max(row.getOpen(), row.getClose())));
        assertTrue(rows.stream().allMatch(row -> row.getLow() <= Math.min(row.getOpen(), row.getClose())));
        assertTrue(rows.stream().allMatch(row -> row.getVolume() > 0));
        assertTrue(rows.stream().map(row -> LocalDate.parse(row.getDate()))
                .allMatch(date -> !date.isAfter(LocalDate.now()) && date.getDayOfWeek().getValue() <= 5));
        assertTrue(!LocalDate.parse(rows.get(rows.size() - 1).getDate()).isAfter(LocalDate.now()));
        for (int i = 1; i < rows.size(); i++) {
            double previousClose = rows.get(i - 1).getClose();
            assertTrue(rows.get(i).getHigh() <= previousClose * 1.10 + 0.01);
            assertTrue(rows.get(i).getLow() >= previousClose * 0.90 - 0.01);
        }
    }

    @Test
    void exposesClearOpponentLevelsAndIncreasingDifficultyTargets() {
        assertEquals("新手", AiGameOpponent.ROOKIE.getDisplayName());
        assertEquals("中等", AiGameOpponent.INTERMEDIATE.getDisplayName());
        assertEquals("強勁", AiGameOpponent.STRONG.getDisplayName());
        assertEquals("股市巴菲特", AiGameOpponent.BUFFETT.getDisplayName());
        assertTrue(AiGameDifficulty.EASY.getRequiredReturnRate()
                < AiGameDifficulty.NORMAL.getRequiredReturnRate());
        assertTrue(AiGameDifficulty.NORMAL.getRequiredReturnRate()
                < AiGameDifficulty.HARD.getRequiredReturnRate());
        assertTrue(AiGameDifficulty.HARD.getRequiredReturnRate()
                < AiGameDifficulty.EXPERT.getRequiredReturnRate());
    }
}
