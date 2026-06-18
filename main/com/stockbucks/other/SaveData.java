package com.stockbucks.other;

import com.stockbucks.core.stockaiengineer.AiGameSession;
import com.stockbucks.core.analysis.AlertRule;
import com.stockbucks.core.analysis.PerformanceTracker;
import com.stockbucks.core.analysis.TradeNote;
import com.stockbucks.core.simulation.User;
import com.stockbucks.core.simulation.MarketMode;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class SaveData implements Serializable {
    private static final long serialVersionUID = 1L;

    private User user;
    private int dayIndex;
    private String saveName;
    private MarketMode marketMode;
    private String entryTime;
    private String savedAt;
    private double initialCash;
    private AiGameSession aiGameSession;
    private List<AlertRule> alertRules;
    private PerformanceTracker performanceTracker;
    private List<TradeNote> tradeNotes;

    //新增這個欄位：用來存儲可序列化的自選股分頁與字卡
    private LinkedHashMap<String, ArrayList<String>> serializableWatchlist;

    public SaveData(User user, int dayIndex, String saveName) {
        this(user, dayIndex, saveName, MarketMode.HISTORY, null);
    }

    public SaveData(User user, int dayIndex, String saveName, MarketMode marketMode) {
        this(user, dayIndex, saveName, marketMode, null);
    }

    public SaveData(User user, int dayIndex, String saveName, MarketMode marketMode, LinkedHashMap<String, ArrayList<String>> watchlist) {
        this(user, dayIndex, saveName, marketMode, watchlist, nowText(), user == null ? 0.0 : user.getCash(), nowText());
    }

    public SaveData(User user, int dayIndex, String saveName, MarketMode marketMode, LinkedHashMap<String, ArrayList<String>> watchlist,
                    String entryTime, double initialCash, String savedAt) {
        this(user, dayIndex, saveName, marketMode, watchlist, entryTime, initialCash, savedAt, null);
    }

    public SaveData(User user,
                    int dayIndex,
                    String saveName,
                    MarketMode marketMode,
                    LinkedHashMap<String, ArrayList<String>> watchlist,
                    String entryTime,
                    double initialCash,
                    String savedAt,
                    AiGameSession aiGameSession) {
        this(user, dayIndex, saveName, marketMode, watchlist, entryTime, initialCash, savedAt,
                aiGameSession, List.of(), null, List.of());
    }

    public SaveData(User user,
                    int dayIndex,
                    String saveName,
                    MarketMode marketMode,
                    LinkedHashMap<String, ArrayList<String>> watchlist,
                    String entryTime,
                    double initialCash,
                    String savedAt,
                    AiGameSession aiGameSession,
                    List<AlertRule> alertRules,
                    PerformanceTracker performanceTracker,
                    List<TradeNote> tradeNotes) {
        this.user = user;
        this.dayIndex = dayIndex;
        this.saveName = saveName;
        this.marketMode = marketMode == null ? MarketMode.HISTORY : marketMode;
        this.serializableWatchlist = watchlist;
        this.entryTime = isBlank(entryTime) ? nowText() : entryTime;
        this.initialCash = initialCash;
        this.savedAt = isBlank(savedAt) ? nowText() : savedAt;
        this.aiGameSession = aiGameSession;
        this.alertRules = alertRules == null ? new ArrayList<>() : new ArrayList<>(alertRules);
        this.performanceTracker = performanceTracker;
        this.tradeNotes = tradeNotes == null ? new ArrayList<>() : new ArrayList<>(tradeNotes);
    }

    // Getters
    public User getUser() { return user; }
    public int getDayIndex() { return dayIndex; }
    public String getSaveName() { return saveName; }
    public MarketMode getMarketMode() { return marketMode == null ? MarketMode.HISTORY : marketMode; }
    public LinkedHashMap<String, ArrayList<String>> getSerializableWatchlist() { return serializableWatchlist; }
    public String getEntryTime() { return isBlank(entryTime) ? nowText() : entryTime; }
    public String getSavedAt() { return isBlank(savedAt) ? nowText() : savedAt; }
    public double getInitialCash() { return initialCash > 0 ? initialCash : (user == null ? 0.0 : user.getCash()); }
    public AiGameSession getAiGameSession() { return aiGameSession; }
    public List<AlertRule> getAlertRules() {
        return alertRules == null ? List.of() : List.copyOf(alertRules);
    }
    public PerformanceTracker getPerformanceTracker() { return performanceTracker; }
    public List<TradeNote> getTradeNotes() {
        return tradeNotes == null ? List.of() : List.copyOf(tradeNotes);
    }

    public static String nowText() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
