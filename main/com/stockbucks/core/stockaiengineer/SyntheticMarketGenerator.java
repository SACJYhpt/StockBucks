package com.stockbucks.core.stockaiengineer;

import com.stockbucks.core.stockhistory.StockData;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public final class SyntheticMarketGenerator {
    private SyntheticMarketGenerator() {}

    public static List<StockData> generate(String stockId, int days, AiGameDifficulty difficulty) {
        int safeDays = Math.max(5, days);
        AiGameDifficulty safeDifficulty = difficulty == null ? AiGameDifficulty.NORMAL : difficulty;
        Random random = new Random(System.nanoTime());
        List<StockData> rows = new ArrayList<>(safeDays);
        List<LocalDate> tradingDates = tradingDatesEndingToday(safeDays);
        double previousClose = 100.0;
        double volatility = switch (safeDifficulty) {
            case EASY -> 0.012;
            case NORMAL -> 0.020;
            case HARD -> 0.030;
            case EXPERT -> 0.042;
        };

        for (int i = 0; i < safeDays; i++) {
            LocalDate date = tradingDates.get(i);
            double regime = Math.sin(i / 5.0) * volatility * 0.35;
            double shock = random.nextGaussian() * volatility;
            if (safeDifficulty.ordinal() >= AiGameDifficulty.HARD.ordinal()
                    && random.nextDouble() < 0.10) {
                shock -= volatility * (1.2 + random.nextDouble());
            }
            double limitDown = previousClose * 0.90;
            double limitUp = previousClose * 1.10;
            double open = clamp(previousClose * (1 + random.nextGaussian() * volatility * 0.25),
                    limitDown, limitUp);
            double close = clamp(previousClose * (1 + regime + shock), limitDown, limitUp);
            double range = Math.max(0.01,
                    Math.abs(random.nextGaussian()) * volatility + volatility * 0.35);
            double high = clamp(Math.max(open, close) * (1 + range),
                    Math.max(open, close), limitUp);
            double low = clamp(Math.min(open, close) * (1 - range),
                    limitDown, Math.min(open, close));
            long volume = 8_000_000L + Math.round(random.nextDouble() * 22_000_000L);
            rows.add(new StockData(stockId, "遊戲市場", date.toString(),
                    price(open), price(high), price(low), price(close),
                    String.valueOf(volume), "0", "0", price(close - previousClose)));
            previousClose = close;
        }
        return List.copyOf(rows);
    }

    private static String price(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static List<LocalDate> tradingDatesEndingToday(int days) {
        List<LocalDate> dates = new ArrayList<>(days);
        LocalDate date = LocalDate.now();
        while (dates.size() < days) {
            if (date.getDayOfWeek().getValue() <= 5) dates.add(date);
            date = date.minusDays(1);
        }
        Collections.reverse(dates);
        return dates;
    }
}
