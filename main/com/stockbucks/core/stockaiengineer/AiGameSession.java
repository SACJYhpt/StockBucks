package com.stockbucks.core.stockaiengineer;

import com.stockbucks.core.stockhistory.StockData;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AiGameSession implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final double UPGRADE_COST = 5_000;
    private static final double COMMISSION_RATE = 0.001425;
    private static final double SELL_TAX_RATE = 0.003;

    private final AiGameScenario scenario;
    private final List<StockData> history;
    private Map<String, List<StockData>> marketHistories;
    private final AiAgentProfile agent;
    private final int dataQualityScore;
    private final String dataQualityLevel;

    private int dayIndex;
    private double cash;
    private int shares;
    private double peakEquity;
    private double transactionCosts;
    private String lastSystemMessage;
    private MarketEvent currentEvent;
    private final List<String> decisionJournal = new ArrayList<>();
    private Map<Integer, Boolean> learningResults = new LinkedHashMap<>();
    private int learningPoints;

    public AiGameSession(AiGameScenario scenario,
                         List<StockData> history,
                         int dataQualityScore,
                         String dataQualityLevel) {
        this.scenario = scenario == null ? AiGameScenario.training("2330") : scenario;
        this.history = sanitizeHistory(history);
        this.marketHistories = new LinkedHashMap<>();
        this.marketHistories.put(this.scenario.getStockId(), List.copyOf(this.history));
        this.agent = AiAgentProfile.rookie();
        this.dataQualityScore = Math.max(0, Math.min(100, dataQualityScore));
        this.dataQualityLevel = dataQualityLevel == null || dataQualityLevel.isBlank() ? "未知" : dataQualityLevel;
        this.dayIndex = 0;
        this.cash = this.scenario.getStartingCash();
        this.shares = 0;
        this.peakEquity = this.scenario.getStartingCash();
        this.transactionCosts = 0;
        this.lastSystemMessage = "單機關卡開始。先觀察資料品質，再決定要交易、觀望或升級能力。";
        this.currentEvent = MarketEventEngine.resolve(null, currentRow(), dayIndex, dataQualityScore);
    }

    public AiGameState currentState() {
        double price = currentPrice();
        double equity = equity(price);
        peakEquity = Math.max(peakEquity, equity);
        double returnRate = (equity - scenario.getStartingCash()) / scenario.getStartingCash();
        double drawdownRate = peakEquity <= 0 ? 0 : (peakEquity - equity) / peakEquity;
        boolean finished = isFinished(drawdownRate);
        int currentScore = score(returnRate, drawdownRate);
        double opponentReturnRate = scenario.getOpponent().returnRate(history, dayIndex);
        return new AiGameState(
                scenario.getTitle(),
                dayIndex + 1,
                currentDate(),
                cash,
                shares,
                price,
                equity,
                returnRate,
                drawdownRate,
                currentScore,
                scenario.getMaxDays(),
                scenario.getPassingScore(),
                finished && currentScore >= scenario.getPassingScore(),
                scenario.getOpponent().getDisplayName(),
                opponentReturnRate,
                scenario.getOpponent().resultText(returnRate, opponentReturnRate),
                dataQualityScore,
                dataQualityLevel,
                finished,
                lastSystemMessage,
                agent.abilitySummary(),
                currentEvent.getTitle(),
                currentEvent.getDescription(),
                currentEvent.getLesson(),
                currentEvent.getPlayerHint()
        );
    }

    public AiGameState nextDay(AiPlayerDecision decision) {
        if (history.isEmpty()) {
            lastSystemMessage = "沒有可用行情資料，無法推進單機 AI 遊戲模式。";
            return currentState();
        }
        if (currentState().isFinished()) {
            lastSystemMessage = "關卡已結束，請開始新關卡後再操作。";
            return currentState();
        }

        AiPlayerDecision safeDecision = decision == null ? AiPlayerDecision.hold() : decision;
        double price = currentPrice();
        applyDecision(safeDecision, price);

        StockData previousRow = currentRow();
        if (dayIndex < lastPlayableIndex()) {
            dayIndex++;
        }

        currentEvent = MarketEventEngine.resolve(previousRow, currentRow(), dayIndex, dataQualityScore);
        double nextPrice = currentPrice();
        double equity = equity(nextPrice);
        peakEquity = Math.max(peakEquity, equity);
        double previousClose = previousPrice();
        double dailyMove = previousClose <= 0 ? 0 : (nextPrice - previousClose) / previousClose;
        lastSystemMessage = buildSystemMessage(safeDecision, dailyMove, equity);
        decisionJournal.add(String.format(
                "第 %d 天｜%s｜資產 %.0f｜%s",
                dayIndex + 1, safeDecision.getAction(), equity, lastSystemMessage));

        return currentState();
    }

    public AiGameScenario getScenario() {
        return scenario;
    }

    public List<StockData> getHistory() {
        return List.copyOf(history);
    }

    public synchronized List<StockData> getOrCreateMarketHistory(String stockId) {
        String normalized = stockId == null || stockId.isBlank()
                ? scenario.getStockId() : stockId.trim();
        ensureMarketHistories();
        return marketHistories.computeIfAbsent(normalized, key ->
                SyntheticMarketGenerator.generate(
                        key, scenario.getMaxDays(), scenario.getDifficulty()));
    }

    public synchronized List<StockData> getExistingMarketHistory(String stockId) {
        ensureMarketHistories();
        List<StockData> rows = marketHistories.get(stockId);
        return rows == null ? List.of() : List.copyOf(rows);
    }

    private void ensureMarketHistories() {
        if (marketHistories == null) {
            marketHistories = new LinkedHashMap<>();
        }
        marketHistories.putIfAbsent(scenario.getStockId(), List.copyOf(history));
    }

    public void syncExternalState(int externalDayIndex, double externalCash, int externalShares) {
        this.dayIndex = Math.max(0, Math.min(externalDayIndex, lastPlayableIndex()));
        this.cash = externalCash;
        this.shares = Math.max(0, externalShares);
        this.peakEquity = Math.max(this.peakEquity, equity(currentPrice()));
        this.currentEvent = MarketEventEngine.resolve(
                dayIndex <= 0 ? null : history.get(dayIndex - 1), currentRow(), dayIndex, dataQualityScore);
    }

    public AiAgentProfile getAgent() {
        return agent;
    }

    public double getTransactionCosts() {
        return transactionCosts;
    }

    public List<String> getDecisionJournal() {
        return List.copyOf(decisionJournal);
    }

    public synchronized boolean recordLearningResult(int gameDay, boolean passed) {
        ensureLearningResults();
        if (learningResults.containsKey(gameDay)) return false;
        learningResults.put(gameDay, passed);
        learningPoints += passed ? 10 : 3;
        return true;
    }

    public synchronized boolean hasLearningResult(int gameDay) {
        ensureLearningResults();
        return learningResults.containsKey(gameDay);
    }

    public synchronized int getLearningPoints() {
        return learningPoints;
    }

    public synchronized int getLearningStreak() {
        ensureLearningResults();
        int streak = 0;
        for (int day = dayIndex; day >= 0; day--) {
            if (!Boolean.TRUE.equals(learningResults.get(day))) break;
            streak++;
        }
        return streak;
    }

    private void ensureLearningResults() {
        if (learningResults == null) learningResults = new LinkedHashMap<>();
    }

    public String completionReport() {
        AiGameState state = currentState();
        return String.format(
                "目標：%s｜最終資產 %.0f｜報酬 %.2f%%｜回撤 %.2f%%｜交易成本 %.0f｜"
                        + "對手報酬 %.2f%%｜分數 %d / %d｜%s",
                scenario.getObjective().getDisplayName(),
                state.getEquity(),
                state.getReturnRate() * 100,
                state.getDrawdownRate() * 100,
                transactionCosts,
                state.getOpponentReturnRate() * 100,
                state.getScore(),
                state.getPassingScore(),
                state.isPassed() ? "通關" : "未通關");
    }

    private void applyDecision(AiPlayerDecision decision, double price) {
        switch (decision.getAction()) {
            case BUY -> buy(decision.getShares(), price);
            case SELL -> sell(decision.getShares(), price);
            case TRAIN_DATA -> upgradeDataReading();
            case TRAIN_RISK -> upgradeRiskControl();
            case TRAIN_TREND -> upgradeTrendReading();
            case HOLD -> lastSystemMessage = "本回合選擇觀望。";
        }
    }

    private void buy(int requestedShares, double price) {
        if (price <= 0 || requestedShares <= 0) {
            lastSystemMessage = "買進失敗：價格或股數不有效。";
            return;
        }
        int affordableShares = (int) Math.floor(cash / price);
        while (affordableShares > 0
                && affordableShares * price + commission(affordableShares * price) > cash) {
            affordableShares--;
        }
        int executedShares = Math.min(requestedShares, affordableShares);
        if (executedShares <= 0) {
            lastSystemMessage = "買進失敗：現金不足。";
            return;
        }
        double grossAmount = executedShares * price;
        double commission = commission(grossAmount);
        cash -= grossAmount + commission;
        transactionCosts += commission;
        shares += executedShares;
        lastSystemMessage = String.format("玩家決策已買進 %d 股，手續費 %.0f 元。", executedShares, commission);
    }

    private void sell(int requestedShares, double price) {
        if (price <= 0 || requestedShares <= 0) {
            lastSystemMessage = "賣出失敗：價格或股數不有效。";
            return;
        }
        int executedShares = Math.min(requestedShares, shares);
        if (executedShares <= 0) {
            lastSystemMessage = "賣出失敗：目前沒有足夠持股。";
            return;
        }
        double grossAmount = executedShares * price;
        double commission = commission(grossAmount);
        double tax = Math.floor(grossAmount * SELL_TAX_RATE
                * scenario.getDifficulty().getTransactionCostMultiplier());
        cash += grossAmount - commission - tax;
        transactionCosts += commission + tax;
        shares -= executedShares;
        lastSystemMessage = String.format(
                "玩家決策已賣出 %d 股，手續費 %.0f 元、證交稅 %.0f 元。",
                executedShares, commission, tax);
    }

    private void upgradeDataReading() {
        if (!payUpgradeCost()) {
            return;
        }
        agent.trainDataSensitivity();
        lastSystemMessage = "完成資料判讀升級。低品質資料造成的分數壓力下降。";
    }

    private void upgradeRiskControl() {
        if (!payUpgradeCost()) {
            return;
        }
        agent.trainRiskControl();
        lastSystemMessage = "完成風控升級。系統會更重視回撤與持股集中風險。";
    }

    private void upgradeTrendReading() {
        if (!payUpgradeCost()) {
            return;
        }
        agent.trainTrendJudgement();
        lastSystemMessage = "完成趨勢判讀升級。價格方向提示會更穩定。";
    }

    private boolean payUpgradeCost() {
        double cost = upgradeCost();
        if (cash < cost) {
            lastSystemMessage = "升級失敗：現金不足。";
            return false;
        }
        cash -= cost;
        return true;
    }

    private String buildSystemMessage(AiPlayerDecision decision, double dailyMove, double equity) {
        List<String> notes = new ArrayList<>();
        notes.add(lastSystemMessage);

        if (effectiveDataQualityScore() < 55 && decision.getAction() == AiPlayerDecision.Action.BUY) {
            notes.add("資料品質偏低時買進，系統會提高風險懲罰。");
        }
        if (currentEvent != null && !currentEvent.getPlayerHint().isBlank()) {
            notes.add("事件提示：" + currentEvent.getPlayerHint());
        }
        if (Math.abs(dailyMove) >= 0.03) {
            notes.add("今日波動超過 3%，請檢查持股與現金配置。");
        }
        if (equity < scenario.getStartingCash() * (1 - scenario.getMaxDrawdownRate())) {
            notes.add("回撤已接近關卡限制，建議先降低持股或升級風控。");
        }
        if (decision.getAction() == AiPlayerDecision.Action.HOLD && dailyMove > 0.02 && shares == 0) {
            notes.add("系統提示：空手時錯過明顯上漲，後續可考慮趨勢判讀升級。");
        }
        return String.join(" ", notes);
    }

    private boolean isFinished(double drawdownRate) {
        return dayIndex >= lastPlayableIndex()
                || drawdownRate >= effectiveDrawdownLimit();
    }

    private int score(double returnRate, double drawdownRate) {
        int value = 50;
        double opponentReturn = scenario.getOpponent().returnRate(history, dayIndex);
        switch (scenario.getObjective()) {
            case BALANCED -> {
                value += (int) Math.round(returnRate * 220);
                value -= (int) Math.round(effectiveDrawdown(drawdownRate) * 180);
            }
            case BEAT_BENCHMARK -> {
                value += (int) Math.round(returnRate * 120);
                value += (int) Math.round((returnRate - opponentReturn) * 260);
                value -= (int) Math.round(effectiveDrawdown(drawdownRate) * 100);
            }
            case CONTROL_DRAWDOWN -> {
                value += (int) Math.round(returnRate * 100);
                value -= (int) Math.round(effectiveDrawdown(drawdownRate) * 320);
                value += drawdownRate <= scenario.getMaxDrawdownRate() * 0.5 ? 12 : 0;
            }
            case PRESERVE_CAPITAL -> {
                value += (int) Math.round(returnRate * (returnRate >= 0 ? 160 : 300));
                value -= (int) Math.round(effectiveDrawdown(drawdownRate) * 240);
                value += cash >= scenario.getStartingCash() * 0.30 ? 8 : 0;
            }
        }
        int quality = effectiveDataQualityScore();
        value += quality >= 80 ? 8 : quality >= 55 ? 3 : -5;
        value += trendPositionBonus();
        return Math.max(0, Math.min(100, value));
    }

    private double commission(double grossAmount) {
        return Math.max(1, Math.floor(grossAmount * COMMISSION_RATE
                * scenario.getDifficulty().getTransactionCostMultiplier()));
    }

    private double upgradeCost() {
        return Math.round(UPGRADE_COST * scenario.getDifficulty().getTransactionCostMultiplier());
    }

    private int effectiveDataQualityScore() {
        int trainedBonus = Math.max(0, agent.getDataSensitivity() - 40) / 2;
        return Math.min(100, dataQualityScore + trainedBonus);
    }

    private double effectiveDrawdown(double drawdownRate) {
        double reduction = Math.max(0, agent.getRiskControl() - 45) / 200.0;
        return drawdownRate * Math.max(0.65, 1 - reduction);
    }

    private double effectiveDrawdownLimit() {
        double bonus = Math.max(0, agent.getRiskControl() - 45) / 250.0;
        return scenario.getMaxDrawdownRate() * (1 + Math.min(0.20, bonus));
    }

    private int trendPositionBonus() {
        if (history.size() < 2 || dayIndex <= 0) {
            return 0;
        }
        double move = currentPrice() - previousPrice();
        boolean aligned = (move > 0 && shares > 0) || (move < 0 && shares == 0);
        if (!aligned) {
            return 0;
        }
        return Math.max(0, agent.getTrendJudgement() - 45) / 8;
    }

    private double currentPrice() {
        StockData row = currentRow();
        return row == null ? 0 : row.getClose();
    }

    private double previousPrice() {
        if (history.isEmpty()) {
            return 0;
        }
        int previousIndex = Math.max(0, dayIndex - 1);
        return history.get(previousIndex).getClose();
    }

    private String currentDate() {
        StockData row = currentRow();
        return row == null ? "" : row.getDate();
    }

    private StockData currentRow() {
        if (history.isEmpty()) {
            return null;
        }
        int safeIndex = Math.max(0, Math.min(dayIndex, history.size() - 1));
        return history.get(safeIndex);
    }

    private double equity(double price) {
        return cash + shares * Math.max(0, price);
    }

    private int lastPlayableIndex() {
        return Math.max(0, Math.min(history.size(), scenario.getMaxDays()) - 1);
    }

    private List<StockData> sanitizeHistory(List<StockData> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(rows.stream()
                .filter(row -> row != null && row.getClose() > 0)
                .toList());
    }
}
