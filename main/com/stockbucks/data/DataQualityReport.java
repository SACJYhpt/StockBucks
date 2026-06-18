package com.stockbucks.data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class DataQualityReport {
    public enum Level {
        HIGH("高精度"),
        MEDIUM("中精度"),
        LOW("低精度"),
        UNUSABLE("不可用");

        private final String displayName;

        Level(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    private final String stockId;
    private final String dataType;
    private final int score;
    private final Level level;
    private final String sourceSummary;
    private final int successfulSourceCount;
    private final int rowCount;
    private final LocalDate fromDate;
    private final LocalDate toDate;
    private final LocalDateTime generatedAt;
    private final List<String> issues;
    private final List<String> suggestions;

    public DataQualityReport(String stockId,
                             String dataType,
                             int score,
                             String sourceSummary,
                             int successfulSourceCount,
                             int rowCount,
                             LocalDate fromDate,
                             LocalDate toDate,
                             List<String> issues,
                             List<String> suggestions) {
        this.stockId = stockId == null ? "" : stockId;
        this.dataType = dataType == null ? "" : dataType;
        this.score = Math.max(0, Math.min(100, score));
        this.level = resolveLevel(this.score, successfulSourceCount, rowCount);
        this.sourceSummary = sourceSummary == null ? "" : sourceSummary;
        this.successfulSourceCount = Math.max(0, successfulSourceCount);
        this.rowCount = Math.max(0, rowCount);
        this.fromDate = fromDate;
        this.toDate = toDate;
        this.generatedAt = LocalDateTime.now();
        this.issues = issues == null ? List.of() : List.copyOf(issues);
        this.suggestions = suggestions == null ? List.of() : List.copyOf(suggestions);
    }

    public static DataQualityReport unavailable(String stockId, String dataType, String reason) {
        return new DataQualityReport(
                stockId,
                dataType,
                0,
                "",
                0,
                0,
                null,
                null,
                List.of(reason == null || reason.isBlank() ? "沒有可用資料。" : reason),
                List.of("請檢查 API 設定、網路連線或本地快取資料。")
        );
    }

    public String getStockId() {
        return stockId;
    }

    public String getDataType() {
        return dataType;
    }

    public int getScore() {
        return score;
    }

    public Level getLevel() {
        return level;
    }

    public String getLevelName() {
        return level.getDisplayName();
    }

    public String getSourceSummary() {
        return sourceSummary;
    }

    public int getSuccessfulSourceCount() {
        return successfulSourceCount;
    }

    public int getRowCount() {
        return rowCount;
    }

    public LocalDate getFromDate() {
        return fromDate;
    }

    public LocalDate getToDate() {
        return toDate;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    public List<String> getIssues() {
        return issues;
    }

    public List<String> getSuggestions() {
        return suggestions;
    }

    public boolean isUsable() {
        return level != Level.UNUSABLE;
    }

    public String summaryLine() {
        String sources = sourceSummary.isBlank() ? "無來源" : sourceSummary;
        return "%s | %s | %d 分 | 來源：%s".formatted(dataType, getLevelName(), score, sources);
    }

    private Level resolveLevel(int score, int successfulSourceCount, int rowCount) {
        if (successfulSourceCount <= 0 || rowCount <= 0 || score <= 0) {
            return Level.UNUSABLE;
        }
        if (score >= 80) {
            return Level.HIGH;
        }
        if (score >= 55) {
            return Level.MEDIUM;
        }
        return Level.LOW;
    }
}
