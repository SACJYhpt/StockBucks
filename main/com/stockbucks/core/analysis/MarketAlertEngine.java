package com.stockbucks.core.analysis;

import com.stockbucks.core.stockhistory.StockData;
import com.stockbucks.core.stocklive.StockQuote;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class MarketAlertEngine {
    public List<AlertEvent> evaluate(StockQuote quote,
                                     List<StockData> history,
                                     List<AlertRule> rules) {
        if (quote == null || rules == null || rules.isEmpty()) {
            return List.of();
        }
        TechnicalIndicatorService.IndicatorSnapshot indicators =
                TechnicalIndicatorService.analyze(history);
        double previousClose = previousClose(history, quote.getLastPrice());
        double changeRate = previousClose <= 0
                ? 0
                : (quote.getLastPrice() - previousClose) / previousClose * 100;
        List<AlertEvent> events = new ArrayList<>();
        for (AlertRule rule : rules) {
            if (rule == null || !rule.enabled() || !matchesStock(rule, quote)) {
                continue;
            }
            AlertEvent event = evaluateRule(rule, quote, indicators, changeRate);
            if (event != null) {
                events.add(event);
            }
        }
        return events;
    }

    private AlertEvent evaluateRule(AlertRule rule,
                                    StockQuote quote,
                                    TechnicalIndicatorService.IndicatorSnapshot indicators,
                                    double changeRate) {
        double observed;
        boolean triggered;
        switch (rule.type()) {
            case PRICE_ABOVE -> {
                observed = quote.getLastPrice();
                triggered = observed >= rule.threshold();
            }
            case PRICE_BELOW -> {
                observed = quote.getLastPrice();
                triggered = observed <= rule.threshold();
            }
            case CHANGE_ABOVE -> {
                observed = changeRate;
                triggered = observed >= rule.threshold();
            }
            case CHANGE_BELOW -> {
                observed = changeRate;
                triggered = observed <= -Math.abs(rule.threshold());
            }
            case VOLUME_RATIO_ABOVE -> {
                observed = indicators.volumeRatio();
                triggered = observed >= rule.threshold();
            }
            case SMA5_CROSS_ABOVE_SMA20 -> {
                observed = indicators.sma5() - indicators.sma20();
                triggered = indicators.sma20() > 0 && observed >= 0;
            }
            case SMA5_CROSS_BELOW_SMA20 -> {
                observed = indicators.sma5() - indicators.sma20();
                triggered = indicators.sma20() > 0 && observed <= 0;
            }
            default -> {
                return null;
            }
        }
        if (!triggered) {
            return null;
        }
        return new AlertEvent(
                rule.id(),
                quote.getStockId(),
                rule.type(),
                quote.getStockId() + " 觸發「" + rule.type() + "」，觀察值 "
                        + String.format("%.2f", observed),
                observed,
                LocalDateTime.now()
        );
    }

    private boolean matchesStock(AlertRule rule, StockQuote quote) {
        return rule.stockId().isBlank() || rule.stockId().equalsIgnoreCase(quote.getStockId());
    }

    private double previousClose(List<StockData> history, double fallback) {
        if (history == null || history.isEmpty()) {
            return fallback;
        }
        StockData latest = history.get(history.size() - 1);
        return latest == null || latest.getClose() <= 0 ? fallback : latest.getClose();
    }
}
