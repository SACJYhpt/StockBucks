package com.stockbucks.core.simulation;

public enum MarketMode {
    REALTIME("即時工具模式"),
    HISTORY("歷史模擬模式"),
    AI_RANDOM("單機 AI 遊戲模式");

    private final String displayName;

    MarketMode(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
