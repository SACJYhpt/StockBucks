package com.stockbucks.gui;

import com.stockbucks.core.stockhistory.StockData;

import java.time.LocalDate;
import java.util.List;

public final class HistoryReplayController {
    public int findStartIndex(List<StockData> rows, LocalDate targetDate) {
        if (rows == null || rows.isEmpty() || targetDate == null) {
            return -1;
        }
        int lastBefore = -1;
        for (int i = 0; i < rows.size(); i++) {
            LocalDate rowDate = dateOf(rows.get(i));
            if (rowDate == null) {
                continue;
            }
            if (!rowDate.isBefore(targetDate)) {
                return i;
            }
            lastBefore = i;
        }
        return lastBefore;
    }

    public boolean canResolve(List<StockData> rows, LocalDate targetDate) {
        if (rows == null || rows.isEmpty() || targetDate == null) {
            return false;
        }
        LocalDate firstDate = dateOf(rows.get(0));
        LocalDate lastDate = dateOf(rows.get(rows.size() - 1));
        return firstDate != null
                && lastDate != null
                && !targetDate.isBefore(firstDate.minusDays(7))
                && !targetDate.isAfter(lastDate);
    }

    public List<StockData> visibleRows(List<StockData> rows, int currentIndex) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        int end = Math.max(0, Math.min(currentIndex + 1, rows.size()));
        return List.copyOf(rows.subList(0, end));
    }

    public LocalDate dateOf(StockData data) {
        return parseDate(normalizedDate(data));
    }

    public LocalDate parseDate(String value) {
        try {
            return value == null || value.isBlank()
                    ? null
                    : LocalDate.parse(value.replace("/", "-").trim());
        } catch (RuntimeException exception) {
            return null;
        }
    }

    public String normalizedDate(StockData data) {
        return data == null || data.getDate() == null
                ? ""
                : data.getDate().replace("/", "-").trim();
    }
}
