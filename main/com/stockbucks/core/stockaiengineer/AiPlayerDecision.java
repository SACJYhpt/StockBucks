package com.stockbucks.core.stockaiengineer;

public final class AiPlayerDecision {
    public enum Action {
        BUY,
        SELL,
        HOLD,
        TRAIN_DATA,
        TRAIN_RISK,
        TRAIN_TREND
    }

    private final Action action;
    private final int shares;
    private final String note;

    public AiPlayerDecision(Action action, int shares, String note) {
        this.action = action == null ? Action.HOLD : action;
        this.shares = Math.max(0, shares);
        this.note = note == null ? "" : note;
    }

    public static AiPlayerDecision hold() {
        return new AiPlayerDecision(Action.HOLD, 0, "");
    }

    public static AiPlayerDecision buy(int shares) {
        return new AiPlayerDecision(Action.BUY, shares, "");
    }

    public static AiPlayerDecision sell(int shares) {
        return new AiPlayerDecision(Action.SELL, shares, "");
    }

    public static AiPlayerDecision trainData() {
        return new AiPlayerDecision(Action.TRAIN_DATA, 0, "");
    }

    public static AiPlayerDecision trainRisk() {
        return new AiPlayerDecision(Action.TRAIN_RISK, 0, "");
    }

    public static AiPlayerDecision trainTrend() {
        return new AiPlayerDecision(Action.TRAIN_TREND, 0, "");
    }

    public Action getAction() {
        return action;
    }

    public int getShares() {
        return shares;
    }

    public String getNote() {
        return note;
    }
}
