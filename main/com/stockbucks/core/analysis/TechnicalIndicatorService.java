package com.stockbucks.core.analysis;

import com.stockbucks.core.stockhistory.StockData;

import java.util.List;

public final class TechnicalIndicatorService {
    private TechnicalIndicatorService() {
    }

    public static IndicatorSnapshot analyze(List<StockData> rows) {
        List<Double> closes = closes(rows);
        if (closes.isEmpty()) {
            return IndicatorSnapshot.empty();
        }
        MacdSnapshot macdSnapshot = macd(closes);
        double macd = macdSnapshot.line();
        double signal = macdSnapshot.signal();
        return new IndicatorSnapshot(
                last(closes),
                sma(closes, 5),
                sma(closes, 20),
                sma(closes, 60),
                rsi(closes, 14),
                macd,
                signal,
                macd - signal,
                volumeRatio(rows, 5)
        );
    }

    public static double sma(List<Double> values, int period) {
        if (values == null || values.isEmpty() || period <= 0) {
            return 0;
        }
        int start = Math.max(0, values.size() - period);
        double sum = 0;
        int count = 0;
        for (int i = start; i < values.size(); i++) {
            Double value = values.get(i);
            if (value != null) {
                sum += value;
                count++;
            }
        }
        return count == 0 ? 0 : sum / count;
    }

    private static List<Double> closes(List<StockData> rows) {
        if (rows == null) {
            return List.of();
        }
        return rows.stream()
                .filter(row -> row != null && row.getClose() > 0)
                .map(StockData::getClose)
                .toList();
    }

    private static double rsi(List<Double> closes, int period) {
        if (closes.size() < 2) {
            return 50;
        }
        int start = Math.max(1, closes.size() - period);
        double gains = 0;
        double losses = 0;
        for (int i = start; i < closes.size(); i++) {
            double change = closes.get(i) - closes.get(i - 1);
            if (change >= 0) {
                gains += change;
            } else {
                losses -= change;
            }
        }
        if (losses == 0) {
            return gains == 0 ? 50 : 100;
        }
        return 100 - 100 / (1 + gains / losses);
    }

    private static MacdSnapshot macd(List<Double> closes) {
        if (closes.isEmpty()) {
            return new MacdSnapshot(0, 0);
        }
        double ema12 = closes.get(0);
        double ema26 = ema12;
        double line = 0;
        double signal = 0;
        double multiplier12 = 2.0 / 13;
        double multiplier26 = 2.0 / 27;
        double signalMultiplier = 2.0 / 10;
        for (int i = 1; i < closes.size(); i++) {
            double close = closes.get(i);
            ema12 += (close - ema12) * multiplier12;
            ema26 += (close - ema26) * multiplier26;
            line = ema12 - ema26;
            signal += (line - signal) * signalMultiplier;
        }
        return new MacdSnapshot(line, signal);
    }

    private static double volumeRatio(List<StockData> rows, int period) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        StockData latest = rows.get(rows.size() - 1);
        if (latest == null || latest.getVolume() <= 0) {
            return 0;
        }
        int start = Math.max(0, rows.size() - period - 1);
        int end = Math.max(start, rows.size() - 1);
        double average = rows.subList(start, end).stream()
                .filter(row -> row != null && row.getVolume() > 0)
                .mapToLong(StockData::getVolume)
                .average()
                .orElse(latest.getVolume());
        return average <= 0 ? 0 : latest.getVolume() / average;
    }

    private static double last(List<Double> values) {
        return values == null || values.isEmpty() ? 0 : values.get(values.size() - 1);
    }

    private record MacdSnapshot(double line, double signal) {
    }

    public record IndicatorSnapshot(
            double price,
            double sma5,
            double sma20,
            double sma60,
            double rsi14,
            double macd,
            double macdSignal,
            double macdHistogram,
            double volumeRatio
    ) {
        public static IndicatorSnapshot empty() {
            return new IndicatorSnapshot(0, 0, 0, 0, 50, 0, 0, 0, 0);
        }
    }
}
