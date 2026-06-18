package com.stockbucks.core.stockaiengineer;

public final class AiGameState {
    private final String scenarioTitle;
    private final int dayIndex;
    private final String date;
    private final double cash;
    private final int shares;
    private final double currentPrice;
    private final double equity;
    private final double returnRate;
    private final double drawdownRate;
    private final int score;
    private final int maxDays;
    private final int passingScore;
    private final boolean passed;
    private final String opponentName;
    private final double opponentReturnRate;
    private final String opponentResult;
    private final int dataQualityScore;
    private final String dataQualityLevel;
    private final boolean finished;
    private final String coachMessage;
    private final String abilitySummary;
    private final String eventTitle;
    private final String eventDescription;
    private final String eventLesson;
    private final String eventHint;

    public AiGameState(String scenarioTitle,
                       int dayIndex,
                       String date,
                       double cash,
                       int shares,
                       double currentPrice,
                       double equity,
                       double returnRate,
                       double drawdownRate,
                       int score,
                       int maxDays,
                       int passingScore,
                       boolean passed,
                       String opponentName,
                       double opponentReturnRate,
                       String opponentResult,
                       int dataQualityScore,
                       String dataQualityLevel,
                       boolean finished,
                       String coachMessage,
                       String abilitySummary,
                       String eventTitle,
                       String eventDescription,
                       String eventLesson,
                       String eventHint) {
        this.scenarioTitle = scenarioTitle == null ? "" : scenarioTitle;
        this.dayIndex = Math.max(0, dayIndex);
        this.date = date == null ? "" : date;
        this.cash = cash;
        this.shares = Math.max(0, shares);
        this.currentPrice = currentPrice;
        this.equity = equity;
        this.returnRate = returnRate;
        this.drawdownRate = drawdownRate;
        this.score = Math.max(0, Math.min(100, score));
        this.maxDays = Math.max(1, maxDays);
        this.passingScore = Math.max(0, Math.min(100, passingScore));
        this.passed = passed;
        this.opponentName = opponentName == null ? "" : opponentName;
        this.opponentReturnRate = opponentReturnRate;
        this.opponentResult = opponentResult == null ? "" : opponentResult;
        this.dataQualityScore = Math.max(0, Math.min(100, dataQualityScore));
        this.dataQualityLevel = dataQualityLevel == null ? "" : dataQualityLevel;
        this.finished = finished;
        this.coachMessage = coachMessage == null ? "" : coachMessage;
        this.abilitySummary = abilitySummary == null ? "" : abilitySummary;
        this.eventTitle = eventTitle == null ? "" : eventTitle;
        this.eventDescription = eventDescription == null ? "" : eventDescription;
        this.eventLesson = eventLesson == null ? "" : eventLesson;
        this.eventHint = eventHint == null ? "" : eventHint;
    }

    public String getScenarioTitle() {
        return scenarioTitle;
    }

    public int getDayIndex() {
        return dayIndex;
    }

    public String getDate() {
        return date;
    }

    public double getCash() {
        return cash;
    }

    public int getShares() {
        return shares;
    }

    public double getCurrentPrice() {
        return currentPrice;
    }

    public double getEquity() {
        return equity;
    }

    public double getReturnRate() {
        return returnRate;
    }

    public double getDrawdownRate() {
        return drawdownRate;
    }

    public int getScore() {
        return score;
    }

    public int getMaxDays() {
        return maxDays;
    }

    public int getPassingScore() {
        return passingScore;
    }

    public boolean isPassed() {
        return passed;
    }

    public String getOpponentName() {
        return opponentName;
    }

    public double getOpponentReturnRate() {
        return opponentReturnRate;
    }

    public String getOpponentResult() {
        return opponentResult;
    }

    public int getDataQualityScore() {
        return dataQualityScore;
    }

    public String getDataQualityLevel() {
        return dataQualityLevel;
    }

    public boolean isFinished() {
        return finished;
    }

    public String getCoachMessage() {
        return coachMessage;
    }

    public String getAbilitySummary() {
        return abilitySummary;
    }

    public String getEventTitle() {
        return eventTitle;
    }

    public String getEventDescription() {
        return eventDescription;
    }

    public String getEventLesson() {
        return eventLesson;
    }

    public String getEventHint() {
        return eventHint;
    }
}
