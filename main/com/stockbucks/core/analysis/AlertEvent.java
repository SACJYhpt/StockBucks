package com.stockbucks.core.analysis;

import java.time.LocalDateTime;

public record AlertEvent(
        String ruleId,
        String stockId,
        AlertRule.Type type,
        String message,
        double observedValue,
        LocalDateTime triggeredAt
) {
}
