package com.stockbucks.core.stockaiengineer;

import com.stockbucks.core.stockhistory.StockData;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AiGameMultiStockTest {
    @Test
    void generatedStockKeepsTimelineAndSurvivesSaveRestore() throws Exception {
        AiGameScenario scenario = AiGameScenario.custom(
                "2330", AiGameDifficulty.NORMAL, 10,
                AiGameOpponent.INTERMEDIATE, AiGameObjective.BALANCED);
        List<StockData> base = SyntheticMarketGenerator.generate(
                "2330", 10, AiGameDifficulty.NORMAL);
        AiGameSession session = new AiGameSession(scenario, base, 100, "game");

        List<StockData> firstLoad = session.getOrCreateMarketHistory("0050");
        List<StockData> secondLoad = session.getOrCreateMarketHistory("0050");
        assertEquals(firstLoad.stream().map(StockData::getDate).toList(),
                base.stream().map(StockData::getDate).toList());
        assertEquals(firstLoad.stream().map(StockData::getClose).toList(),
                secondLoad.stream().map(StockData::getClose).toList());

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(session);
        }
        AiGameSession restored;
        try (ObjectInputStream input = new ObjectInputStream(
                new ByteArrayInputStream(bytes.toByteArray()))) {
            restored = (AiGameSession) input.readObject();
        }
        assertEquals(firstLoad.stream().map(StockData::getClose).toList(),
                restored.getExistingMarketHistory("0050").stream()
                        .map(StockData::getClose).toList());
    }
}
