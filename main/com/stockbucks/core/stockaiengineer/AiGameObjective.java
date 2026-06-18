package com.stockbucks.core.stockaiengineer;

public enum AiGameObjective {
    BALANCED("綜合績效", "兼顧報酬、回撤與資料品質。"),
    BEAT_BENCHMARK("擊敗對手", "主要目標是取得高於基準對手的報酬。"),
    CONTROL_DRAWDOWN("控制回撤", "在限制天數內把最大回撤維持在安全範圍。"),
    PRESERVE_CAPITAL("保住本金", "市場不利時優先維持正報酬與現金彈性。");

    private final String displayName;
    private final String description;

    AiGameObjective(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
