package com.stockbucks.core.analysis;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

public record TradeNote(
        String id,
        String stockId,
        String marketDate,
        String text,
        LocalDateTime createdAt
) implements Serializable {
    private static final long serialVersionUID = 1L;

    public TradeNote {
        id = id == null || id.isBlank() ? UUID.randomUUID().toString() : id;
        stockId = stockId == null ? "" : stockId.trim();
        marketDate = marketDate == null ? "" : marketDate.trim();
        text = text == null ? "" : text.trim();
        createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
    }

    public static TradeNote create(String stockId, String marketDate, String text) {
        return new TradeNote(null, stockId, marketDate, text, null);
    }
}
