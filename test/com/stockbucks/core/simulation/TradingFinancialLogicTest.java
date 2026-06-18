package com.stockbucks.core.simulation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradingFinancialLogicTest {
    @Test
    void pendingSettlementIsIncludedOnceInNetLiquidationValue() {
        User user = new User(100_000);
        user.stockBuying("GAME", 100, 10_000);
        user.getSettlementManager().addSettlement("2026-01-03", -10_014);

        assertEquals(89_986, user.getAvailableCash(), 0.001);
        assertEquals(99_986, user.getNetLiquidationValue("GAME", 100), 0.001);
    }

    @Test
    void pendingBuyOrdersReserveAvailableCash() {
        User user = new User(100_000);
        TradingEngine engine = new TradingEngine(List.of("2026-01-02", "2026-01-05"));

        engine.trading(user, "GAME", "2026-01-02", 0, 600, 100, true);
        engine.trading(user, "GAME", "2026-01-02", 1, 600, 100, true);

        assertEquals(Order.OrderStatus.PENDING, engine.getAllOrders().get(0).getStatus());
        assertEquals(Order.OrderStatus.FAILED, engine.getAllOrders().get(1).getStatus());
    }

    @Test
    void pendingSellOrdersReserveHeldShares() {
        User user = new User(100_000);
        user.stockBuying("GAME", 1_000, 100_000);
        TradingEngine engine = new TradingEngine(List.of("2026-01-02", "2026-01-05"));

        engine.trading(user, "GAME", "2026-01-02", 0, 800, 100, false);
        engine.trading(user, "GAME", "2026-01-02", 1, 300, 100, false);

        assertEquals(Order.OrderStatus.PENDING, engine.getAllOrders().get(0).getStatus());
        assertEquals(Order.OrderStatus.FAILED, engine.getAllOrders().get(1).getStatus());
    }
}
