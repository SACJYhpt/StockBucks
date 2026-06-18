package com.stockbucks.core.stockaiengineer;

import com.stockbucks.core.stockhistory.StockData;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiGameSessionTest {
    @Test
    void chargesCostsAndLocksFinishedSession() {
        AiGameSession session = session();

        AiGameState afterBuy = session.nextDay(AiPlayerDecision.buy(100));
        assertTrue(afterBuy.getCash() < 1_000_000 - 100 * 100);
        assertTrue(session.getTransactionCosts() > 0);

        while (!session.currentState().isFinished()) {
            session.nextDay(AiPlayerDecision.hold());
        }
        AiGameState finished = session.currentState();
        AiGameState attemptedExtraTurn = session.nextDay(AiPlayerDecision.buy(100));

        assertEquals(finished.getCash(), attemptedExtraTurn.getCash(), 0.001);
        assertEquals(finished.getShares(), attemptedExtraTurn.getShares());
    }

    @Test
    void sessionCanBeSerializedForSaveGames() throws Exception {
        AiGameSession original = session();
        original.nextDay(AiPlayerDecision.trainTrend());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(original);
        }

        AiGameSession restored;
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            restored = (AiGameSession) input.readObject();
        }

        assertNotNull(restored);
        assertEquals(original.currentState().getDayIndex(), restored.currentState().getDayIndex());
        assertEquals(original.getScenario().getObjective(), restored.getScenario().getObjective());
    }

    private AiGameSession session() {
        List<StockData> history = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            double close = 100 + i;
            history.add(new StockData(
                    "2330", "台積電", "2026-01-%02d".formatted(i + 1),
                    String.valueOf(close), String.valueOf(close + 1),
                    String.valueOf(close - 1), String.valueOf(close),
                    "10000", "0", "0", "1"));
        }
        AiGameScenario scenario = AiGameScenario.custom(
                "2330", AiGameDifficulty.NORMAL, 5,
                AiGameOpponent.INTERMEDIATE, AiGameObjective.BALANCED);
        return new AiGameSession(scenario, history, 90, "高精度");
    }
}
