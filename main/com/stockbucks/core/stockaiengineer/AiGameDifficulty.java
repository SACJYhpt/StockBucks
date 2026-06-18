package com.stockbucks.core.stockaiengineer;

public enum AiGameDifficulty {
    EASY("入門", 55, 0.18, 0.85, -0.05, "保住 95% 以上的期末總資產"),
    NORMAL("標準", 70, 0.12, 1.00, 0.00, "期末總資產不得低於起始資金"),
    HARD("挑戰", 82, 0.09, 1.10, 0.03, "期末總資產至少成長 3%"),
    EXPERT("專家", 90, 0.06, 1.20, 0.06, "期末總資產至少成長 6%");

    private final String displayName;
    private final int passingScore;
    private final double maxDrawdownRate;
    private final double transactionCostMultiplier;
    private final double requiredReturnRate;
    private final String description;

    AiGameDifficulty(String displayName,
                     int passingScore,
                     double maxDrawdownRate,
                     double transactionCostMultiplier,
                     double requiredReturnRate,
                     String description) {
        this.displayName = displayName;
        this.passingScore = passingScore;
        this.maxDrawdownRate = maxDrawdownRate;
        this.transactionCostMultiplier = transactionCostMultiplier;
        this.requiredReturnRate = requiredReturnRate;
        this.description = description;
    }

    public String getDisplayName() { return displayName; }
    public int getPassingScore() { return passingScore; }
    public double getMaxDrawdownRate() { return maxDrawdownRate; }
    public double getTransactionCostMultiplier() { return transactionCostMultiplier; }
    public double getRequiredReturnRate() { return requiredReturnRate; }
    public String getDescription() { return description; }

    @Override
    public String toString() {
        return displayName + "（" + description + "）";
    }
}
