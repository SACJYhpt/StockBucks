package com.stockbucks.core.analysis;

import java.io.Serializable;
import java.util.UUID;

public record AlertRule(
        String id,
        String stockId,
        Type type,
        double threshold,
        boolean enabled
) implements Serializable {
    private static final long serialVersionUID = 1L;

    public AlertRule {
        id = id == null || id.isBlank() ? UUID.randomUUID().toString() : id;
        stockId = stockId == null ? "" : stockId.trim();
        type = type == null ? Type.PRICE_ABOVE : type;
    }

    public static AlertRule create(String stockId, Type type, double threshold) {
        return new AlertRule(null, stockId, type, threshold, true);
    }

    public enum Type {
        PRICE_ABOVE("價格突破"),
        PRICE_BELOW("價格跌破"),
        CHANGE_ABOVE("漲幅超過 (%)"),
        CHANGE_BELOW("跌幅超過 (%)"),
        VOLUME_RATIO_ABOVE("量比超過"),
        SMA5_CROSS_ABOVE_SMA20("MA5 上穿 MA20"),
        SMA5_CROSS_BELOW_SMA20("MA5 下穿 MA20");

        private final String displayName;

        Type(String displayName) {
            this.displayName = displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }
}
