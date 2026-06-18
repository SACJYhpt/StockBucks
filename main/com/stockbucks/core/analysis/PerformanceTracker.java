package com.stockbucks.core.analysis;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class PerformanceTracker implements Serializable {
    private static final long serialVersionUID = 1L;
    private final List<EquityPoint> points = new ArrayList<>();

    public void record(LocalDate date, double equity, double benchmarkPrice) {
        if (date == null || equity <= 0 || benchmarkPrice <= 0) {
            return;
        }
        EquityPoint point = new EquityPoint(date, equity, benchmarkPrice);
        if (!points.isEmpty() && points.get(points.size() - 1).date().equals(date)) {
            points.set(points.size() - 1, point);
        } else {
            points.add(point);
        }
    }

    public PerformanceReport report() {
        if (points.isEmpty()) {
            return PerformanceReport.empty();
        }
        double firstEquity = points.get(0).equity();
        double lastEquity = points.get(points.size() - 1).equity();
        double firstBenchmark = points.get(0).benchmarkPrice();
        double lastBenchmark = points.get(points.size() - 1).benchmarkPrice();
        double peak = firstEquity;
        double maxDrawdown = 0;
        int positiveDays = 0;
        int returnCount = 0;
        double returnMean = 0;
        double returnSquaredDeviations = 0;
        for (int i = 0; i < points.size(); i++) {
            EquityPoint point = points.get(i);
            peak = Math.max(peak, point.equity());
            maxDrawdown = Math.max(maxDrawdown, (peak - point.equity()) / peak);
            if (i > 0) {
                double previous = points.get(i - 1).equity();
                double dailyReturn = previous <= 0 ? 0 : point.equity() / previous - 1;
                returnCount++;
                double delta = dailyReturn - returnMean;
                returnMean += delta / returnCount;
                returnSquaredDeviations += delta * (dailyReturn - returnMean);
                if (dailyReturn > 0) {
                    positiveDays++;
                }
            }
        }
        double variance = returnCount == 0 ? 0 : returnSquaredDeviations / returnCount;
        double volatility = Math.sqrt(variance) * Math.sqrt(252);
        double sharpe = volatility <= 0 ? 0 : returnMean * 252 / volatility;
        return new PerformanceReport(
                points.size(),
                firstEquity <= 0 ? 0 : lastEquity / firstEquity - 1,
                firstBenchmark <= 0 ? 0 : lastBenchmark / firstBenchmark - 1,
                maxDrawdown,
                volatility,
                sharpe,
                returnCount == 0 ? 0 : positiveDays / (double) returnCount
        );
    }

    public List<EquityPoint> getPoints() {
        return List.copyOf(points);
    }

    public void clear() {
        points.clear();
    }

    public record EquityPoint(LocalDate date, double equity, double benchmarkPrice) implements Serializable {
        private static final long serialVersionUID = 1L;
    }

    public record PerformanceReport(
            int observations,
            double totalReturn,
            double benchmarkReturn,
            double maxDrawdown,
            double annualizedVolatility,
            double sharpeRatio,
            double positiveDayRate
    ) {
        public static PerformanceReport empty() {
            return new PerformanceReport(0, 0, 0, 0, 0, 0, 0);
        }
    }
}
