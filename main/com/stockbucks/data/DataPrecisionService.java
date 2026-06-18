package com.stockbucks.data;

import com.stockbucks.core.stockhistory.StockData;
import com.stockbucks.core.stockhistory.StockHistoryAttempt;
import com.stockbucks.core.stocklive.StockQuote;
import com.stockbucks.core.stocklive.StockQuoteAttempt;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class DataPrecisionService {
    private static final double PRICE_DRIFT_WARNING_RATE = 0.01;

    private DataPrecisionService() {
    }

    static DataQualityReport evaluateHistory(String stockId,
                                             LocalDate fromDate,
                                             LocalDate toDate,
                                             List<StockHistoryAttempt> attempts) {
        if (attempts == null || attempts.isEmpty()) {
            return DataQualityReport.unavailable(stockId, "歷史資料", "沒有任何歷史資料來源回應。");
        }

        List<StockHistoryAttempt> successful = attempts.stream()
                .filter(attempt -> "success".equals(attempt.getStatus()))
                .filter(attempt -> !attempt.getData().isEmpty())
                .toList();

        if (successful.isEmpty()) {
            return DataQualityReport.unavailable(stockId, "歷史資料", "所有歷史資料來源都沒有成功回傳資料。");
        }

        List<String> issues = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();
        int bestRowCount = successful.stream().mapToInt(StockHistoryAttempt::getRowCount).max().orElse(0);
        int successfulSourceCount = successful.size();
        int expectedTradingDays = expectedTradingDays(fromDate, toDate);
        int invalidOhlcRows = countInvalidOhlcRows(successful);
        double latestDriftRate = latestHistoryPriceDrift(successful);

        int score = 35;
        score += Math.min(20, successfulSourceCount * 8);
        score += officialHistorySourceSucceeded(successful) ? 15 : 0;
        score += historyCoverageScore(bestRowCount, expectedTradingDays);
        score += invalidOhlcRows == 0 ? 15 : -Math.min(20, invalidOhlcRows * 2);
        score += latestDriftRate <= PRICE_DRIFT_WARNING_RATE ? 10 : -15;

        if (successfulSourceCount == 1) {
            issues.add("目前只有單一成功資料來源，缺少交叉驗證。");
            suggestions.add("建議同時啟用 TWSE/TPEx、FinMind 或 Web fallback 進行比對。");
        }
        if (expectedTradingDays > 0 && bestRowCount < expectedTradingDays * 0.6) {
            issues.add("歷史資料覆蓋率偏低。");
            suggestions.add("建議補齊日期區間或檢查資料來源是否只回傳部分資料。");
        }
        if (invalidOhlcRows > 0) {
            issues.add("發現 " + invalidOhlcRows + " 筆 OHLC 價格邏輯異常。");
            suggestions.add("建議排除異常 K 線，避免回測與 AI 判斷失真。");
        }
        if (latestDriftRate > PRICE_DRIFT_WARNING_RATE) {
            issues.add("不同資料來源的最新收盤價差異超過 1%。");
            suggestions.add("建議保留高可信來源，並將差異過大的來源標記為低信任。");
        }

        return new DataQualityReport(
                stockId,
                "歷史資料",
                score,
                historySourceSummary(successful),
                successfulSourceCount,
                bestRowCount,
                fromDate,
                toDate,
                issues,
                suggestions
        );
    }

    static DataQualityReport evaluateQuote(String stockId, List<StockQuoteAttempt> attempts) {
        if (attempts == null || attempts.isEmpty()) {
            return DataQualityReport.unavailable(stockId, "即時報價", "沒有任何報價來源回應。");
        }

        List<StockQuoteAttempt> successful = attempts.stream()
                .filter(attempt -> "success".equals(attempt.getStatus()))
                .filter(attempt -> attempt.getQuote() != null)
                .filter(attempt -> attempt.getQuote().getLastPrice() > 0)
                .toList();

        if (successful.isEmpty()) {
            return DataQualityReport.unavailable(stockId, "即時報價", "所有報價來源都沒有成功回傳價格。");
        }

        List<String> issues = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();
        int successfulSourceCount = successful.size();
        double driftRate = quotePriceDrift(successful);

        int score = 40;
        score += Math.min(25, successfulSourceCount * 10);
        score += bestQuoteRank(successful) <= 2 ? 15 : 0;
        score += hasNearRealtimeSource(successful) ? 10 : 0;
        score += driftRate <= PRICE_DRIFT_WARNING_RATE ? 10 : -20;

        if (successfulSourceCount == 1) {
            issues.add("目前只有單一報價來源，價格無法交叉驗證。");
            suggestions.add("建議啟用 broker、web 或 Fugle 其中至少兩個來源。");
        }
        if (!hasNearRealtimeSource(successful)) {
            issues.add("目前報價來源可能偏向日資料，精度不適合即時交易模式。");
            suggestions.add("即時模式建議使用 broker 或 web 報價作為優先來源。");
        }
        if (driftRate > PRICE_DRIFT_WARNING_RATE) {
            issues.add("不同報價來源價格差異超過 1%。");
            suggestions.add("建議暫停自動交易，改以最高順位來源或人工確認。");
        }

        return new DataQualityReport(
                stockId,
                "即時報價",
                score,
                quoteSourceSummary(successful),
                successfulSourceCount,
                successfulSourceCount,
                null,
                null,
                issues,
                suggestions
        );
    }

    private static int expectedTradingDays(LocalDate fromDate, LocalDate toDate) {
        if (fromDate == null || toDate == null || fromDate.isAfter(toDate)) {
            return 0;
        }
        int count = 0;
        LocalDate cursor = fromDate;
        while (!cursor.isAfter(toDate)) {
            DayOfWeek day = cursor.getDayOfWeek();
            if (day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY) {
                count++;
            }
            cursor = cursor.plusDays(1);
        }
        return count;
    }

    private static int historyCoverageScore(int rowCount, int expectedTradingDays) {
        if (expectedTradingDays <= 0) {
            return rowCount > 0 ? 10 : 0;
        }
        double coverage = Math.min(1.0, rowCount / (double) expectedTradingDays);
        return (int) Math.round(coverage * 15);
    }

    private static boolean officialHistorySourceSucceeded(List<StockHistoryAttempt> attempts) {
        return attempts.stream().anyMatch(attempt ->
                "twse".equals(attempt.getProviderName()) || "tpex".equals(attempt.getProviderName()));
    }

    private static int countInvalidOhlcRows(List<StockHistoryAttempt> attempts) {
        int count = 0;
        for (StockHistoryAttempt attempt : attempts) {
            for (StockData row : attempt.getData()) {
                if (!isValidOhlc(row)) {
                    count++;
                }
            }
        }
        return count;
    }

    private static boolean isValidOhlc(StockData row) {
        if (row == null) {
            return false;
        }
        double open = row.getOpen();
        double high = row.getHigh();
        double low = row.getLow();
        double close = row.getClose();
        if (open <= 0 || high <= 0 || low <= 0 || close <= 0) {
            return false;
        }
        return low <= open && low <= close && high >= open && high >= close && low <= high;
    }

    private static double latestHistoryPriceDrift(List<StockHistoryAttempt> attempts) {
        List<Double> prices = attempts.stream()
                .map(StockHistoryAttempt::getData)
                .map(DataPrecisionService::latestStockData)
                .filter(row -> row != null && row.getClose() > 0)
                .map(StockData::getClose)
                .toList();
        return driftRate(prices);
    }

    private static StockData latestStockData(List<StockData> rows) {
        if (rows == null || rows.isEmpty()) {
            return null;
        }
        return rows.stream()
                .max(Comparator.comparing(row -> normalizeDate(row.getDate())))
                .orElse(rows.get(rows.size() - 1));
    }

    private static String normalizeDate(String date) {
        if (date == null) {
            return "";
        }
        String trimmed = date.trim();
        if (trimmed.matches("\\d{4}/\\d{1,2}/\\d{1,2}")) {
            String[] parts = trimmed.split("/");
            return "%s-%02d-%02d".formatted(parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
        }
        return trimmed;
    }

    private static double quotePriceDrift(List<StockQuoteAttempt> attempts) {
        List<Double> prices = attempts.stream()
                .map(StockQuoteAttempt::getQuote)
                .filter(quote -> quote != null && quote.getLastPrice() > 0)
                .map(StockQuote::getLastPrice)
                .toList();
        return driftRate(prices);
    }

    private static double driftRate(List<Double> prices) {
        if (prices == null || prices.size() <= 1) {
            return 0;
        }
        double min = prices.stream().mapToDouble(Double::doubleValue).min().orElse(0);
        double max = prices.stream().mapToDouble(Double::doubleValue).max().orElse(0);
        if (min <= 0) {
            return 1;
        }
        return (max - min) / min;
    }

    private static int bestQuoteRank(List<StockQuoteAttempt> attempts) {
        return attempts.stream().mapToInt(StockQuoteAttempt::getSourceRank).min().orElse(99);
    }

    private static boolean hasNearRealtimeSource(List<StockQuoteAttempt> attempts) {
        return attempts.stream().anyMatch(attempt -> {
            String granularity = attempt.getDataGranularity();
            return granularity != null
                    && (granularity.contains("tick")
                    || granularity.contains("minute")
                    || granularity.contains("near-realtime")
                    || granularity.contains("1m"));
        });
    }

    private static String historySourceSummary(List<StockHistoryAttempt> attempts) {
        List<String> parts = new ArrayList<>();
        for (StockHistoryAttempt attempt : attempts) {
            parts.add(attempt.getProviderName() + "(" + attempt.getRowCount() + ")");
        }
        return String.join(", ", parts);
    }

    private static String quoteSourceSummary(List<StockQuoteAttempt> attempts) {
        List<String> parts = new ArrayList<>();
        for (StockQuoteAttempt attempt : attempts) {
            StockQuote quote = attempt.getQuote();
            parts.add(attempt.getProviderName() + "(" + String.format("%.2f", quote.getLastPrice()) + ")");
        }
        return String.join(", ", parts);
    }
}
