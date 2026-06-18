package com.stockbucks.core.analysis;

import com.stockbucks.core.stockhistory.StockData;

import java.util.Comparator;
import java.util.List;

public final class MarketScreener {
    public List<ScreenResult> screen(List<StockData> marketRows, Metric metric, int limit) {
        if (marketRows == null || marketRows.isEmpty()) {
            return List.of();
        }
        Metric safeMetric = metric == null ? Metric.GAINERS : metric;
        Comparator<ScreenResult> comparator = comparator(safeMetric);
        return marketRows.stream()
                .filter(row -> row != null && row.getClose() > 0)
                .map(this::toResult)
                .sorted(comparator)
                .limit(Math.max(1, limit))
                .toList();
    }

    private ScreenResult toResult(StockData row) {
        double previousClose = row.getClose() - row.getPriceChange();
        double changeRate = previousClose <= 0 ? 0 : row.getPriceChange() / previousClose * 100;
        double volatility = row.getOpen() <= 0 ? 0 : (row.getHigh() - row.getLow()) / row.getOpen() * 100;
        return new ScreenResult(
                row.getStockID(),
                row.getStockName(),
                row.getClose(),
                changeRate,
                row.getVolume(),
                row.getTurnover(),
                volatility
        );
    }

    private Comparator<ScreenResult> comparator(Metric metric) {
        return switch (metric) {
            case GAINERS -> Comparator.comparingDouble(ScreenResult::changeRate).reversed();
            case LOSERS -> Comparator.comparingDouble(ScreenResult::changeRate);
            case VOLUME -> Comparator.comparingLong(ScreenResult::volume).reversed();
            case TURNOVER -> Comparator.comparingLong(ScreenResult::turnover).reversed();
            case VOLATILITY -> Comparator.comparingDouble(ScreenResult::volatility).reversed();
        };
    }

    public enum Metric {
        GAINERS("漲幅"),
        LOSERS("跌幅"),
        VOLUME("成交量"),
        TURNOVER("成交金額"),
        VOLATILITY("波動率");

        private final String displayName;

        Metric(String displayName) {
            this.displayName = displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    public record ScreenResult(
            String stockId,
            String stockName,
            double close,
            double changeRate,
            long volume,
            long turnover,
            double volatility
    ) {
    }
}
