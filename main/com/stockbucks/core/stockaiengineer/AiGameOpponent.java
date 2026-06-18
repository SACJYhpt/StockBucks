package com.stockbucks.core.stockaiengineer;

import com.stockbucks.core.stockhistory.StockData;

import java.util.List;

public enum AiGameOpponent {
    ROOKIE("新手", "只投入 35% 資金並長期持有"),
    INTERMEDIATE("中等", "投入 65% 資金並長期持有"),
    STRONG("強勁", "依短期趨勢調整部位"),
    BUFFETT("股市巴菲特", "以較長均線尋找價值區並耐心持有");

    private final String displayName;
    private final String description;

    AiGameOpponent(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() { return displayName; }
    public String getDescription() { return description; }

    public double returnRate(List<StockData> history, int dayIndex) {
        return snapshot(history, dayIndex).returnRate();
    }

    public OpponentSnapshot snapshot(List<StockData> history, int dayIndex) {
        if (history == null || history.isEmpty()) return OpponentSnapshot.empty();
        int end = Math.max(0, Math.min(dayIndex, history.size() - 1));
        double startingCash = 1_000_000;
        double cash = startingCash;
        int shares = 0;
        String action = "觀望";
        for (int i = 0; i <= end; i++) {
            double tradePrice = history.get(i).getOpen() > 0
                    ? history.get(i).getOpen() : history.get(i).getClose();
            double referencePrice = i == 0 ? tradePrice : history.get(i - 1).getClose();
            if (tradePrice <= 0 || referencePrice <= 0) continue;
            boolean shouldHold = switch (this) {
                case ROOKIE, INTERMEDIATE -> true;
                case STRONG -> i >= 3 && referencePrice >= averageClose(history, i - 1, 3);
                case BUFFETT -> i == 0 || referencePrice <= averageClose(history, i - 1, 8) * 1.01;
            };
            double allocation = switch (this) {
                case ROOKIE -> 0.35;
                case INTERMEDIATE -> 0.65;
                case STRONG -> 0.90;
                case BUFFETT -> 1.0;
            };
            if (shouldHold && shares == 0) {
                int boughtShares = Math.min((int) Math.floor(startingCash * allocation / tradePrice),
                        (int) Math.floor(cash / tradePrice));
                shares = boughtShares;
                cash -= boughtShares * tradePrice;
                if (i == end) action = "買入 " + boughtShares + " 股";
            } else if (!shouldHold && shares > 0) {
                int soldShares = shares;
                cash += shares * tradePrice;
                shares = 0;
                if (i == end) action = "賣出 " + soldShares + " 股";
            } else if (i == end) {
                action = shares > 0 ? "續抱" : "觀望";
            }
        }
        double closePrice = history.get(end).getClose();
        double tradePrice = history.get(end).getOpen() > 0 ? history.get(end).getOpen() : closePrice;
        double equity = cash + shares * closePrice;
        return new OpponentSnapshot(end + 1, history.get(end).getDate(), action,
                tradePrice, cash, shares, equity, (equity - startingCash) / startingCash);
    }

    public String resultText(double playerReturnRate, double opponentReturnRate) {
        return playerReturnRate >= opponentReturnRate ? "領先" : "落後";
    }

    @Override
    public String toString() { return displayName + "（" + description + "）"; }

    private static double averageClose(List<StockData> history, int end, int period) {
        int start = Math.max(0, end - period + 1);
        return history.subList(start, end + 1).stream()
                .mapToDouble(StockData::getClose).average().orElse(0);
    }

    public record OpponentSnapshot(
            int day,
            String date,
            String action,
            double price,
            double cash,
            int shares,
            double equity,
            double returnRate
    ) {
        private static OpponentSnapshot empty() {
            return new OpponentSnapshot(0, "", "觀望", 0, 1_000_000, 0, 1_000_000, 0);
        }
    }
}
