package com.stockbucks.core.stockaiengineer;

import java.io.Serializable;

public final class AiGameScenario implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id;
    private final String title;
    private final String description;
    private final String stockId;
    private final double startingCash;
    private final int maxDays;
    private final AiGameDifficulty difficulty;
    private final AiGameOpponent opponent;
    private final AiGameObjective objective;
    private final double maxDrawdownRate;

    public AiGameScenario(String id,
                          String title,
                          String description,
                          String stockId,
                          double startingCash,
                          int maxDays,
                          AiGameDifficulty difficulty,
                          AiGameOpponent opponent,
                          AiGameObjective objective,
                          double maxDrawdownRate) {
        this.id = id == null || id.isBlank() ? "single-player" : id;
        this.title = title == null || title.isBlank() ? "單機 AI 遊戲模式" : title;
        this.description = description == null ? "" : description;
        this.stockId = stockId == null || stockId.isBlank() ? "2330" : stockId;
        this.startingCash = startingCash <= 0 ? 1_000_000 : startingCash;
        this.maxDays = Math.max(5, maxDays);
        this.difficulty = difficulty == null ? AiGameDifficulty.NORMAL : difficulty;
        this.opponent = opponent == null ? AiGameOpponent.INTERMEDIATE : opponent;
        this.objective = objective == null ? AiGameObjective.BALANCED : objective;
        this.maxDrawdownRate = maxDrawdownRate <= 0 ? 0.15 : maxDrawdownRate;
    }

    public static AiGameScenario training(String stockId) {
        return custom(stockId, AiGameDifficulty.NORMAL, 30, AiGameOpponent.INTERMEDIATE, AiGameObjective.BALANCED);
    }

    public static AiGameScenario custom(String stockId,
                                        AiGameDifficulty difficulty,
                                        int maxDays,
                                        AiGameOpponent opponent) {
        return custom(stockId, difficulty, maxDays, opponent, AiGameObjective.BALANCED);
    }

    public static AiGameScenario custom(String stockId,
                                        AiGameDifficulty difficulty,
                                        int maxDays,
                                        AiGameOpponent opponent,
                                        AiGameObjective objective) {
        String normalizedStockId = stockId == null || stockId.isBlank() ? "2330" : stockId.trim();
        AiGameDifficulty safeDifficulty = difficulty == null ? AiGameDifficulty.NORMAL : difficulty;
        AiGameOpponent safeOpponent = opponent == null ? AiGameOpponent.INTERMEDIATE : opponent;
        return new AiGameScenario(
                "single-player-" + normalizedStockId + "-" + safeDifficulty.name().toLowerCase(),
                "單機交易挑戰",
                "玩家自行決策，在時間限制內達到通關分數，並嘗試打敗本地基準對手。",
                normalizedStockId,
                1_000_000,
                maxDays,
                safeDifficulty,
                safeOpponent,
                objective,
                safeDifficulty.getMaxDrawdownRate()
        );
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getStockId() {
        return stockId;
    }

    public double getStartingCash() {
        return startingCash;
    }

    public int getMaxDays() {
        return maxDays;
    }

    public AiGameDifficulty getDifficulty() {
        return difficulty;
    }

    public int getPassingScore() {
        return difficulty.getPassingScore();
    }

    public AiGameOpponent getOpponent() {
        return opponent;
    }

    public AiGameObjective getObjective() {
        return objective;
    }

    public double getMaxDrawdownRate() {
        return maxDrawdownRate;
    }
}
