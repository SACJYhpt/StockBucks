package com.stockbucks.gui;

import com.stockbucks.core.stocklive.StockQuote;
import com.stockbucks.data.DataHub;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.util.Duration;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.function.Consumer;

public final class RealtimeMarketController {
    private static final int REFRESH_SECONDS = 15;
    private static final LocalTime MARKET_OPEN = LocalTime.of(9, 0);
    private static final LocalTime MARKET_CLOSE = LocalTime.of(13, 30);

    private final DataHub dataHub;
    private final Consumer<StockQuote> quoteConsumer;
    private final Consumer<RuntimeException> errorConsumer;
    private Timeline timeline;
    private boolean requestInFlight;
    private String stockId;

    public RealtimeMarketController(DataHub dataHub,
                                    Consumer<StockQuote> quoteConsumer,
                                    Consumer<RuntimeException> errorConsumer) {
        this.dataHub = dataHub;
        this.quoteConsumer = quoteConsumer;
        this.errorConsumer = errorConsumer;
    }

    public void start(String stockId) {
        stop();
        this.stockId = stockId == null ? "" : stockId.trim();
        requestQuote();
        if (!isMarketOpenNow()) {
            return;
        }
        timeline = new Timeline(new KeyFrame(Duration.seconds(REFRESH_SECONDS), event -> requestQuote()));
        timeline.setCycleCount(Timeline.INDEFINITE);
        timeline.play();
    }

    public void stop() {
        if (timeline != null) {
            timeline.stop();
            timeline = null;
        }
        requestInFlight = false;
        stockId = null;
    }

    public boolean isMarketOpenNow() {
        LocalDateTime now = LocalDateTime.now();
        DayOfWeek day = now.getDayOfWeek();
        return day != DayOfWeek.SATURDAY
                && day != DayOfWeek.SUNDAY
                && !now.toLocalTime().isBefore(MARKET_OPEN)
                && !now.toLocalTime().isAfter(MARKET_CLOSE);
    }

    public String marketStatusText() {
        LocalDateTime now = LocalDateTime.now();
        DayOfWeek day = now.getDayOfWeek();
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            return "非交易日";
        }
        if (now.toLocalTime().isBefore(MARKET_OPEN)) {
            return "尚未開盤";
        }
        if (now.toLocalTime().isAfter(MARKET_CLOSE)) {
            return "已收盤";
        }
        return "盤中更新";
    }

    private void requestQuote() {
        if (requestInFlight || stockId == null || stockId.isBlank()) {
            return;
        }
        requestInFlight = true;
        String requestedStockId = stockId;
        Thread worker = new Thread(() -> {
            try {
                StockQuote quote = dataHub.fetchStockQuote(requestedStockId);
                Platform.runLater(() -> {
                    requestInFlight = false;
                    if (requestedStockId.equals(stockId) && quote != null && quote.getLastPrice() > 0) {
                        quoteConsumer.accept(quote);
                    }
                });
            } catch (RuntimeException exception) {
                Platform.runLater(() -> {
                    requestInFlight = false;
                    errorConsumer.accept(exception);
                });
            }
        }, "stockbucks-realtime-quote");
        worker.setDaemon(true);
        worker.start();
    }
}
