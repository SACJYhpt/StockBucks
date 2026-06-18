package com.stockbucks.gui;

import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.Styles;

import com.stockbucks.data.DataHub;
import com.stockbucks.core.analysis.AlertEvent;
import com.stockbucks.core.analysis.AlertRule;
import com.stockbucks.core.analysis.MarketAlertEngine;
import com.stockbucks.core.analysis.PerformanceTracker;
import com.stockbucks.core.analysis.TradeNote;
import com.stockbucks.core.stockhistory.StockData;
import com.stockbucks.core.stockaiengineer.AiGameSession;
import com.stockbucks.core.stockaiengineer.AiGameOpponent;
import com.stockbucks.core.stocklive.IntradayBar;
import com.stockbucks.core.stocklive.StockQuote;
import com.stockbucks.core.simulation.Order;
import com.stockbucks.core.simulation.PriceSimulator;
import com.stockbucks.core.simulation.TradeRecord;
import com.stockbucks.core.simulation.TradingEngine;
import com.stockbucks.core.simulation.User;
import com.stockbucks.other.SaveData;
import com.stockbucks.other.SaveManager;

import javafx.application.Application;
import javafx.application.Platform;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.geometry.Rectangle2D;

import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;

import javafx.stage.Stage;
import javafx.stage.Screen;
import javafx.stage.StageStyle;

import javafx.animation.TranslateTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.FadeTransition;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

import javafx.util.Duration;
import javafx.util.StringConverter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Map;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

public class MainApp extends Application {
    private SaveData initialSaveData = null;
    private String entryTime = SaveData.nowText();
    private double initialCash = 0.0;
    private String currentSelectedStockId = "2330";
    private User user;
    private Timeline marketSearchDebounce = null;
    private Timeline tradeSearchDebounce = null;
    private List<LocalDate> realtimeChartDates = new ArrayList<>();
    private List<StockData> realtimeChartHistory = new ArrayList<>();
    private TradingEngine tradingEngine;
    private PriceSimulator simulator = new PriceSimulator();

    // UI 控制元件（下單交易視窗用）
    private TableView<TradeRecord> historyTable = new TableView<>();
    private TableView<Order> activeOrderTable = new TableView<>();
    private ObservableList<TradeRecord> observableRecords = FXCollections.observableArrayList();
    private ObservableList<Order> observableOrders = FXCollections.observableArrayList();
    private Label currentPriceLabel = new Label("當前市價: --");
    private Label currentStockLabel = new Label();
    private Label infoLabel = new Label();
    private Label indicatorLearningLabel;
    private TextArea aiChatArea;
    private TextArea opponentActivityArea;
    private int lastPublishedGameDay = -1;
    private TextField priceField;
    private TextField sharesField = new TextField("1000");
    private LineChart<Number, Number> lineChart;
    private XYChart.Series<Number, Number> priceSeries = new XYChart.Series<>();
    private XYChart.Series<Number, Number> limitUpSeries;
    private XYChart.Series<Number, Number> limitDownSeries;
    private XYChart.Series<Number, Number> yesterdayCloseSeries;
    private XYChart.Series<Number, Number> currentPriceSeries = new XYChart.Series<>();
    private XYChart.Series<Number, Number> ma5Series = new XYChart.Series<>();
    private Label rightPriceTag;

    private HBox backtestControlBar;  // 包含時空選擇與速控的容器
    private DatePicker dateSelector;  // 月曆時空選擇器
    private Button historyNextDayButton;
    private CheckBox historyTestSessionCheckBox;
    private CheckBox ma5Toggle;
    private LocalDate historicalUnifiedMarketDate;
    private LocalDate lastStartedHistoryDate;
    private LocalDate pendingHistoryStartDate;
    private int pendingHistoryStartIndex = -1;
    private String activeHistorySaveName;
    private boolean historyStartSnapshotPending;
    private ComboBox<Integer> realtimeRangeBox;
    private Slider speedSlider;       // 速度控制條
    private Label speedLabel;       // 用於顯示當前模擬速度的標籤
    private final double[] SPEED_STEPS = {  // 速度級距，預設是 10 (1)
        0.0, 0.1, 0.2, 0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9,
        1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0
    };

    // 模擬核心數據
    private int tickCount = 0;
    private int assetRefreshCounter = 0; // 節流計數器：每 10 tick 才重建一次資產頁
    private List<StockData> historyData = new ArrayList<>();
    private int dayIndex = 0;
    private double currentPrice;
    private com.stockbucks.core.simulation.MarketMode marketMode = com.stockbucks.core.simulation.MarketMode.HISTORY;
    private Timeline timeline;
    private static final double BASE_INTERVAL_MS = 1000.0;
    private static final int DEFAULT_REALTIME_RANGE_DAYS = 5;
    private static final int MARKET_MINUTES_PER_DAY = 270;
    private static final int REALTIME_MARKET_SLOT_MINUTES = 300;
    private static final LocalTime MARKET_OPEN_TIME = LocalTime.of(9, 0);
    private static final LocalTime MARKET_CLOSE_TIME = LocalTime.of(13, 30);
    private static final DateTimeFormatter AXIS_TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter AXIS_DATE_FORMAT = DateTimeFormatter.ofPattern("M/d");

    private record TimedPricePoint(LocalDateTime time, double price) {}
    private record GameMission(String title, String description) {}

    //  側邊欄核心元件
    private BorderPane mainLayout;
    private StackPane contentArea;
    private VBox sidebar;
    private boolean isSidebarExpanded = true;
    private Stage stage;

    private DataHub dataHub = new DataHub(); // 初始化 AI 入口
    private RealtimeMarketController realtimeMarketController;
    private final HistoryReplayController historyReplayController = new HistoryReplayController();
    private final MarketAlertEngine alertEngine = new MarketAlertEngine();
    private List<AlertRule> alertRules = new ArrayList<>();
    private final Set<String> triggeredAlertIds = new HashSet<>();
    private PerformanceTracker performanceTracker = new PerformanceTracker();
    private List<TradeNote> tradeNotes = new ArrayList<>();

    // 獨立出來的四個子畫面 Container
    private AiGameView aiGameView;
    private boolean aiGameResultShown;
    private AnalysisToolsView analysisToolsView;
    private AssetView assetViewComponent;
    private OrdersView ordersViewComponent;
    private VBox gameSettingsView;
    private StackPane marketView;
    private BorderPane tradeView;
    private VBox assetView;
    private VBox orderListView;

    // 最愛清單資料結構：Key 是分頁名稱，Value 是該分頁裡的股票列表
    private java.util.LinkedHashMap<String, ObservableList<String>> watchlistData = new java.util.LinkedHashMap<>();
    private TabPane marketTabPane = new TabPane();
    private TextField marketSearchField = new TextField();
    private TextField stockSearchField;
    private static final String REALTIME_MARKET_TAB_NAME = "即時市場";
    private static final int REALTIME_MARKET_VISIBLE_LIMIT = 16;
    private static final Map<String, Double> REALTIME_BASE_WEIGHTS = Map.of(
            "0050", 1_000.0,
            "2330", 900.0
    );
    private final Map<String, Double> realtimeBrowseWeights = new HashMap<>();
    private final Map<String, Long> realtimeBrowseRecency = new HashMap<>();
    private final Map<String, String> realtimeMarketStockNames = new HashMap<>();
    private final Map<String, Integer> realtimeMarketBaseOrder = new HashMap<>();
    private List<String> realtimeMarketStocks = new ArrayList<>();
    private long realtimeBrowseCounter = 0;
    private boolean realtimeMarketLoading = false;

    // 定義選單 Enum
    private enum MenuType {
        GAME_SETTINGS("🎮  遊戲設定", "🎮"),
        MARKET("📈  市場行情", "📈"),
        TRADE("💰  下單交易", "💰"),
        TOOLS("🧰  分析工具", "🧰"),
        ASSET("📇  帳務總覽", "📇"),
        ORDERS("📜  委託清單", "📜"),
        EXIT("🚪 返回主選單", "🚪");

        final String fullText;
        final String icon;
        MenuType(String fullText, String icon) {
            this.fullText = fullText;
            this.icon = icon;
        }
    }

    public void setInitialSaveData(SaveData data) {
        this.initialSaveData = data;
    }

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        Application.setUserAgentStylesheet(new PrimerDark().getUserAgentStylesheet());

        // 1. 初始化資料
        if (initialSaveData != null) {
            this.user = initialSaveData.getUser();
            this.dayIndex = initialSaveData.getDayIndex();
            this.marketMode = initialSaveData.getMarketMode();
            this.entryTime = initialSaveData.getEntryTime();
            this.initialCash = initialSaveData.getInitialCash();
            this.alertRules = new ArrayList<>(initialSaveData.getAlertRules());
            if (initialSaveData.getPerformanceTracker() != null) {
                this.performanceTracker = initialSaveData.getPerformanceTracker();
            }
            this.tradeNotes = new ArrayList<>(initialSaveData.getTradeNotes());
            this.activeHistorySaveName = initialSaveData.getSaveName();
            //讀取存檔：還原自選股分頁與字卡
            if (initialSaveData.getSerializableWatchlist() != null) {
                watchlistData.clear(); // 清空預設值
                java.util.LinkedHashMap<String, ArrayList<String>> loadedWatchlist = initialSaveData.getSerializableWatchlist();
                for (String key : loadedWatchlist.keySet()) {
                    // 將 ArrayList 轉回 JavaFX 專用的 ObservableList
                    watchlistData.put(key, FXCollections.observableArrayList(loadedWatchlist.get(key)));
                }
            }
        } else {
            this.user = new User();
            this.dayIndex = 0;
            this.marketMode = com.stockbucks.core.simulation.MarketMode.HISTORY;
            this.entryTime = SaveData.nowText();
            this.initialCash = this.user.getCash();
        }

        if (this.initialCash <= 0 && this.user != null) {
            this.initialCash = this.user.getCash();
        }

        //如果是全新開局，或是舊存檔完全沒有自選股資料，才初始化預設的「全部最愛」
        if (!watchlistData.containsKey("全部最愛")) {
            watchlistData.put("全部最愛", FXCollections.observableArrayList());
            watchlistData.get("全部最愛").addAll("0050", "2330");
        }

        List<String> globalCalendar = dataHub.loadGlobalCalendar("0050");
        this.tradingEngine = new TradingEngine(globalCalendar);

        if (this.historyData != null) {
            this.historyData.clear(); // 保持乾淨，開局不盲目塞入任何個股歷史
        }

        if (this.user.getTradeHistory() != null) {
            List<TradeRecord> pastRecords = this.user.getTradeHistory();
            for (int i = pastRecords.size() - 1; i >= 0; i--) {
                observableRecords.add(pastRecords.get(i));
            }
        }

        updateInfoLabel();
        realtimeMarketController = new RealtimeMarketController(
                dataHub,
                this::applyRealtimeQuote,
                error -> showNotification("即時報價更新失敗：" + error.getMessage(), "INFO"));

        // 2. 核心架構：外層主佈局
        mainLayout = new BorderPane();
        contentArea = new StackPane();
        contentArea.setPadding(new Insets(15));
        contentArea.setStyle("-fx-background-color: #22272e;");

        // 3. 預先建立好四個子畫面
        initAllViews();

        // 4. 建立側邊欄並裝載到 Left
        sidebar = createSidebar();
        mainLayout.setLeft(sidebar);
        mainLayout.setCenter(contentArea);

        // 預設進入第一個畫面
        switchView(this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM
                ? MenuType.GAME_SETTINGS
                : MenuType.MARKET);

        stage.setScene(new Scene(mainLayout, 900, 500));
        stage.setTitle("StockBucks 模擬交易系統");
        stage.show();
    }

    /**
     * 初始化四大主要功能畫面
     */
    private void initAllViews() {
        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME) {
            dataHub.setMarketMode(com.stockbucks.core.simulation.MarketMode.REALTIME);
        } else if (this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM) {
            dataHub.setMarketMode(com.stockbucks.core.simulation.MarketMode.AI_RANDOM);
        } else {
            dataHub.setMarketMode(com.stockbucks.core.simulation.MarketMode.HISTORY);
        }

        // 【1. 市場行情】
        marketView = new StackPane();
        VBox marketLayout = new VBox(15);
        marketLayout.setPadding(new Insets(10));

        // ===== (A) 頂部搜尋與加入最愛功能列 =====
        HBox marketTopBar = new HBox(10);
        marketTopBar.setAlignment(Pos.CENTER_LEFT);

        marketSearchField.setPromptText("🔍 輸入公司名稱或代碼... (例如: 台積電 或 2330)");
        marketSearchField.setPrefWidth(400);
        marketSearchField.getStyleClass().add(Styles.ROUNDED);

        //建立搜尋推薦選單
        ContextMenu searchPopup = new ContextMenu();
        searchPopup.setStyle("-fx-background-color: #2d333b; -fx-border-color: #444;");

        //監聽打字事件，動態匹配全市場股票
        marketSearchField.textProperty().addListener((observable, oldValue, newValue) -> {
            if (marketSearchDebounce != null) {
                marketSearchDebounce.stop();
            }

            marketSearchDebounce = new Timeline(new KeyFrame(Duration.millis(300), e -> {
                String query = newValue.trim().toLowerCase();
                if (query.isEmpty()) {
                    searchPopup.hide();
                    return;
                }

                searchPopup.getItems().clear();
                List<com.stockbucks.core.stocklive.StockProfile> allStocks = dataHub.fetchAllListedStocks();

                if (allStocks != null) {
                    int limit = 0;
                    for (com.stockbucks.core.stocklive.StockProfile p : allStocks) {
                        String id = p.getStockId();

                        //如果 getStockName() 依然報錯，請記得在這一行改呼叫 p.getCompanyName()
                        String name = p.getStockName();

                        if (id == null || name == null) continue;

                        // 支援同時用「代號」或「中文名稱」進行模糊搜尋
                        if (id.toLowerCase().contains(query) || name.toLowerCase().contains(query)) {
                            MenuItem item = new MenuItem(id + "  " + name);
                            item.setStyle("-fx-text-fill: #adbac7; -fx-font-size: 14px;");

                            // 當選中了某一筆推薦（例如選中 2330 台積電）
                            item.setOnAction(evt -> {
                                //核心修正：將輸入框自動修正成「純代號」，確保加入最愛後的字卡永遠讀得到資料！
                                marketSearchField.setText(id);
                                searchPopup.hide();
                                recordRealtimeBrowse(id, 4.0, false);
                                setPrimaryStock(id, true);
                                refreshWatchlistTabs();
                            });

                            searchPopup.getItems().add(item);
                            limit++;
                            if (limit >= 5) break; // 最多顯示 5 筆
                        }
                    }
                }

                // 展開推薦選單
                if (!searchPopup.getItems().isEmpty()) {
                    if (!searchPopup.isShowing()) {
                        searchPopup.show(marketSearchField, javafx.geometry.Side.BOTTOM, 0, 0);
                    }
                } else {
                    searchPopup.hide();
                }
            }));
            marketSearchDebounce.play();
        });

        // 當輸入框失去焦點，自動隱藏選單
        marketSearchField.focusedProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal) searchPopup.hide();
        });

        Label marketFlowHint = new Label("歷史模式：先選主股票，再進入委託與購買；未開始前字卡只顯示選股狀態。");
        marketFlowHint.setWrapText(true);
        marketFlowHint.setStyle("-fx-text-fill: #8b949e; -fx-font-size: 12px;");
        marketFlowHint.setVisible(this.marketMode == com.stockbucks.core.simulation.MarketMode.HISTORY);
        marketFlowHint.setManaged(this.marketMode == com.stockbucks.core.simulation.MarketMode.HISTORY);

        Button setPrimaryStockBtn = new Button("設為主股票");
        setPrimaryStockBtn.getStyleClass().add(Styles.BUTTON_OUTLINED);

        Button addToFavoriteBtn = new Button("⭐ 加入最愛");
        addToFavoriteBtn.getStyleClass().add(Styles.BUTTON_OUTLINED);

        Button enterTradeBtn = new Button("進入委託與購買");
        enterTradeBtn.getStyleClass().add(Styles.ACCENT);

        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME) {
            marketTopBar.getChildren().addAll(marketSearchField, addToFavoriteBtn);
        } else {
            marketTopBar.getChildren().addAll(marketSearchField, setPrimaryStockBtn, addToFavoriteBtn, enterTradeBtn);
        }

        // ===== (B) 中央多功能分頁系統 (TabPane) =====
        marketTabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE); // 預設不能關閉

        // 重新渲染所有分頁的按鈕
        refreshWatchlistTabs();
        loadRealtimeMarketUniverse();

        setPrimaryStockBtn.setOnAction(e -> {
            String stockInput = marketSearchField.getText().trim();
            if (stockInput.isEmpty()) {
                showWarning("請先輸入或選擇一支股票作為主要歷史模擬標的。");
                return;
            }
            setPrimaryStock(stockInput, true);
            refreshWatchlistTabs();
        });

        enterTradeBtn.setOnAction(e -> {
            if (this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME) {
                loadRealtimeMarketPreview(this.currentSelectedStockId, true);
            } else if (this.marketMode == com.stockbucks.core.simulation.MarketMode.HISTORY) {
                if (this.currentSelectedStockId == null || this.currentSelectedStockId.isBlank()) {
                    showWarning("請先選擇主要股票。");
                    return;
                }
            }
            switchView(MenuType.TRADE);
        });

        // 綁定「加入最愛」的按鈕邏輯
        addToFavoriteBtn.setOnAction(e -> {
            String stockInput = marketSearchField.getText().trim();
            if (stockInput.isEmpty()) {
                showWarning("請輸入公司名稱或代碼！");
                return;
            }

            // 獲取當前使用者切換到哪一個分頁
            Tab currentTab = marketTabPane.getSelectionModel().getSelectedItem();
            if (currentTab == null) return;
            String currentTabName = currentTab.getText();

            // 1. 無論在哪個分頁加，都必須同步放進「全部最愛」
            ObservableList<String> allList = watchlistData.get("全部最愛");
            if (!allList.contains(stockInput)) {
                allList.add(stockInput);
            }

            // 2. 如果目前不是在第一頁，也要放進當前的自訂分頁中
            if (!currentTabName.equals("全部最愛")) {
                ObservableList<String> subList = watchlistData.get(currentTabName);
                if (subList != null && !subList.contains(stockInput)) {
                    subList.add(stockInput);
                }
            }

            marketSearchField.clear();
            refreshWatchlistTabs(); // 刷新 UI 畫面，字卡立刻跳出來
        });

        VBox.setVgrow(marketTabPane, Priority.ALWAYS);
        marketLayout.getChildren().addAll(marketFlowHint, marketTopBar, marketTabPane);
        marketView.getChildren().add(marketLayout);

        // 【2. 下單交易】把原本的主程式畫面完整塞在這裡
        tradeView = new BorderPane();
        tradeView.setPadding(new Insets(10));

        // --- (A) 頂部搜尋與控制列 ---
        HBox topSearchBar = new HBox(15);
        topSearchBar.setAlignment(Pos.CENTER_LEFT);
        topSearchBar.setPadding(new Insets(12));
        topSearchBar.setStyle("-fx-background-color: #1c2128; -fx-border-color: #30363d; -fx-border-radius: 8; -fx-background-radius: 8;");

        // 搜尋輸入框
        if (this.stockSearchField == null) {
            this.stockSearchField = new TextField();
        }
        stockSearchField.setPromptText("🔍 搜尋股票、名稱或代碼...");
        stockSearchField.setPrefWidth(400);
        stockSearchField.getStyleClass().add(Styles.ROUNDED); // 讓邊角變圓

        ContextMenu tradeSearchPopup = new ContextMenu();
        tradeSearchPopup.setStyle("-fx-background-color: #2d333b; -fx-border-color: #444;");
        stockSearchField.textProperty().addListener((observable, oldValue, newValue) -> {
            if (tradeSearchDebounce != null) {
                tradeSearchDebounce.stop();
            }

            tradeSearchDebounce = new Timeline(new KeyFrame(Duration.millis(300), e -> {
                String query = newValue.trim().toLowerCase();
                if (query.isEmpty()) { tradeSearchPopup.hide(); return; }
                tradeSearchPopup.getItems().clear();
                List<com.stockbucks.core.stocklive.StockProfile> allStocks = dataHub.fetchAllListedStocks();
                if (allStocks != null) {
                    int limit = 0;
                    for (com.stockbucks.core.stocklive.StockProfile p : allStocks) {
                        String id = p.getStockId();
                        String name = p.getStockName(); // 若報錯請改 getCompanyName()
                        if (id == null || name == null) continue;
                        if (id.toLowerCase().contains(query) || name.toLowerCase().contains(query)) {
                            MenuItem item = new MenuItem(id + "  " + name);
                            item.setStyle("-fx-text-fill: #adbac7; -fx-font-size: 14px;");
                            item.setOnAction(evt -> {
                                stockSearchField.setText(id); // 自動導正為純代號
                                if (marketSearchField != null) marketSearchField.setText(id); // 同步給自選頁
                                tradeSearchPopup.hide();
                                if (this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM) {
                                    switchAiGameStock(id);
                                    return;
                                }
                                this.currentSelectedStockId = id;
                                if (this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME) {
                                    loadRealtimeMarketPreview(id, true);
                                } else if (this.marketMode == com.stockbucks.core.simulation.MarketMode.HISTORY) {
                                    setPrimaryStock(id, true);
                                } else {
                                    handleStartSimulation(); // 導正後立刻連動更換線圖與啟動模擬！
                                }
                            });
                            tradeSearchPopup.getItems().add(item);
                            if (++limit >= 5) break;
                        }
                    }
                }
                if (!tradeSearchPopup.getItems().isEmpty() && !tradeSearchPopup.isShowing()) {
                    tradeSearchPopup.show(stockSearchField, javafx.geometry.Side.BOTTOM, 0, 0);
                } else if (tradeSearchPopup.getItems().isEmpty()) {
                    tradeSearchPopup.hide();
                }
            }));
            tradeSearchDebounce.play();
        });
        stockSearchField.focusedProperty().addListener((obs, oldVal, newVal) -> { if (!newVal) tradeSearchPopup.hide(); });

        Button startBtn = new Button("開始模擬");
        startBtn.getStyleClass().add(Styles.ACCENT);
        startBtn.setOnAction(e -> handleStartSimulation());

        historyTestSessionCheckBox = new CheckBox("測試檔");
        historyTestSessionCheckBox.setTooltip(new Tooltip("勾選後本次歷史模擬不會建立或更新存檔"));
        historyTestSessionCheckBox.setFocusTraversable(false);
        historyTestSessionCheckBox.setStyle("-fx-text-fill: #8b949e; -fx-font-size: 12px;");

        ma5Toggle = new CheckBox("5日均價");
        ma5Toggle.setTooltip(new Tooltip("顯示前 4 個交易日收盤價與目前價格計算出的 5 日均價"));
        ma5Toggle.setFocusTraversable(false);
        ma5Toggle.setStyle("-fx-text-fill: #f2cc60; -fx-font-size: 12px;");
        ma5Toggle.setOnAction(e -> refreshMa5Overlay());

        historyNextDayButton = new Button("下一天");
        historyNextDayButton.getStyleClass().addAll(Styles.ACCENT, Styles.BUTTON_OUTLINED);
        historyNextDayButton.setVisible(false);
        historyNextDayButton.setManaged(false);
        historyNextDayButton.setOnAction(e -> handleNextHistoryDay());

        realtimeRangeBox = new ComboBox<>(FXCollections.observableArrayList(0, 5, 7));
        realtimeRangeBox.setValue(DEFAULT_REALTIME_RANGE_DAYS);
        realtimeRangeBox.setPrefWidth(125);
        realtimeRangeBox.setTooltip(new Tooltip("當天使用 1 分 K；5 日與 7 日使用 30 分 K"));
        realtimeRangeBox.setCellFactory(list -> new ListCell<Integer>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item + "天");
            }
        });
        realtimeRangeBox.setButtonCell(new ListCell<Integer>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item + "天");
            }
        });
        realtimeRangeBox.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : realtimeRangeText(item));
            }
        });
        realtimeRangeBox.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : realtimeRangeText(item));
            }
        });
        realtimeRangeBox.setOnAction(e -> loadRealtimeMarketPreview(this.currentSelectedStockId, false));

        currentStockLabel.setStyle("-fx-background-color: #2d333b; -fx-border-color: #30363d; -fx-border-radius: 6; -fx-background-radius: 6; -fx-text-fill: #adbac7; -fx-font-size: 13px; -fx-font-weight: bold; -fx-padding: 7 10;");
        updateCurrentStockLabel();

        Button chooseStockBtn = new Button("回股票選擇");
        chooseStockBtn.getStyleClass().add(Styles.BUTTON_OUTLINED);
        chooseStockBtn.setOnAction(e -> switchView(MenuType.MARKET));
        Button gameSettingsBtn = new Button("遊戲設定");
        gameSettingsBtn.getStyleClass().add(Styles.BUTTON_OUTLINED);
        gameSettingsBtn.setOnAction(e -> switchView(MenuType.GAME_SETTINGS));

        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);

        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.HISTORY) {
            topSearchBar.getChildren().addAll(currentStockLabel, startBtn, historyTestSessionCheckBox, historyNextDayButton, chooseStockBtn, topSpacer, currentPriceLabel);
        } else if (this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME) {
            Label rangeLabel = new Label("區間:");
            rangeLabel.setStyle("-fx-text-fill: #8b949e;");
            topSearchBar.getChildren().addAll(stockSearchField, rangeLabel, realtimeRangeBox, ma5Toggle, topSpacer, currentPriceLabel);
        } else if (this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM) {
            topSearchBar.getChildren().addAll(
                    currentStockLabel, historyNextDayButton, gameSettingsBtn, topSpacer, currentPriceLabel);
        } else {
            topSearchBar.getChildren().addAll(stockSearchField, startBtn, topSpacer, currentPriceLabel);
        }

        // --- (B) 中間圖表與交易控制區 ---
        VBox centerArea = new VBox(10);
        lineChart = createPriceChart(100.0, 110.0 ,90.0);
        VBox.setVgrow(lineChart, Priority.ALWAYS);

        indicatorLearningLabel = new Label();
        indicatorLearningLabel.setWrapText(true);
        indicatorLearningLabel.setVisible(false);
        indicatorLearningLabel.setManaged(false);
        indicatorLearningLabel.setStyle("-fx-background-color: #1c2128; -fx-border-color: #f2cc60; -fx-border-width: 0 0 0 3; -fx-text-fill: #adbac7; -fx-padding: 8 12; -fx-font-size: 12px;");

        // 交易控制面板 (放在圖表下方)
        HBox tradeControlPanel = new HBox(15);
        tradeControlPanel.setAlignment(Pos.CENTER_LEFT);
        tradeControlPanel.setPadding(new Insets(10));
        tradeControlPanel.setStyle("-fx-background-color: #2d333b; -fx-background-radius: 8;");

        // 讓原本就有的 currentPriceLabel 變成可以點擊帶入價格
        if (currentPriceLabel != null) {
            currentPriceLabel.setCursor(javafx.scene.Cursor.HAND);
            currentPriceLabel.setOnMouseClicked(event -> {
                if (currentPrice > 0) {
                    priceField.setText(String.format("%.2f", currentPrice));
                    showNotification("💡 已將價格帶入為當前市價：" + String.format("%.2f", currentPrice), "INFO");
                }
            });
        }

        // 價格控制欄位：上下分層按鈕 (左側/右側按鈕各切上下兩半。上：1 Tick / 下：10 Tick)
        priceField = new TextField();
        priceField.setPromptText("限價");
        priceField.setPrefWidth(85);
        priceField.setStyle("-fx-background-color: #22272e; -fx-text-fill: #adbac7; -fx-alignment: CENTER; -fx-font-weight: bold; -fx-border-color: #444c56; -fx-border-radius: 4;");

        // 讓輸入文字在「滑鼠點擊外面/失去焦點」時，自動四捨五入修正為合法 Tick
        priceField.focusedProperty().addListener((observable, oldValue, newValue) -> {
            if (!newValue) { // 代表玩家輸入完點擊其他地方，失去焦點了
                String text = priceField.getText().trim();
                if (text.isEmpty()) return;
                try {
                    double inputPrice = Double.parseDouble(text);
                    if (inputPrice <= 0) return;

                    double tickSize = simulator.getTickChangeSize(inputPrice);

                    double validatedPrice = Math.round(inputPrice / tickSize) * tickSize;

                    double newTickSize = simulator.getTickChangeSize(validatedPrice);
                    if (tickSize != newTickSize) {
                        validatedPrice = Math.round(inputPrice / newTickSize) * newTickSize;
                    }

                    priceField.setText(String.format("%.2f", validatedPrice));
                }
                catch (NumberFormatException ex) {
                    if (currentPrice > 0) {
                        priceField.setText(String.format("%.2f", currentPrice));
                    }
                }
            }
        });

        // 建立價格【減少】的上下複合按鈕 (上: 減1 Tick, 下: 減10 Tick)
        Button btnPriceMinus1 = new Button("◀");
        Button btnPriceMinus10 = new Button("⇇");
        btnPriceMinus1.setStyle("-fx-background-color: #444c56; -fx-text-fill: #adbac7; -fx-cursor: hand; -fx-font-size: 10px; -fx-padding: 2 6;");
        btnPriceMinus10.setStyle("-fx-background-color: #353c45; -fx-text-fill: #8b949e; -fx-cursor: hand; -fx-font-size: 10px; -fx-padding: 2 6;");
        btnPriceMinus1.setPrefWidth(28);
        btnPriceMinus10.setPrefWidth(28);

        btnPriceMinus1.setOnAction(e -> {
            try {
                double currentVal = Double.parseDouble(priceField.getText());
                double tickSize = simulator.getTickChangeSize(currentVal);
                priceField.setText(String.format("%.2f", Math.max(0, currentVal - tickSize)));
            } catch (NumberFormatException ex) { priceField.setText(String.format("%.2f", currentPrice)); }
        });

        btnPriceMinus10.setOnAction(e -> {
            try {
                double currentVal = Double.parseDouble(priceField.getText());
                for (int i = 0; i < 10; i++) {
                    currentVal -= simulator.getTickChangeSize(currentVal);
                }
                priceField.setText(String.format("%.2f", Math.max(0, currentVal)));
            } catch (NumberFormatException ex) { priceField.setText(String.format("%.2f", currentPrice)); }
        });
        VBox priceMinusBox = new VBox(2, btnPriceMinus1, btnPriceMinus10);

        // 建立價格【增加】的上下複合按鈕 (上: 加1 Tick, 下: 加10 Tick)
        Button btnPricePlus1 = new Button("▶");
        Button btnPricePlus10 = new Button("⇉");
        btnPricePlus1.setStyle("-fx-background-color: #444c56; -fx-text-fill: #adbac7; -fx-cursor: hand; -fx-font-size: 10px; -fx-padding: 2 6;");
        btnPricePlus10.setStyle("-fx-background-color: #353c45; -fx-text-fill: #8b949e; -fx-cursor: hand; -fx-font-size: 10px; -fx-padding: 2 6;");
        btnPricePlus1.setPrefWidth(28); btnPricePlus10.setPrefWidth(28);

        btnPricePlus1.setOnAction(e -> {
            try {
                double currentVal = Double.parseDouble(priceField.getText());
                double tickSize = simulator.getTickChangeSize(currentVal);
                priceField.setText(String.format("%.2f", currentVal + tickSize));
            } catch (NumberFormatException ex) { priceField.setText(String.format("%.2f", currentPrice)); }
        });

        btnPricePlus10.setOnAction(e -> {
            try {
                double currentVal = Double.parseDouble(priceField.getText());
                for (int i = 0; i < 10; i++) {
                    currentVal += simulator.getTickChangeSize(currentVal);
                }
                priceField.setText(String.format("%.2f", currentVal));
            } catch (NumberFormatException ex) { priceField.setText(String.format("%.2f", currentPrice)); }
        });
        VBox pricePlusBox = new VBox(2, btnPricePlus1, btnPricePlus10);

        // 打包 ◀ [價格欄] ▶
        HBox priceTickBox = new HBox(3, priceMinusBox, priceField, pricePlusBox);
        priceTickBox.setAlignment(Pos.CENTER_LEFT);

        sharesField.setPrefWidth(80);
        sharesField.setTooltip(new Tooltip("輸入實際股數：1 張 = 1,000 股；300 代表 300 股零股"));
        sharesField.setStyle("-fx-background-color: #22272e; -fx-text-fill: #adbac7; -fx-alignment: CENTER; -fx-border-color: #444c56; -fx-border-radius: 4;");

        // 建立股數【減少】的上下複合按鈕 (上: -1 股, 下: -1000 股)
        Button btnSharesMinus1 = new Button("-1 股");
        Button btnSharesMinus1000 = new Button("-1 張");
        btnSharesMinus1.setStyle("-fx-background-color: #444c56; -fx-text-fill: #adbac7; -fx-cursor: hand; -fx-font-size: 9px; -fx-font-weight: bold; -fx-padding: 2 4;");
        btnSharesMinus1000.setStyle("-fx-background-color: #353c45; -fx-text-fill: #8b949e; -fx-cursor: hand; -fx-font-size: 9px; -fx-font-weight: bold; -fx-padding: 2 4;");
        btnSharesMinus1.setPrefWidth(44); btnSharesMinus1000.setPrefWidth(44);

        btnSharesMinus1.setOnAction(e -> {
            try {
                int currentShares = Integer.parseInt(sharesField.getText().trim());
                int newShares = currentShares - 1;
                sharesField.setText(String.valueOf(Math.max(0, newShares))); // 🎯 低於零變回 0
            } catch (NumberFormatException ex) { sharesField.setText("0"); }
        });

        btnSharesMinus1000.setOnAction(e -> {
            try {
                int currentShares = Integer.parseInt(sharesField.getText().trim());
                int newShares = currentShares - 1000;
                sharesField.setText(String.valueOf(Math.max(0, newShares))); // 🎯 低於零變回 0
            } catch (NumberFormatException ex) { sharesField.setText("0"); }
        });
        VBox sharesMinusBox = new VBox(2, btnSharesMinus1, btnSharesMinus1000);

        // 建立股數【增加】的上下複合按鈕 (上: +1 股, 下: +1000 股)
        Button btnSharesPlus1 = new Button("+1 股");
        Button btnSharesPlus1000 = new Button("+1 張");
        btnSharesPlus1.setStyle("-fx-background-color: #444c56; -fx-text-fill: #adbac7; -fx-cursor: hand; -fx-font-size: 9px; -fx-font-weight: bold; -fx-padding: 2 4;");
        btnSharesPlus1000.setStyle("-fx-background-color: #353c45; -fx-text-fill: #8b949e; -fx-cursor: hand; -fx-font-size: 9px; -fx-font-weight: bold; -fx-padding: 2 4;");
        btnSharesPlus1.setPrefWidth(44); btnSharesPlus1000.setPrefWidth(44);

        btnSharesPlus1.setOnAction(e -> {
            try {
                int currentShares = Integer.parseInt(sharesField.getText().trim());
                int newShares = currentShares + 1;
                sharesField.setText(String.valueOf(Math.max(0, newShares)));
            } catch (NumberFormatException ex) { sharesField.setText("1000"); }
        });

        btnSharesPlus1000.setOnAction(e -> {
            try {
                int currentShares = Integer.parseInt(sharesField.getText().trim());
                int newShares = currentShares + 1000;
                sharesField.setText(String.valueOf(Math.max(0, newShares)));
            } catch (NumberFormatException ex) { sharesField.setText("1000"); }
        });

        VBox sharesPlusBox = new VBox(2, btnSharesPlus1, btnSharesPlus1000);

        // 將 ◀ [股數欄] ▶ 橫向打包成一組物件
        HBox sharesTickBox = new HBox(3, sharesMinusBox, sharesField, sharesPlusBox);
        sharesTickBox.setAlignment(Pos.CENTER_LEFT);

        Button buyBtn = new Button("買入");
        buyBtn.getStyleClass().addAll(Styles.SUCCESS, Styles.BUTTON_OUTLINED);
        buyBtn.setOnAction(e -> handleTrade(true));

        Button sellBtn = new Button("賣出");
        sellBtn.getStyleClass().addAll(Styles.DANGER, Styles.BUTTON_OUTLINED);
        sellBtn.setOnAction(e -> handleTrade(false));

        tradeControlPanel.getChildren().addAll(
            new Label("價格: "), priceTickBox,
            new Label("股數: "), sharesTickBox,
            buyBtn, sellBtn,
            new Separator(javafx.geometry.Orientation.VERTICAL),
            infoLabel
        );

        backtestControlBar = new HBox(15);
        backtestControlBar.setAlignment(Pos.CENTER_LEFT);
        backtestControlBar.setPadding(new Insets(10));
        backtestControlBar.setStyle("-fx-background-color: #22272e; -fx-background-radius: 6px; -fx-border-color: #30363d; -fx-border-width: 1;");

        //時空選擇器
        Label lblDate = new Label("📅 時空選擇:");
        dateSelector = new DatePicker();
        dateSelector.setPrefWidth(150);

        dateSelector.setOnAction(e -> handleHistoryDateSelection(dateSelector.getValue()));

        //速度控制條
        Label lblSpeed = new Label("⚡ 模擬速度:");

        speedSlider = new Slider(0, SPEED_STEPS.length - 1, 10); // 預設為 1x
        speedSlider.setPrefWidth(150);

        speedSlider.setShowTickMarks(true);
        speedSlider.setMajorTickUnit(3);

        speedLabel = new Label("1.0x (一般)");
        speedLabel.setStyle("-fx-text-fill: #adbac7; -fx-font-weight: bold; -fx-min-width: 70;");

        speedSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            int index = newVal.intValue(); // 整數索引
            if (index >= 0 && index < SPEED_STEPS.length) {
                double currentSpeed = SPEED_STEPS[index];

                if (currentSpeed == 0.0) {
                    speedLabel.setText("0x (暫停)");
                }
                else if (currentSpeed == 1.0) {
                    speedLabel.setText("1.0x (一般)");
                }
                else if (currentSpeed < 1.0) {
                    speedLabel.setText(String.format("%.1fx (慢速)", currentSpeed));
                }
                else {
                    speedLabel.setText(String.format("%.0fx (快速)", currentSpeed));
                }

                updateTimelineSpeed(newVal.doubleValue());
            }
        });

        backtestControlBar.getChildren().addAll(lblDate, dateSelector, new Separator(javafx.geometry.Orientation.VERTICAL), lblSpeed, speedSlider, speedLabel);

        //動態顯示核心：根據從 WelcomeUI 傳進來的 marketMode 決定生死
        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.HISTORY) {
            backtestControlBar.setVisible(true);
            backtestControlBar.setManaged(true);
        } else {
            backtestControlBar.setVisible(false);
            backtestControlBar.setManaged(false);
        }

        centerArea.getChildren().addAll(backtestControlBar, lineChart, indicatorLearningLabel, tradeControlPanel);

        // --- (C) 右側 AI 問答區塊 ---
        VBox aiSection = new VBox(15);
        aiSection.setPrefWidth(300);
        aiSection.setPadding(new Insets(0, 0, 0, 15));
        aiSection.setStyle("-fx-border-color: #30363d; -fx-border-width: 0 0 0 1;"); // 左邊界線

        boolean aiGameMode = this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM;
        HBox aiHeader = new HBox(8);
        aiHeader.setAlignment(Pos.CENTER_LEFT);
        Label aiTitle = new Label(aiGameMode ? "遊戲教練" : "AI 投資助理");
        aiTitle.getStyleClass().add(Styles.TITLE_3);

        // 小綠燈/小紅燈動態狀態
        Label aiStatusDot = new Label(aiGameMode ? "本地" : dataHub.isAiReady() ? "● Ready" : "● Offline");
        aiStatusDot.setStyle((aiGameMode || dataHub.isAiReady()) ? "-fx-text-fill: #2da44e; -fx-font-size: 11px;" : "-fx-text-fill: #da3633; -fx-font-size: 11px;");
        aiHeader.getChildren().addAll(aiTitle, aiStatusDot);

        aiChatArea = new TextArea();
        aiChatArea.setEditable(false);
        aiChatArea.setWrapText(true);
        aiChatArea.setPromptText("AI 分析建議將顯示於此...");
        VBox.setVgrow(aiChatArea, Priority.ALWAYS);

        TextField aiInputField = new TextField();
        aiInputField.setPromptText(aiGameMode ? "詢問關卡規則、操作或本回合策略..." : "提出財經問題...");

        Button askBtn = new Button(aiGameMode ? "詢問教練" : "發送");
        askBtn.getStyleClass().add(Styles.ACCENT);
        askBtn.setMaxWidth(Double.MAX_VALUE);
        Runnable sendAiMessageAction = () -> {
            String question = aiInputField.getText().trim();
            if (question.isEmpty()) return;

            // 1. 將玩家問題打印到畫面上，並清空輸入框
            aiChatArea.appendText("【我】: " + question + "\n\n");
            aiInputField.clear();

            if (aiGameMode) {
                aiChatArea.appendText("【遊戲教練】:\n" + aiGameView.answerQuestion(question) + "\n\n");
                aiChatArea.setScrollTop(Double.MAX_VALUE);
                return;
            }

            // 2. 停用輸入元件，避免玩家在 AI 回應前連續轟炸
            aiInputField.setDisable(true);
            askBtn.setDisable(true);
            aiChatArea.appendText("【AI 助理】: ⚡ 正在通靈並調閱當前財務與 K 線數據中...\n");

            double fallbackPrice = (historyData != null && !historyData.isEmpty() && dayIndex < historyData.size())
                    ? historyData.get(dayIndex).getClose()
                    : (this.currentPrice > 0 ? this.currentPrice : 600.0);
            double currentPrice = displayedPriceOr(fallbackPrice);

            final double finalPrice = currentPrice;
            String stockIdFromUi = stockSearchField.getText().trim();
            if (stockIdFromUi.isEmpty() && marketSearchField != null) {
                stockIdFromUi = marketSearchField.getText().trim();
            }
            final String currentStockId = stockIdFromUi.isEmpty() ? "2330" : stockIdFromUi;

            // 4. 開啟多執行緒非同步呼叫，防止 AI 網路延遲導致主畫面 K 線、時脈卡死崩潰
            new Thread(() -> {
                try {
                    // 呼叫新版 DataHub 提供的完整數據對話方法
                    String aiResponse = dataHub.answerQuestion(
                            user,
                            tradingEngine,
                            historyData,
                            currentStockId,
                            finalPrice,
                            question
                    );

                    // 5. 拿到結果後，回到 JavaFX 主執行緒更新 UI
                    Platform.runLater(() -> {
                        // 移除「正在通靈中...」的提示，換成真正的答案
                        String currentText = aiChatArea.getText();
                        if (currentText.contains("【AI 助理】: ⚡ 正在通靈並調閱當前財務與 K 線數據中...")) {
                            currentText = currentText.replace("【AI 助理】: ⚡ 正在通靈並調閱當前財務與 K 線數據中...", "");
                            aiChatArea.setText(currentText);
                        }

                        aiChatArea.appendText("【AI 助理】:\n" + aiResponse + "\n\n");
                        Platform.runLater(() -> aiChatArea.setScrollTop(Double.MAX_VALUE));

                        // 恢復元件可用性
                        aiInputField.setDisable(false);
                        askBtn.setDisable(false);
                        aiInputField.requestFocus();
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        aiChatArea.appendText("【系統錯誤】: ❌ 呼叫 AI 失敗。原因: " + ex.getMessage() + "\n\n");
                        aiInputField.setDisable(false);
                        askBtn.setDisable(false);
                    });
                }
            }).start();
        };

        // 綁定事件：不論點擊按鈕或在輸入框內敲 Enter，皆能完美送出
        askBtn.setOnAction(e -> sendAiMessageAction.run());
        aiInputField.setOnAction(e -> sendAiMessageAction.run());

        if (aiGameMode) {
            opponentActivityArea = new TextArea();
            opponentActivityArea.setEditable(false);
            opponentActivityArea.setWrapText(true);
            opponentActivityArea.setPrefRowCount(6);
            Label opponentTitle = new Label("對手操作紀錄");
            opponentTitle.getStyleClass().add(Styles.TITLE_4);
            Label coachTitle = new Label("AI 教練建議");
            coachTitle.getStyleClass().add(Styles.TITLE_4);
            aiSection.getChildren().addAll(
                    aiHeader, opponentTitle, opponentActivityArea,
                    coachTitle, aiChatArea, aiInputField, askBtn);
        } else {
            aiSection.getChildren().addAll(aiHeader, aiChatArea, aiInputField, askBtn);
        }

        // --- 組合 ---
        tradeView.setTop(topSearchBar);
        tradeView.setCenter(centerArea);
        tradeView.setRight(aiSection);

        // 【3. 帳務總覽】
        assetView = new VBox(20);
        assetView.setPadding(new Insets(20));
        Label assetTitle = new Label("💰 我的帳務資產總覽");
        assetTitle.getStyleClass().add(Styles.TITLE_2);
        // 這邊可以塞資產圓餅圖或是庫存餘額明細表格
        assetView.getChildren().addAll(assetTitle, new Separator());

        ordersViewComponent = new OrdersView(observableRecords, observableOrders);
        orderListView = ordersViewComponent.getRoot();
        historyTable = ordersViewComponent.getHistoryTable();
        activeOrderTable = ordersViewComponent.getActiveOrderTable();

        aiGameView = new AiGameView(
                dataHub,
                stage,
                initialSaveData == null ? null : initialSaveData.getAiGameSession(),
                this::startGeneratedGame);
        gameSettingsView = aiGameView.getRoot();
        analysisToolsView = new AnalysisToolsView(
                dataHub,
                () -> currentSelectedStockId,
                this::analysisVisibleHistory,
                alertRules,
                performanceTracker,
                tradeNotes,
                () -> currentHistoryMarketDate() == null
                        ? LocalDate.now().toString()
                        : currentHistoryMarketDate().toString());
        assetViewComponent = new AssetView(
                () -> user,
                () -> tradingEngine,
                () -> currentSelectedStockId,
                () -> displayedPriceOr(currentPrice),
                stage,
                message -> showNotification(message, "INFO"));
        assetView = assetViewComponent.getRoot();
    }

    private void updateTimelineSpeed(double sliderValue) {
        if (timeline == null || SPEED_STEPS == null) return;

        int index = (int) sliderValue;
        if (index >= 0 && index < SPEED_STEPS.length) {
            double realSpeed = SPEED_STEPS[index];
            if (realSpeed == 0.0) {
                timeline.pause();
                return;
            }
            timeline.setRate(realSpeed);
            if (timeline.getStatus() == Animation.Status.PAUSED) {
                timeline.play();
            }
        }
    }

    private void refreshActiveOrderVisibility() {
        if (ordersViewComponent != null) {
            ordersViewComponent.refreshVisibility();
        }
    }

    private void handleHistoryDateSelection(LocalDate selectedDate) {
        if (selectedDate == null || this.marketMode != com.stockbucks.core.simulation.MarketMode.HISTORY) {
            return;
        }

        if (historyCanResolveStartDate(this.historyData, selectedDate)) {
            int foundIndex = findHistoryStartIndex(this.historyData, selectedDate);
            if (foundIndex >= 0) {
                String resolvedDate = normalizedHistoryDate(this.historyData.get(foundIndex));
                this.dayIndex = finalIndexUpdate(foundIndex, resolvedDate);
                setDateSelectorValueSilently(parseDate(resolvedDate));
                showNotification("已定位到可用開盤日：" + resolvedDate, "INFO");
                return;
            }
        }

        currentPriceLabel.setText("正在調閱歷史資料...");
        final String currentStockId = this.currentSelectedStockId;
        final LocalDate fromDate = selectedDate.minusDays(30);
        final LocalDate toDate = LocalDate.now();

        new Thread(() -> {
            try {
                List<StockData> loadedData = dataHub.loadSimulationHistory(currentStockId, fromDate, toDate, null);
                int foundIndex = findHistoryStartIndex(loadedData, selectedDate);
                Platform.runLater(() -> {
                    if (!currentStockId.equals(this.currentSelectedStockId)) {
                        return;
                    }
                    if (loadedData != null && !loadedData.isEmpty()) {
                        this.historyData = loadedData;
                    }
                    if (this.historyData != null && !this.historyData.isEmpty() && foundIndex >= 0) {
                        String resolvedDate = normalizedHistoryDate(this.historyData.get(foundIndex));
                        this.dayIndex = finalIndexUpdate(foundIndex, resolvedDate);
                        setDateSelectorValueSilently(parseDate(resolvedDate));
                        if (!resolvedDate.equals(selectedDate.toString())) {
                            showNotification("選取日非開盤日，已改用 " + resolvedDate, "INFO");
                        }
                    } else {
                        showWarning("DataHub 查無可用開盤資料：" + selectedDate);
                        resetDatePickerToValid();
                    }
                });
            } catch (RuntimeException ex) {
                Platform.runLater(() -> showWarning("連線至 DataHub 獲取歷史資料失敗！"));
            }
        }).start();
    }

    private int findHistoryStartIndex(List<StockData> rows, LocalDate targetDate) {
        return historyReplayController.findStartIndex(rows, targetDate);
    }

    private boolean historyCanResolveStartDate(List<StockData> rows, LocalDate targetDate) {
        return historyReplayController.canResolve(rows, targetDate);
    }

    private LocalDate parseHistoryDate(StockData data) {
        return historyReplayController.dateOf(data);
    }

    private LocalDate parseDate(String value) {
        return historyReplayController.parseDate(value);
    }

    private String normalizedHistoryDate(StockData data) {
        return historyReplayController.normalizedDate(data);
    }

    private LocalDate currentHistoryMarketDate() {
        if (historicalUnifiedMarketDate != null) {
            return historicalUnifiedMarketDate;
        }
        if (historyData != null && !historyData.isEmpty() && dayIndex >= 0 && dayIndex < historyData.size()) {
            return parseHistoryDate(historyData.get(dayIndex));
        }
        return lastStartedHistoryDate;
    }

    private void syncOrderPriceField(double price, boolean force) {
        if (priceField == null || price <= 0) {
            return;
        }
        if (force || !priceField.isFocused()) {
            priceField.setText(String.format("%.2f", price));
        }
    }

    private double displayedPriceOr(double fallback) {
        if (currentPriceLabel == null || currentPriceLabel.getText() == null) {
            return fallback;
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(?:即時市價|當前市價|近期收盤價)\\s*:\\s*([-+]?\\d+(?:\\.\\d+)?)")
                .matcher(currentPriceLabel.getText());
        if (!matcher.find()) {
            return fallback;
        }
        try {
            return Double.parseDouble(matcher.group(1));
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    private double openingReferencePrice(StockData data) {
        if (data == null) {
            return currentPrice > 0 ? currentPrice : 0.0;
        }
        if (data.getOpen() > 0) {
            return data.getOpen();
        }
        return data.getClose();
    }

    private void applyHistoryDayPreview(int targetIndex, String targetDateStr) {
        if (historyData == null || historyData.isEmpty() || targetIndex < 0 || targetIndex >= historyData.size()) {
            return;
        }

        StockData selectedDayData = historyData.get(targetIndex);
        LocalDate marketDate = parseDate(targetDateStr);
        if (marketDate != null) {
            this.historicalUnifiedMarketDate = marketDate;
        }

        currentPrice = openingReferencePrice(selectedDayData);
        syncOrderPriceField(currentPrice, true);
        if (currentPriceLabel != null) {
            currentPriceLabel.setText(String.format("日期: %s | 等待開盤 | 參考開盤價: %.2f", targetDateStr, currentPrice));
        }
        if (infoLabel != null) {
            infoLabel.setText(String.format("歷史模式 | 開盤預估: %.2f", currentPrice));
        }
    }

    private void setDateSelectorValueSilently(LocalDate value) {
        if (dateSelector == null || value == null || value.equals(dateSelector.getValue())) {
            return;
        }
        dateSelector.setOnAction(null);
        dateSelector.setValue(value);
        dateSelector.setOnAction(e -> handleHistoryDateSelection(dateSelector.getValue()));
    }

    private void setHistoryNextDayVisible(boolean visible) {
        if (historyNextDayButton == null) {
            return;
        }
        historyNextDayButton.setVisible(visible);
        historyNextDayButton.setManaged(visible);
    }

    private void handleNextHistoryDay() {
        if (this.marketMode != com.stockbucks.core.simulation.MarketMode.HISTORY
                && this.marketMode != com.stockbucks.core.simulation.MarketMode.AI_RANDOM) {
            return;
        }
        if (historyData == null || historyData.isEmpty()) {
            showWarning("請先選擇股票與日期並開始歷史模擬。");
            return;
        }
        if (dayIndex + 1 >= historyData.size()) {
            if (this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM) {
                showAiGameResult();
                return;
            }
            showWarning("已經沒有下一個可用交易日。");
            return;
        }
        if (timeline != null) {
            timeline.stop();
        }
        if (tradingEngine != null) {
            tradingEngine.marketCloseCleanup();
        }
        dayIndex++;
        tickCount = 0;
        StockData nextDay = historyData.get(dayIndex);
        LocalDate nextDate = parseHistoryDate(nextDay);
        if (nextDate != null) {
            this.historicalUnifiedMarketDate = nextDate;
            setDateSelectorValueSilently(nextDate);
        }
        refreshHistoryAndSettlementUI();
        refreshActiveOrderVisibility();
        startHistorySimulation();
    }

    private void loadRealtimeMarketPreview(String stockId, boolean switchToTradeView) {
        if (this.marketMode != com.stockbucks.core.simulation.MarketMode.REALTIME) {
            return;
        }
        String normalizedStockId = stockId == null || stockId.isBlank() ? this.currentSelectedStockId : stockId.trim();
        setPrimaryStock(normalizedStockId, false);
        if (switchToTradeView) {
            switchView(MenuType.TRADE);
        }
        currentPriceLabel.setText("正在載入近期行情...");
        final int rangeDays = getRealtimeRangeDays();
        new Thread(() -> {
            try {
                StockQuote quote = dataHub.fetchStockQuote(normalizedStockId);
                List<StockData> recentHistory = dataHub.fetchStockHistory(
                        normalizedStockId,
                        LocalDate.now().minusDays(Math.max(10, rangeDays * 3L)),
                        LocalDate.now()
                );
                List<IntradayBar> intradayBars;
                try {
                    intradayBars = dataHub.fetchBestIntradayBars(
                            normalizedStockId, rangeDays == 0 ? "1m" : "30m");
                } catch (RuntimeException intradayError) {
                    intradayBars = List.of();
                }
                List<IntradayBar> finalIntradayBars = intradayBars;
                Platform.runLater(() -> renderRealtimeMarketPreview(normalizedStockId, quote, recentHistory, finalIntradayBars, rangeDays));
            } catch (RuntimeException ex) {
                Platform.runLater(() -> currentPriceLabel.setText("即時行情載入失敗"));
            }
        }).start();
    }

    private int getRealtimeRangeDays() {
        if (realtimeRangeBox == null || realtimeRangeBox.getValue() == null) {
            return DEFAULT_REALTIME_RANGE_DAYS;
        }
        return realtimeRangeBox.getValue();
    }

    private String realtimeRangeText(int rangeDays) {
        return rangeDays == 0 ? "當天（1 分 K）" : rangeDays + " 日";
    }

    private void renderRealtimeMarketPreview(String stockId, StockQuote quote, List<StockData> recentHistory, List<IntradayBar> intradayBars, int rangeDays) {
        if (quote != null && quote.getLastPrice() > 0) {
            currentPrice = quote.getLastPrice();
            updateRealtimeQuoteLabel(quote);
            syncOrderPriceField(currentPrice, true);
        } else if (recentHistory != null && !recentHistory.isEmpty()) {
            currentPrice = recentHistory.get(recentHistory.size() - 1).getClose();
            currentPriceLabel.setText(String.format("近期收盤價: %.2f", currentPrice));
            syncOrderPriceField(currentPrice, true);
        } else {
            currentPriceLabel.setText("當前市價: --");
        }

        if (priceSeries == null || lineChart == null) {
            return;
        }

        priceSeries.getData().clear();
        if (limitUpSeries != null) limitUpSeries.getData().clear();
        if (limitDownSeries != null) limitDownSeries.getData().clear();
        if (yesterdayCloseSeries != null) yesterdayCloseSeries.getData().clear();
        if (currentPriceSeries != null) currentPriceSeries.getData().clear();

        List<LocalDate> marketDates = selectRealtimeMarketDates(recentHistory, intradayBars, quote, rangeDays);
        this.realtimeChartDates = new ArrayList<>(marketDates);
        this.realtimeChartHistory = recentHistory == null ? new ArrayList<>() : new ArrayList<>(recentHistory);
        startRealtimeQuoteUpdates(stockId);
        List<TimedPricePoint> points = buildRealtimeTimelinePoints(
                marketDates, recentHistory, intradayBars, quote, rangeDays == 0 ? 5 : 30);
        if (points.isEmpty()) {
            updateInfoLabel();
            return;
        }

        double min = points.stream().mapToDouble(TimedPricePoint::price).min().orElse(currentPrice);
        double max = points.stream().mapToDouble(TimedPricePoint::price).max().orElse(currentPrice);
        double padding = Math.max(1.0, (max - min) * 0.15);
        NumberAxis xAxis = (NumberAxis) lineChart.getXAxis();
        NumberAxis yAxis = (NumberAxis) lineChart.getYAxis();
        xAxis.setAutoRanging(false);
        xAxis.setLowerBound(0);
        xAxis.setUpperBound(Math.max(REALTIME_MARKET_SLOT_MINUTES, realtimeUpperBound(points, marketDates)));
        xAxis.setTickUnit(rangeDays == 0 ? 15 : 60);
        xAxis.setLabel("日期 / 時間");
        applyRealtimeTimeAxisFormatter(xAxis, marketDates, rangeDays == 0);
        yAxis.setLowerBound(min - padding);
        yAxis.setUpperBound(max + padding);
        yAxis.setTickUnit(Math.max(0.1, (max - min + padding * 2) / 8.0));

        Map<LocalDate, Integer> dateIndex = realtimeDateIndex(marketDates);
        for (TimedPricePoint point : points) {
            double x = realtimeX(point.time(), dateIndex);
            if (x >= 0) {
                priceSeries.getData().add(new XYChart.Data<>(x, point.price()));
            }
        }
        if (priceSeries.getNode() != null) {
            priceSeries.getNode().setStyle("-fx-stroke: #58a6ff; -fx-stroke-width: 2px;");
        }
        refreshMa5Overlay();
        updateInfoLabel();
    }

    private void applyRealtimeTimeAxisFormatter(NumberAxis xAxis,
                                                List<LocalDate> marketDates,
                                                boolean intradayDetail) {
        xAxis.setTickLabelFormatter(new StringConverter<Number>() {
            @Override
            public String toString(Number value) {
                int raw = (int) Math.round(value.doubleValue());
                if (raw < 0) {
                    return "";
                }
                int dayIndex = raw / REALTIME_MARKET_SLOT_MINUTES;
                int minuteOffset = raw % REALTIME_MARKET_SLOT_MINUTES;
                if (dayIndex < 0 || dayIndex >= marketDates.size() || minuteOffset > MARKET_MINUTES_PER_DAY) {
                    return "";
                }
                if (minuteOffset == 0) {
                    return marketDates.get(dayIndex).format(AXIS_DATE_FORMAT) + " 09:00";
                }
                if (intradayDetail && minuteOffset % 15 == 0) {
                    return MARKET_OPEN_TIME.plusMinutes(minuteOffset).format(AXIS_TIME_FORMAT);
                }
                if (minuteOffset % 60 == 0) {
                    return MARKET_OPEN_TIME.plusMinutes(minuteOffset).format(AXIS_TIME_FORMAT);
                }
                if (minuteOffset == MARKET_MINUTES_PER_DAY) {
                    return MARKET_CLOSE_TIME.format(AXIS_TIME_FORMAT);
                }
                return "";
            }

            @Override
            public Number fromString(String string) {
                return 0;
            }
        });
    }

    private List<LocalDate> selectRealtimeMarketDates(List<StockData> recentHistory,
                                                       List<IntradayBar> intradayBars,
                                                       StockQuote quote,
                                                       int rangeDays) {
        List<LocalDate> dates = new ArrayList<>();
        if (recentHistory != null) {
            for (StockData row : recentHistory) {
                LocalDate date = parseHistoryDate(row);
                if (date != null && !dates.contains(date)) {
                    dates.add(date);
                }
            }
        }
        if (intradayBars != null) {
            for (IntradayBar bar : intradayBars) {
                LocalDate date = bar == null || bar.getTime() == null ? null : bar.getTime().toLocalDate();
                if (date != null && !dates.contains(date)) {
                    dates.add(date);
                }
            }
        }
        if (quote != null && quote.getFetchedAt() != null && quote.getLastPrice() > 0) {
            LocalDate quoteDate = quote.getFetchedAt().toLocalDate();
            if (!dates.contains(quoteDate)) {
                dates.add(quoteDate);
            }
        }

        dates.sort(Comparator.naturalOrder());
        int safeRange = Math.max(1, rangeDays);
        if (dates.size() > safeRange) {
            dates = new ArrayList<>(dates.subList(dates.size() - safeRange, dates.size()));
        }
        return dates;
    }

    private List<TimedPricePoint> buildRealtimeTimelinePoints(List<LocalDate> marketDates,
                                                              List<StockData> recentHistory,
                                                              List<IntradayBar> intradayBars,
                                                              StockQuote quote,
                                                              int fallbackIntervalMinutes) {
        if (marketDates == null || marketDates.isEmpty()) {
            return List.of();
        }

        Map<LocalDate, StockData> dailyByDate = new HashMap<>();
        if (recentHistory != null) {
            for (StockData row : recentHistory) {
                LocalDate date = parseHistoryDate(row);
                if (date != null) {
                    dailyByDate.put(date, row);
                }
            }
        }

        Map<LocalDate, List<IntradayBar>> intradayByDate = new HashMap<>();
        if (intradayBars != null) {
            for (IntradayBar bar : intradayBars) {
                if (bar == null || bar.getTime() == null || bar.getClose() <= 0) {
                    continue;
                }
                LocalDate date = bar.getTime().toLocalDate();
                if (marketDates.contains(date)) {
                    intradayByDate.computeIfAbsent(date, key -> new ArrayList<>()).add(bar);
                }
            }
        }

        List<TimedPricePoint> points = new ArrayList<>();
        for (LocalDate date : marketDates) {
            List<IntradayBar> bars = intradayByDate.get(date);
            if (bars != null && !bars.isEmpty()) {
                bars.stream()
                        .sorted(Comparator.comparing(IntradayBar::getTime))
                        .filter(bar -> isWithinMarketTime(bar.getTime().toLocalTime()))
                        .forEach(bar -> points.add(new TimedPricePoint(bar.getTime(), bar.getClose())));
            } else {
                StockData row = dailyByDate.get(date);
                if (row == null && marketDates.size() == 1
                        && recentHistory != null && !recentHistory.isEmpty()) {
                    row = recentHistory.get(recentHistory.size() - 1);
                }
                if (row != null) {
                    addSyntheticDailyPoints(
                            points, date, row, realtimeVisibleEndTime(date, quote), fallbackIntervalMinutes);
                }
            }
        }

        if (quote != null && quote.getLastPrice() > 0 && quote.getFetchedAt() != null
                && marketDates.contains(quote.getFetchedAt().toLocalDate())) {
            points.add(new TimedPricePoint(clampToMarketTime(quote.getFetchedAt()), quote.getLastPrice()));
        }

        points.sort(Comparator.comparing(TimedPricePoint::time));
        return points;
    }

    private void addSyntheticDailyPoints(List<TimedPricePoint> points,
                                         LocalDate date,
                                         StockData row,
                                         LocalTime visibleEndTime,
                                         int intervalMinutes) {
        int visibleMinutes = (int) java.time.Duration.between(MARKET_OPEN_TIME, visibleEndTime).toMinutes();
        visibleMinutes = Math.max(0, Math.min(MARKET_MINUTES_PER_DAY, visibleMinutes));
        int safeInterval = Math.max(1, intervalMinutes);
        for (int minute = 0; minute <= visibleMinutes; minute += safeInterval) {
            double price = syntheticPriceAtMinute(row, minute);
            if (price > 0) {
                points.add(new TimedPricePoint(date.atTime(MARKET_OPEN_TIME.plusMinutes(minute)), price));
            }
        }
    }

    private double syntheticPriceAtMinute(StockData row, int minute) {
        double open = row.getOpen() > 0 ? row.getOpen() : row.getClose();
        double close = row.getClose() > 0 ? row.getClose() : open;
        double high = row.getHigh() > 0 ? row.getHigh() : Math.max(open, close);
        double low = row.getLow() > 0 ? row.getLow() : Math.min(open, close);
        boolean upDay = close >= open;
        int[] anchorMinutes = {0, 60, 150, MARKET_MINUTES_PER_DAY};
        double[] anchorPrices = upDay
                ? new double[] {open, low, high, close}
                : new double[] {open, high, low, close};
        int clampedMinute = Math.max(0, Math.min(MARKET_MINUTES_PER_DAY, minute));
        for (int i = 1; i < anchorMinutes.length; i++) {
            if (clampedMinute <= anchorMinutes[i]) {
                int span = anchorMinutes[i] - anchorMinutes[i - 1];
                double ratio = span == 0 ? 0 : (double) (clampedMinute - anchorMinutes[i - 1]) / span;
                return anchorPrices[i - 1] + (anchorPrices[i] - anchorPrices[i - 1]) * ratio;
            }
        }
        return close;
    }

    private LocalTime realtimeVisibleEndTime(LocalDate date, StockQuote quote) {
        if (quote == null || quote.getFetchedAt() == null || !date.equals(quote.getFetchedAt().toLocalDate())) {
            return MARKET_CLOSE_TIME;
        }
        return clampToMarketTime(quote.getFetchedAt()).toLocalTime();
    }

    private LocalDateTime clampToMarketTime(LocalDateTime time) {
        if (time == null) {
            return LocalDateTime.now();
        }
        LocalTime localTime = time.toLocalTime();
        if (localTime.isBefore(MARKET_OPEN_TIME)) {
            return time.toLocalDate().atTime(MARKET_OPEN_TIME);
        }
        if (localTime.isAfter(MARKET_CLOSE_TIME)) {
            return time.toLocalDate().atTime(MARKET_CLOSE_TIME);
        }
        return time;
    }

    private boolean isWithinMarketTime(LocalTime time) {
        return time != null && !time.isBefore(MARKET_OPEN_TIME) && !time.isAfter(MARKET_CLOSE_TIME);
    }

    private Map<LocalDate, Integer> realtimeDateIndex(List<LocalDate> marketDates) {
        Map<LocalDate, Integer> index = new HashMap<>();
        for (int i = 0; i < marketDates.size(); i++) {
            index.put(marketDates.get(i), i);
        }
        return index;
    }

    private double realtimeX(LocalDateTime time, Map<LocalDate, Integer> dateIndex) {
        if (time == null || dateIndex == null) {
            return -1;
        }
        Integer dayIndex = dateIndex.get(time.toLocalDate());
        if (dayIndex == null) {
            return -1;
        }
        LocalTime localTime = clampToMarketTime(time).toLocalTime();
        double minuteOffset = java.time.Duration.between(MARKET_OPEN_TIME, localTime).toSeconds() / 60.0;
        minuteOffset = Math.max(0, Math.min(MARKET_MINUTES_PER_DAY, minuteOffset));
        return dayIndex * REALTIME_MARKET_SLOT_MINUTES + minuteOffset;
    }

    private double realtimeUpperBound(List<TimedPricePoint> points, List<LocalDate> marketDates) {
        if (points == null || points.isEmpty() || marketDates == null || marketDates.isEmpty()) {
            return REALTIME_MARKET_SLOT_MINUTES;
        }
        Map<LocalDate, Integer> dateIndex = realtimeDateIndex(marketDates);
        double maxPoint = points.stream().mapToDouble(point -> realtimeX(point.time(), dateIndex)).max().orElse(0);
        double lastTradingClose = (marketDates.size() - 1) * REALTIME_MARKET_SLOT_MINUTES + MARKET_MINUTES_PER_DAY;
        return Math.max(maxPoint, lastTradingClose);
    }

    private void refreshMa5Overlay() {
        boolean enabled = this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME
                && ma5Toggle != null
                && ma5Toggle.isSelected();
        if (!enabled || lineChart == null || ma5Series == null) {
            if (lineChart != null && ma5Series != null) {
                lineChart.getData().remove(ma5Series);
                ma5Series.getData().clear();
            }
            setIndicatorLearningText(null);
            return;
        }

        if (!lineChart.getData().contains(ma5Series)) {
            lineChart.getData().add(ma5Series);
        }
        ma5Series.getData().clear();

        double latestMa5 = Double.NaN;
        for (int i = 0; i < realtimeChartDates.size(); i++) {
            LocalDate date = realtimeChartDates.get(i);
            boolean useLivePrice = i == realtimeChartDates.size() - 1;
            double ma5 = realtimeMa5ForDate(date, useLivePrice);
            if (!Double.isFinite(ma5)) {
                continue;
            }
            double startX = i * REALTIME_MARKET_SLOT_MINUTES;
            ma5Series.getData().add(new XYChart.Data<>(startX, ma5));
            ma5Series.getData().add(new XYChart.Data<>(startX + MARKET_MINUTES_PER_DAY, ma5));
            latestMa5 = ma5;
        }

        if (Double.isFinite(latestMa5)) {
            double differenceRate = latestMa5 == 0 ? 0 : (currentPrice - latestMa5) / latestMa5 * 100.0;
            String position = differenceRate >= 0 ? "上方" : "下方";
            setIndicatorLearningText(String.format(
                    "5日均價 %.2f｜目前價格位於均價%s %.2f%%。均價用來觀察短期成本與趨勢，不代表保證上漲或下跌。",
                    latestMa5,
                    position,
                    Math.abs(differenceRate)
            ));
        } else {
            setIndicatorLearningText("5日均價需要至少前 4 個完整交易日，加上目前即時價格才能計算。");
        }

        Platform.runLater(() -> {
            if (ma5Series.getNode() != null) {
                ma5Series.getNode().setStyle("-fx-stroke: #f2cc60; -fx-stroke-width: 2px;");
            }
        });
    }

    private double realtimeMa5ForDate(LocalDate targetDate, boolean useLivePrice) {
        if (targetDate == null) {
            return Double.NaN;
        }
        List<StockData> sortedRows = realtimeChartHistory.stream()
                .filter(row -> parseHistoryDate(row) != null && row.getClose() > 0)
                .sorted(Comparator.comparing(this::parseHistoryDate))
                .toList();
        List<Double> completedCloses = new ArrayList<>();
        for (StockData row : sortedRows) {
            LocalDate rowDate = parseHistoryDate(row);
            boolean eligible = useLivePrice ? rowDate.isBefore(targetDate) : !rowDate.isAfter(targetDate);
            if (eligible) {
                completedCloses.add(row.getClose());
            }
        }

        int requiredCompletedDays = useLivePrice ? 4 : 5;
        if (completedCloses.size() < requiredCompletedDays || (useLivePrice && currentPrice <= 0)) {
            return Double.NaN;
        }
        double sum = 0;
        for (int i = completedCloses.size() - requiredCompletedDays; i < completedCloses.size(); i++) {
            sum += completedCloses.get(i);
        }
        if (useLivePrice) {
            sum += currentPrice;
            return sum / 5.0;
        }
        return sum / requiredCompletedDays;
    }

    private void setIndicatorLearningText(String text) {
        if (indicatorLearningLabel == null) {
            return;
        }
        boolean visible = text != null && !text.isBlank();
        indicatorLearningLabel.setText(visible ? text : "");
        indicatorLearningLabel.setVisible(visible);
        indicatorLearningLabel.setManaged(visible);
    }

    private void startRealtimeQuoteUpdates(String stockId) {
        if (this.marketMode != com.stockbucks.core.simulation.MarketMode.REALTIME
                || stockId == null
                || stockId.isBlank()) {
            return;
        }
        realtimeMarketController.start(stockId);
    }

    private void stopRealtimeQuoteUpdates() {
        if (realtimeMarketController != null) {
            realtimeMarketController.stop();
        }
    }

    private void updateRealtimeQuoteLabel(StockQuote quote) {
        if (quote == null || quote.getLastPrice() <= 0 || currentPriceLabel == null) {
            return;
        }
        LocalDateTime fetchedAt = quote.getFetchedAt() == null ? LocalDateTime.now() : quote.getFetchedAt();
        currentPriceLabel.setText(String.format(
                "即時市價: %.2f | %s | %s | 來源: %s",
                quote.getLastPrice(),
                fetchedAt.format(DateTimeFormatter.ofPattern("MM/dd HH:mm:ss")),
                realtimeMarketController == null ? "" : realtimeMarketController.marketStatusText(),
                quote.getProvider().isBlank() ? "未知" : quote.getProvider()
        ));
    }

    private void applyRealtimeQuote(StockQuote quote) {
        if (quote == null
                || !quote.getStockId().equals(currentSelectedStockId)
                || quote.getLastPrice() <= 0) {
            return;
        }
        currentPrice = quote.getLastPrice();
        updateRealtimeQuoteLabel(quote);
        syncOrderPriceField(currentPrice, false);
        appendRealtimeQuotePoint(quote);
        evaluateMarketAlerts(quote, realtimeChartHistory);
        updateInfoLabel();
    }

    private void evaluateMarketAlerts(StockQuote quote, List<StockData> history) {
        List<AlertEvent> events = alertEngine.evaluate(quote, history, alertRules);
        Set<String> currentlyTriggered = new HashSet<>();
        for (AlertEvent event : events) {
            currentlyTriggered.add(event.ruleId());
            if (triggeredAlertIds.add(event.ruleId())) {
                showNotification("🔔 " + event.message(), "INFO");
            }
        }
        triggeredAlertIds.retainAll(currentlyTriggered);
    }

    private void recordHistoricalPerformance(StockData marketDay) {
        if (marketDay == null || user == null) {
            return;
        }
        LocalDate date = parseHistoryDate(marketDay);
        double equity = marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM
                ? gameNetLiquidationValue()
                : user.getNetLiquidationValue(currentSelectedStockId, marketDay.getClose());
        performanceTracker.record(date, equity, marketDay.getClose());
        List<StockData> visibleHistory = historyData == null
                ? List.of()
                : historyData.subList(0, Math.min(dayIndex + 1, historyData.size()));
        evaluateMarketAlerts(StockQuote.fromStockData(marketDay, "history-replay"), visibleHistory);
    }

    private void appendRealtimeQuotePoint(StockQuote quote) {
        if (quote == null || quote.getFetchedAt() == null || priceSeries == null || lineChart == null) {
            return;
        }
        LocalDate quoteDate = quote.getFetchedAt().toLocalDate();
        if (!realtimeChartDates.contains(quoteDate)) {
            loadRealtimeMarketPreview(quote.getStockId(), false);
            return;
        }

        NumberAxis xAxis = (NumberAxis) lineChart.getXAxis();
        NumberAxis yAxis = (NumberAxis) lineChart.getYAxis();
        double x = realtimeX(quote.getFetchedAt(), realtimeDateIndex(realtimeChartDates));
        if (x < 0) {
            return;
        }
        priceSeries.getData().add(new XYChart.Data<>(x, quote.getLastPrice()));
        if (x > xAxis.getUpperBound()) {
            xAxis.setUpperBound(x);
        }

        double pricePadding = Math.max(1.0, quote.getLastPrice() * 0.01);
        if (quote.getLastPrice() < yAxis.getLowerBound()) {
            yAxis.setLowerBound(quote.getLastPrice() - pricePadding);
        }
        if (quote.getLastPrice() > yAxis.getUpperBound()) {
            yAxis.setUpperBound(quote.getLastPrice() + pricePadding);
        }

        if (currentPriceSeries != null) {
            currentPriceSeries.getData().clear();
            currentPriceSeries.getData().add(new XYChart.Data<>(xAxis.getLowerBound(), quote.getLastPrice()));
            currentPriceSeries.getData().add(new XYChart.Data<>(xAxis.getUpperBound(), quote.getLastPrice()));
            if (currentPriceSeries.getNode() != null) {
                currentPriceSeries.getNode().setStyle("-fx-stroke: #388bfd; -fx-stroke-dash-array: 4 4; -fx-stroke-width: 1.5px;");
            }
        }
        refreshMa5Overlay();
    }

    private void applyTickAxisFormatter(NumberAxis xAxis) {
        xAxis.setLabel("交易時間");
        xAxis.setTickLabelFormatter(new StringConverter<Number>() {
            @Override
            public String toString(Number value) {
                int minuteOffset = Math.max(0, Math.min(MARKET_MINUTES_PER_DAY, value.intValue()));
                return MARKET_OPEN_TIME.plusMinutes(minuteOffset).format(DateTimeFormatter.ofPattern("HH:mm"));
            }

            @Override
            public Number fromString(String string) {
                try {
                    return Integer.parseInt(string);
                } catch (RuntimeException ex) {
                    return 0;
                }
            }
        });
    }

    // 輔助方法 A：極速同步更新 UI 指針
    private int finalIndexUpdate(int foundIndex, String targetDateStr) {
        if (timeline != null) timeline.stop();
        this.pendingHistoryStartIndex = foundIndex;
        this.pendingHistoryStartDate = parseDate(targetDateStr);
        applyHistoryDayPreview(foundIndex, targetDateStr);
        if (priceSeries != null) {
            priceSeries.getData().clear();
        }
        tickCount = 0;
        refreshWatchlistTabs();
        updateInfoLabel();
        return foundIndex;
    }

    // 輔助方法 B：失敗時自動回彈日曆
    private void resetDatePickerToValid() {
        if (this.historyData != null && dayIndex < this.historyData.size()) {
            try {
                String currentDateStr = this.historyData.get(dayIndex).getDate().replace("/", "-");
                dateSelector.setValue(java.time.LocalDate.parse(currentDateStr));
            } catch (Exception ex) {}
        }
    }

    /**
     *  伸縮側邊欄
     */
    private VBox createSidebar() {
        VBox box = new VBox(10);
        box.setPadding(new Insets(15, 10, 15, 10));
        box.setPrefWidth(220); // 初始展開寬度
        box.setStyle("-fx-background-color: #1c2128; -fx-border-color: #30363d; -fx-border-width: 0 1 0 0;");

        // 頂部漢堡縮放按鈕
        Button toggleBtn = new Button();
        toggleBtn.getStyleClass().addAll(Styles.BUTTON_CIRCLE, Styles.FLAT);
        javafx.scene.shape.SVGPath hamburgerIcon = new javafx.scene.shape.SVGPath();

        hamburgerIcon.setContent("M3 5h18M3 12h18M3 19h18");
        hamburgerIcon.setStroke(javafx.scene.paint.Color.web("#adbac7"));
        hamburgerIcon.setStrokeWidth(2);
        hamburgerIcon.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);

        toggleBtn.setGraphic(hamburgerIcon);

        List<MenuType> visibleMenus = new ArrayList<>();
        for (MenuType menu : MenuType.values()) {
            if (menu == MenuType.GAME_SETTINGS
                    && this.marketMode != com.stockbucks.core.simulation.MarketMode.AI_RANDOM) {
                continue;
            }
            visibleMenus.add(menu);
        }

        // 建立功能按鈕
        List<Button> menuButtons = new ArrayList<>();
        for (MenuType menu : visibleMenus) {
            Button btn = new Button(menu.fullText);
            btn.setMaxWidth(Double.MAX_VALUE);
            btn.setAlignment(Pos.BASELINE_LEFT);
            btn.getStyleClass().add(Styles.FLAT);
            btn.setPadding(new Insets(10, 15, 10, 15));
            btn.setOnAction(e -> switchView(menu));
            menuButtons.add(btn);
        }

        //儲存檔案按鈕
        Button sideSaveBtn = new Button("💾  儲存模擬進度");
        sideSaveBtn.setMaxWidth(Double.MAX_VALUE);
        sideSaveBtn.setAlignment(Pos.BASELINE_LEFT);
        sideSaveBtn.getStyleClass().addAll(Styles.ACCENT, Styles.FLAT);
        sideSaveBtn.setPadding(new Insets(10, 15, 10, 15));
        sideSaveBtn.setOnAction(e -> handleSaveGame()); // 觸發原本寫好的 handleSaveGame()

        // 側邊欄收合動態控制
        toggleBtn.setOnAction(e -> {
            if (isSidebarExpanded) {
                box.setPrefWidth(65);
                for (int i = 0; i < menuButtons.size(); i++) {
                    menuButtons.get(i).setText(visibleMenus.get(i).icon);
                }
                sideSaveBtn.setText("💾");
                isSidebarExpanded = false;
            } else {
                box.setPrefWidth(220);
                for (int i = 0; i < menuButtons.size(); i++) {
                    menuButtons.get(i).setText(visibleMenus.get(i).fullText);
                }
                sideSaveBtn.setText("💾  儲存模擬進度");
                isSidebarExpanded = true;
            }
        });

        box.getChildren().add(toggleBtn);
        box.getChildren().add(new Separator());

        for (int i = 0; i < menuButtons.size(); i++) {
            Button btn = menuButtons.get(i);
            MenuType type = visibleMenus.get(i);

            if (type == MenuType.EXIT) {
                // 建立一個彈簧元件，把退出按鈕頂到側欄最底端
                javafx.scene.layout.Region spacer = new javafx.scene.layout.Region();
                VBox.setVgrow(spacer, javafx.scene.layout.Priority.ALWAYS);
                box.getChildren().add(spacer);

                // 加一條分割線
                box.getChildren().add(new Separator());
                box.getChildren().add(sideSaveBtn);
                box.getChildren().add(new Separator());
                box.getChildren().add(menuButtons.get(i));

                break;
            }

            box.getChildren().add(btn);
        }

        return box;
    }

    /**
     * 動態切換中央工作區畫面的核心方法
     */
    private void switchView(MenuType menu) {
        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME && menu != MenuType.TRADE) {
            stopRealtimeQuoteUpdates();
        }
        if (menu == MenuType.EXIT) {
            // 1. 安全機制：退回前先強制把正在跑的 K 線計時器（Timeline）停掉
            if (this.timeline != null) {
                this.timeline.stop();
            }

            if (mainLayout != null) {
                mainLayout.requestFocus();
            }

            Platform.runLater(() -> {
                com.stockbucks.gui.WelcomeUI welcomeUI = new com.stockbucks.gui.WelcomeUI(this.stage);
                welcomeUI.show();
            });

            return; // 🔍 極其重要：直接結束方法，阻止後續的 contentArea 清空與切換
        }

        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM
                && !this.aiGameView.isStarted()
                && menu != MenuType.GAME_SETTINGS) {
            menu = MenuType.GAME_SETTINGS;
        }

        contentArea.getChildren().clear();
        updateInfoLabel(); // 每當切換畫面，同步更新最新的資產狀態數值

        switch (menu) {
            case GAME_SETTINGS:
                contentArea.getChildren().add(gameSettingsView);
                break;
            case MARKET:
                contentArea.getChildren().add(marketView);
                break;
            case TRADE:
                contentArea.getChildren().add(tradeView);
                if (this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME
                        && (priceSeries == null || priceSeries.getData().isEmpty())) {
                    loadRealtimeMarketPreview(this.currentSelectedStockId, false);
                }
                break;
            case TOOLS:
                analysisToolsView.refresh();
                contentArea.getChildren().add(analysisToolsView.getRoot());
                break;
            case ASSET:
                contentArea.getChildren().add(assetView);
                refreshAssetView();
                break;
            case ORDERS:
                contentArea.getChildren().add(orderListView);
                break;
            case EXIT:
                break;
        }
    }

    private List<StockData> analysisVisibleHistory() {
        if (marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME) {
            return List.copyOf(realtimeChartHistory);
        }
        if (historyData == null || historyData.isEmpty()) {
            return List.of();
        }
        return historyReplayController.visibleRows(historyData, dayIndex);
    }

    // ===== 模擬功能邏輯 =====

    private void handleSaveGame() {
        if (isHistoryTestSession()) {
            showWarning("測試檔模式不會紀錄存檔。");
            return;
        }

        TextInputDialog dialog = new TextInputDialog(defaultSaveName());
        dialog.setTitle("儲存模擬進度");
        dialog.setHeaderText("工具內建存檔系統");
        dialog.setContentText(saveNamePrompt());
        dialog.getDialogPane().setStyle("-fx-background-color: #1c2128;");

        dialog.showAndWait().ifPresent(saveName -> {
            String trimmedName = saveName.trim();
            if (!trimmedName.isEmpty()) {
                String normalizedName = normalizeSaveName(trimmedName);
                if (saveGame(normalizedName)) {
                    this.activeHistorySaveName = normalizedName;
                    Alert alert = new Alert(Alert.AlertType.INFORMATION);
                    alert.setTitle("儲存成功");
                    alert.setHeaderText(null);
                    alert.setContentText(saveSuccessMessage(normalizedName));
                    alert.showAndWait();
                }
            } else {
                showWarning("存檔失敗：名稱不能為空！");
            }
        });
    }

    private boolean isHistoryTestSession() {
        return this.marketMode == com.stockbucks.core.simulation.MarketMode.HISTORY
                && historyTestSessionCheckBox != null
                && historyTestSessionCheckBox.isSelected();
    }

    private String promptSaveName(String title, String defaultName) {
        TextInputDialog dialog = new TextInputDialog(defaultName);
        dialog.setTitle(title);
        dialog.setHeaderText(null);
        dialog.setContentText(saveNamePrompt());
        dialog.getDialogPane().setStyle("-fx-background-color: #1c2128;");
        return dialog.showAndWait()
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .map(this::normalizeSaveName)
                .orElse(null);
    }

    private boolean confirmHistoryRestartSaveChoice(LocalDate requestedStartDate) {
        if (this.marketMode != com.stockbucks.core.simulation.MarketMode.HISTORY
                || isHistoryTestSession()
                || requestedStartDate == null
                || lastStartedHistoryDate == null
                || requestedStartDate.equals(lastStartedHistoryDate)) {
            return true;
        }

        ButtonType newSave = new ButtonType("開新存檔");
        ButtonType overwriteSave = new ButtonType("覆蓋舊存檔");
        ButtonType cancel = new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE);

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("歷史模擬存檔");
        alert.setHeaderText("你正在用新的開始日期重新啟動歷史模擬");
        alert.setContentText("要把接下來的模擬作為新存檔，還是覆蓋目前的存檔？");
        alert.getButtonTypes().setAll(newSave, overwriteSave, cancel);
        alert.getDialogPane().setStyle("-fx-background-color: #1c2128;");

        java.util.Optional<ButtonType> result = alert.showAndWait();
        if (result.isEmpty() || result.get() == cancel) {
            return false;
        }

        if (result.get() == newSave) {
            String saveName = promptSaveName("建立新的歷史存檔", defaultSaveName());
            if (saveName == null) {
                return false;
            }
            this.activeHistorySaveName = saveName;
        } else if (this.activeHistorySaveName == null || this.activeHistorySaveName.isBlank()) {
            String saveName = promptSaveName("選擇要覆蓋的歷史存檔", defaultSaveName());
            if (saveName == null) {
                return false;
            }
            this.activeHistorySaveName = saveName;
        }

        this.historyStartSnapshotPending = true;
        return true;
    }

    private boolean confirmHistoryJumpForward(LocalDate requestedStartDate) {
        if (this.marketMode != com.stockbucks.core.simulation.MarketMode.HISTORY
                || requestedStartDate == null
                || lastStartedHistoryDate == null
                || !requestedStartDate.isAfter(lastStartedHistoryDate)) {
            return true;
        }

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("跳轉歷史日期");
        alert.setHeaderText("要跳到 " + requestedStartDate + " 嗎？");
        alert.setContentText("系統會結束目前交易日、更新交割與市場狀態，並把底下委託限價同步到該日參考價。");
        ButtonType jump = new ButtonType("跳到該日");
        ButtonType cancel = new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(jump, cancel);
        alert.getDialogPane().setStyle("-fx-background-color: #1c2128;");
        return alert.showAndWait().filter(result -> result == jump).isPresent();
    }

    private void resetHistoryTradingSession() {
        this.user = new User();
        this.entryTime = SaveData.nowText();
        this.initialCash = this.user.getCash();
        this.tradingEngine = new TradingEngine(dataHub.loadGlobalCalendar(this.currentSelectedStockId));
        observableRecords.clear();
        observableOrders.clear();
        performanceTracker.clear();
        refreshHistoryAndSettlementUI();
        refreshActiveOrderVisibility();
        refreshAssetView();
        updateInfoLabel();
    }

    private void closeCurrentHistoryDayBeforeJump() {
        if (timeline != null) {
            timeline.stop();
        }
        if (tradingEngine != null) {
            tradingEngine.marketCloseCleanup();
        }
        refreshHistoryAndSettlementUI();
        refreshActiveOrderVisibility();
        refreshAssetView();
        updateInfoLabel();
    }

    private void restoreHistoryDateSelectorToCurrent() {
        LocalDate currentDate = lastStartedHistoryDate != null ? lastStartedHistoryDate : currentHistoryMarketDate();
        if (currentDate != null) {
            this.pendingHistoryStartDate = null;
            this.pendingHistoryStartIndex = -1;
            this.historicalUnifiedMarketDate = currentDate;
            setDateSelectorValueSilently(currentDate);
            if (historyData != null && !historyData.isEmpty()) {
                int currentIndex = findHistoryStartIndex(historyData, currentDate);
                if (currentIndex >= 0) {
                    applyHistoryDayPreview(currentIndex, normalizedHistoryDate(historyData.get(currentIndex)));
                }
            }
            refreshWatchlistTabs();
        }
    }

    private boolean saveGame(String fileName) {
        if (isHistoryTestSession()) {
            return false;
        }

        syncAiGameSessionState();

        LinkedHashMap<String, ArrayList<String>> saveWatchlist = new java.util.LinkedHashMap<>();
        for (String key : watchlistData.keySet()) {
            saveWatchlist.put(key, new ArrayList<>(watchlistData.get(key)));
        }
        SaveData data = new SaveData(
                this.user,
                this.dayIndex,
                fileName,
                this.marketMode,
                saveWatchlist,
                this.entryTime,
                this.initialCash,
                SaveData.nowText(),
                aiGameView == null ? null : aiGameView.getSession(),
                alertRules,
                performanceTracker,
                tradeNotes
        );
        boolean saved = SaveManager.saveData(data);
        if (!saved) {
            showWarning("存檔寫入硬碟時發生錯誤！");
        }
        return saved;
    }

    private String defaultSaveName() {
        String timeTag = SaveData.nowText().replace("-", "").replace(":", "").replace(" ", "_");
        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM) {
            return "StockBucks玩家的" + timeTag + "存檔";
        }
        return "StockBucks投資客";
    }

    private String normalizeSaveName(String rawName) {
        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM) {
            if (rawName.contains("玩家的") && rawName.endsWith("存檔")) {
                return rawName;
            }
            return rawName + "玩家的" + SaveData.nowText().replace("-", "").replace(":", "").replace(" ", "_") + "存檔";
        }
        return rawName.endsWith("投資客") ? rawName : rawName + "投資客";
    }

    private String saveNamePrompt() {
        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM) {
            return "命名格式：OOO玩家的XX存檔\n存檔會記錄日期與小時。";
        }
        return "命名格式：OOO投資客\n存檔會記錄入場時間與初始金額。";
    }

    private String saveSuccessMessage(String saveName) {
        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM) {
            return "遊戲存檔 [" + saveName + ".dat] 已儲存。\n存檔時間：" + SaveData.nowText();
        }
        return "模擬存檔 [" + saveName + ".dat] 已儲存。\n入場時間：" + this.entryTime
                + "\n初始金額：" + String.format("$%,.0f", this.initialCash);
    }

    private LineChart<Number, Number> createPriceChart(double yesterdayClose, double limitUp, double limitDown) {
        NumberAxis xAxis = new NumberAxis(0, MARKET_MINUTES_PER_DAY, 60);
        NumberAxis yAxis = new NumberAxis(limitDown-yesterdayClose*0.01, limitUp+yesterdayClose*0.01, (limitUp - limitDown)/10);
        xAxis.setLabel("交易時間");
        xAxis.setForceZeroInRange(false);
        xAxis.setAutoRanging(false);
        applyTickAxisFormatter(xAxis);
        yAxis.setSide(Side.RIGHT);
        yAxis.setForceZeroInRange(false);
        yAxis.setAutoRanging(false);

        LineChart<Number, Number> chart = new LineChart<>(xAxis, yAxis);
        chart.setTitle("即時價格走勢");
        chart.setCreateSymbols(false);
        chart.setAnimated(false);

        limitUpSeries = new XYChart.Series<>();
        limitUpSeries.setName("漲停價");

        limitDownSeries = new XYChart.Series<>();
        limitDownSeries.setName("跌停價");

        yesterdayCloseSeries = new XYChart.Series<>();
        yesterdayCloseSeries.setName("昨收價");

        currentPriceSeries = new XYChart.Series<>();
        currentPriceSeries.setName("現價");

        ma5Series = new XYChart.Series<>();
        ma5Series.setName("5日均價");

        priceSeries = new XYChart.Series<>();
        priceSeries.setName("股價");

        rightPriceTag = new Label();
        rightPriceTag.setStyle(
            "-fx-background-color: #388bfd;" + // 藍色背景（配合你的虛線顏色）
            "-fx-text-fill: white;" +          // 白色文字
            "-fx-padding: 2 5 2 5;" +          // 內距
            "-fx-font-size: 11px;" +
            "-fx-background-radius: 3px;"      // 圓角
        );
        rightPriceTag.setManaged(false);

        chart.getData().add(limitUpSeries);
        chart.getData().add(limitDownSeries);
        chart.getData().add(yesterdayCloseSeries);
        chart.getData().add(currentPriceSeries);
        chart.getData().add(priceSeries);

        limitUpSeries.getNode().setStyle("-fx-stroke: #FF3B30; -fx-stroke-dash-array: 5 5; -fx-stroke-width: 1.5px;");
        limitDownSeries.getNode().setStyle("-fx-stroke: #34C759; -fx-stroke-dash-array: 5 5; -fx-stroke-width: 1.5px;");
        yesterdayCloseSeries.getNode().setStyle("-fx-stroke: #8E8E93; -fx-stroke-dash-array: 5 5; -fx-stroke-width: 1.5px;");

        return chart;
    }

    private void handleTrade(boolean isBuy) {
        if ((currentPriceLabel.getText().contains("--"))|| currentPriceLabel.getText().contains("讀取中")) return;
        try {
            String currentStockId = currentSelectedStockId == null || currentSelectedStockId.isBlank()
                    ? "2330"
                    : currentSelectedStockId;
            if (this.marketMode != com.stockbucks.core.simulation.MarketMode.HISTORY) {
                if (stockSearchField != null && !stockSearchField.getText().trim().isEmpty()) {
                    currentStockId = stockSearchField.getText().trim();
                } else if (marketSearchField != null && !marketSearchField.getText().trim().isEmpty()) {
                    currentStockId = marketSearchField.getText().trim();
                }
            }
            if (this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME) {
                recordRealtimeBrowse(currentStockId, isBuy ? 6.0 : 4.0, true);
            }

            int shares = Integer.parseInt(sharesField.getText().trim());
            if (shares <= 0) {
                showWarning("交易股數必須大於 0！");
                return;
            }

            double price = 0.0;

            // 確認限價輸入是否有填寫數字

            if (priceField != null && !priceField.getText().trim().isEmpty()) {
                try {
                    price = Double.parseDouble(priceField.getText().trim());
                }
                catch (NumberFormatException e) {
                    showWarning("請輸入正確的限價數字格式");
                    return;
                }
            }
            else {
                // 限價是空的就以市價買入
                price = displayedPriceOr(this.currentPrice);

                // 自動幫玩家把抓到的市價填回輸入框，優化體驗
                if (priceField != null) {
                    priceField.setText(String.format("%.2f", price));
                }
            }

            if (price <= 0) {
                showWarning("交易價格必須大於 0！");
                return;
            }

            // 4. 動態獲取當前日期
            String date = (historyData != null && dayIndex < historyData.size())
                    ? historyData.get(dayIndex).getDate()
                    : java.time.LocalDate.now().toString(); // 即時模式下用今天日期

            //把寫死的 "TestDataTSMC" 換成動態的 currentStockId
            tradingEngine.trading(user, currentStockId, date, tickCount, shares, price, isBuy);

            // 6. 更新畫面資產/餘額標籤
            updateInfoLabel();
            refreshAssetView();

            // 7. 重新載入未成交/委託中的單據表格
            if (activeOrderTable != null) {
                observableOrders.clear();

                // 保持同步：下單成功後也一樣抓取全部單據
                List <?> allOrders = tradingEngine.getAllOrders();
                if (allOrders != null) {
                    for (int i = allOrders.size() - 1; i >= 0; i--) {
                        if (allOrders.get(i) instanceof com.stockbucks.core.simulation.Order) {
                            observableOrders.add((com.stockbucks.core.simulation.Order) allOrders.get(i));
                        }
                    }
                }
                refreshActiveOrderVisibility();
            }

            //sharesField.clear();
        } catch (NumberFormatException ex) {
            showWarning("請輸入正確的數字格式");
        } catch (Exception ex) {
            ex.printStackTrace();
            showWarning("交易執行失敗");
        }
    }

    // 一個漂亮的浮動通知
    private void showNotification(String message, String type) {
        Stage toastStage = new Stage();
        toastStage.initStyle(StageStyle.TRANSPARENT);

        Label toastLabel = new Label(message);

        if (type.equals("BUY")) {
            toastLabel.setStyle("-fx-background-color: rgba(255, 59, 48, 0.95); -fx-text-fill: white; -fx-padding: 10 20; -fx-background-radius: 20; -fx-font-size: 14px; -fx-font-weight: bold;");
        }
        else if (type.equals("SELL")) {
            toastLabel.setStyle("-fx-background-color: rgba(52, 199, 89, 0.95); white; -fx-padding: 10 20; -fx-background-radius: 20; -fx-font-size: 14px; -fx-font-weight: bold;");
        }
        else {
            toastLabel.setStyle("-fx-background-color: rgba(23, 26, 33, 0.95); -fx-text-fill: white; -fx-padding: 10 20; -fx-background-radius: 20; -fx-font-size: 14px;");
        }

        VBox root = new VBox(toastLabel);
        root.setStyle("-fx-background-color: transparent;"); // 容器本身完全透明
        root.setAlignment(Pos.CENTER);

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT); // 畫布也必須透明
        toastStage.setScene(scene);

        Rectangle2D visualBounds = Screen.getPrimary().getVisualBounds();
        double windowWigth = 320;
        double windowHeight = 60;

        double startX = visualBounds.getWidth() - windowWigth - 20;
        double startY = visualBounds.getHeight() - windowHeight - 20;

        toastStage.setX(startX);
        toastStage.setY(startY);
        toastStage.show();

        root.setTranslateY(50);
        TranslateTransition slideIn = new TranslateTransition(Duration.millis(400), root);
        slideIn.setToY(0);

        FadeTransition fadeIn = new FadeTransition(Duration.millis(300), root);
        fadeIn.setFromValue(0.0);
        fadeIn.setToValue(1.0);

        FadeTransition fadeOut = new FadeTransition(Duration.millis(500), root);
        fadeOut.setFromValue(1.0);
        fadeOut.setToValue(0.0);
        fadeOut.setDelay(Duration.seconds(3.0)); // 在畫面上停留 3 秒
        fadeOut.setOnFinished(event -> toastStage.close()); // 播完後關閉視窗

        ParallelTransition appearance = new ParallelTransition(slideIn, fadeIn);
        appearance.play();

        appearance.setOnFinished(e -> fadeOut.play());
    }

    private void setPrimaryStock(String stockId, boolean notifyUser) {
        String normalizedStockId = stockId == null ? "" : stockId.trim();
        if (normalizedStockId.isEmpty()) {
            return;
        }
        if (marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM
                && aiGameView != null && aiGameView.isStarted()) {
            switchAiGameStock(normalizedStockId);
            return;
        }

        boolean changed = !normalizedStockId.equals(this.currentSelectedStockId);
        this.currentSelectedStockId = normalizedStockId;
        if (changed) {
            this.historyData = null;
            this.dayIndex = 0;
            this.tickCount = 0;
            if (timeline != null) {
                timeline.stop();
            }
            if (priceSeries != null) {
                priceSeries.getData().clear();
            }
            currentPriceLabel.setText("當前市價: --");
        }

        if (this.marketMode != com.stockbucks.core.simulation.MarketMode.HISTORY
                && stockSearchField != null
                && !normalizedStockId.equals(stockSearchField.getText().trim())) {
            stockSearchField.setText(normalizedStockId);
        }
        if (marketSearchField != null && !normalizedStockId.equals(marketSearchField.getText().trim())) {
            marketSearchField.setText(normalizedStockId);
        }

        updateCurrentStockLabel();
        updateInfoLabel();
        if (notifyUser) {
            showNotification("已設為主要歷史模擬股票：" + normalizedStockId, "INFO");
        }
    }

    private void updateCurrentStockLabel() {
        if (currentStockLabel != null) {
            currentStockLabel.setText("目前主股票：" + currentSelectedStockId);
        }
    }

    private void updateInfoLabel() {
        if (infoLabel != null && user != null) {
            infoLabel.setText(String.format("可用現金: $%,.0f | 庫存: %d 股",
                    user.getAvailableCash(),
                    user.getStockQuantity(currentSelectedStockId)));
        }
    }

    private void startGeneratedGame(AiGameSession gameSession) {
        if (gameSession == null || gameSession.getHistory().isEmpty()) {
            showWarning("遊戲市場生成失敗，請重新設定關卡。");
            return;
        }
        if (timeline != null) timeline.stop();
        boolean restoring = initialSaveData != null
                && initialSaveData.getAiGameSession() == gameSession
                && user != null;
        this.historyData = new ArrayList<>(
                gameSession.getOrCreateMarketHistory(gameSession.getScenario().getStockId()));
        this.currentSelectedStockId = gameSession.getScenario().getStockId();
        this.tickCount = 0;
        if (!restoring) {
            this.dayIndex = 0;
            this.user = new User(gameSession.getScenario().getStartingCash());
            this.initialCash = this.user.getCash();
            this.entryTime = SaveData.nowText();
            this.performanceTracker.clear();
        }
        this.tradingEngine = new TradingEngine(
                historyData.stream().map(StockData::getDate).toList());
        this.observableRecords.clear();
        this.observableOrders.clear();
        this.aiGameResultShown = false;
        this.lastPublishedGameDay = -1;
        if (aiChatArea != null) aiChatArea.clear();
        if (opponentActivityArea != null) opponentActivityArea.clear();
        this.simulator = new PriceSimulator();
        updateCurrentStockLabel();
        refreshHistoryAndSettlementUI();
        refreshActiveOrderVisibility();
        refreshAssetView();
        switchView(MenuType.TRADE);
        startHistorySimulation();
        showNotification("遊戲市場已生成：" + gameSession.getScenario().getMaxDays()
                + " 個交易日，對手「" + gameSession.getScenario().getOpponent().getDisplayName() + "」。", "INFO");
    }

    private void switchAiGameStock(String stockId) {
        if (marketMode != com.stockbucks.core.simulation.MarketMode.AI_RANDOM
                || aiGameView == null || aiGameView.getSession() == null) {
            return;
        }
        String normalized = stockId == null ? "" : stockId.trim();
        if (normalized.isEmpty()) return;
        if (timeline != null) timeline.stop();

        List<StockData> generated = aiGameView.getSession().getOrCreateMarketHistory(normalized);
        if (generated.isEmpty()) {
            showWarning("無法生成股票 " + normalized + " 的遊戲市場。");
            return;
        }
        this.currentSelectedStockId = normalized;
        this.historyData = new ArrayList<>(generated);
        this.dayIndex = Math.max(0, Math.min(dayIndex, historyData.size() - 1));
        this.tickCount = 0;
        this.lastPublishedGameDay = -1;
        if (stockSearchField != null && !normalized.equals(stockSearchField.getText().trim())) {
            stockSearchField.setText(normalized);
        }
        if (marketSearchField != null && !normalized.equals(marketSearchField.getText().trim())) {
            marketSearchField.setText(normalized);
        }
        updateCurrentStockLabel();
        refreshAssetView();
        switchView(MenuType.TRADE);
        startHistorySimulation();
        appendCoachMessage("切換股票", "已切換至 " + normalized
                + "，遊戲天數與帳戶不變。各股票使用獨立且可重現的遊戲曲線。");
    }

    private double gameHoldingsValue() {
        if (user == null || aiGameView == null || aiGameView.getSession() == null) return 0;
        double value = 0;
        for (Map.Entry<String, com.stockbucks.core.simulation.StockHoldings> entry
                : user.getHolding().entrySet()) {
            List<StockData> rows = aiGameView.getSession().getExistingMarketHistory(entry.getKey());
            if (rows.isEmpty()) {
                value += entry.getValue().getTotalCost();
                continue;
            }
            int index = Math.max(0, Math.min(dayIndex, rows.size() - 1));
            value += entry.getValue().getQuantity() * rows.get(index).getClose();
        }
        return value;
    }

    private double gameNetLiquidationValue() {
        if (user == null) return 0;
        return user.getCash() + user.getSettlementManager().getPendingNetAmount()
                + gameHoldingsValue();
    }

    private void syncAiGameSessionState() {
        if (marketMode != com.stockbucks.core.simulation.MarketMode.AI_RANDOM
                || aiGameView == null || aiGameView.getSession() == null || user == null) {
            return;
        }
        aiGameView.getSession().syncExternalState(
                dayIndex,
                user.getCash() + user.getSettlementManager().getPendingNetAmount(),
                user.getStockQuantity(currentSelectedStockId));
    }

    private void publishGameDayGuidance(StockData today, double previousClose) {
        if (marketMode != com.stockbucks.core.simulation.MarketMode.AI_RANDOM
                || aiGameView == null || aiGameView.getSession() == null
                || today == null || dayIndex == lastPublishedGameDay) {
            return;
        }
        lastPublishedGameDay = dayIndex;
        AiGameSession gameSession = aiGameView.getSession();
        AiGameOpponent opponent = gameSession.getScenario().getOpponent();
        AiGameOpponent.OpponentSnapshot snapshot = opponent.snapshot(gameSession.getHistory(), dayIndex);
        double opponentEquityAtOpen = snapshot.cash() + snapshot.shares() * snapshot.price();
        if (opponentActivityArea != null) {
            opponentActivityArea.appendText(String.format(
                    "第 %d/%d 日 %s%n%s：%s，成交參考 %.2f%n現金 $%,.0f｜持股 %,d 股｜總資產 $%,.0f%n%n",
                    dayIndex + 1, gameSession.getScenario().getMaxDays(), today.getDate(),
                    opponent.getDisplayName(), snapshot.action(), snapshot.price(),
                    snapshot.cash(), snapshot.shares(), opponentEquityAtOpen));
            opponentActivityArea.setScrollTop(Double.MAX_VALUE);
        }

        double gapRate = previousClose <= 0 ? 0 : currentPrice / previousClose - 1;
        String advice;
        if (dayIndex == 0) {
            advice = "先熟悉限價、股數與委託狀態。1 張是 1,000 股，尚未成交不代表已持有。";
        } else if (Math.abs(gapRate) >= 0.02) {
            advice = String.format("今天開盤跳空 %.2f%%，先確認可承受損失，再決定委託價格與部位。", gapRate * 100);
        } else if (user.getStockQuantity(currentSelectedStockId) == 0) {
            advice = "目前空手。先觀察開盤波動，不必因為對手有部位就追價。";
        } else {
            advice = "你目前已有持股。留意持股市值占總資產比例，避免單一部位過度集中。";
        }
        appendCoachMessage("開盤提醒", advice);
        GameMission mission = gameMission(dayIndex);
        appendCoachMessage("今日任務｜" + mission.title(), mission.description());
    }

    private GameMission gameMission(int gameDay) {
        return switch (Math.floorMod(gameDay, 4)) {
            case 0 -> new GameMission("保留資金緩衝",
                    "收盤時可用現金至少保留起始資金的 20%，練習控制部位大小。");
            case 1 -> new GameMission("控制交易頻率",
                    "今天完成交易不超過 2 筆。先有理由，再送出委託。");
            case 2 -> new GameMission("避免單一集中",
                    "空手或讓最大單一持股不超過持股總市值的 70%。可切換股票分散風險。");
            default -> new GameMission("注意交易成本",
                    "今天的手續費與證交稅合計不超過起始資金的 0.2%。");
        };
    }

    private void publishGameCloseRecap(StockData today) {
        if (marketMode != com.stockbucks.core.simulation.MarketMode.AI_RANDOM
                || today == null || aiGameView == null || aiGameView.getSession() == null) return;
        AiGameSession session = aiGameView.getSession();
        if (session.hasLearningResult(dayIndex)) return;

        String date = today.getDate() == null ? "" : today.getDate().replace("/", "-");
        List<TradeRecord> todayTrades = user.getTradeHistory().stream()
                .filter(record -> record != null && date.equals(record.getDate().replace("/", "-")))
                .toList();
        double costs = todayTrades.stream()
                .mapToDouble(record -> record.getCommission() + record.getTax()).sum();
        double holdingsValue = gameHoldingsValue();
        double largestHoldingValue = 0;
        for (Map.Entry<String, com.stockbucks.core.simulation.StockHoldings> entry
                : user.getHolding().entrySet()) {
            List<StockData> rows = session.getExistingMarketHistory(entry.getKey());
            if (rows.isEmpty()) continue;
            int index = Math.max(0, Math.min(dayIndex, rows.size() - 1));
            largestHoldingValue = Math.max(largestHoldingValue,
                    entry.getValue().getQuantity() * rows.get(index).getClose());
        }

        boolean passed = switch (Math.floorMod(dayIndex, 4)) {
            case 0 -> user.getAvailableCash() >= initialCash * 0.20;
            case 1 -> todayTrades.size() <= 2;
            case 2 -> holdingsValue <= 0 || largestHoldingValue <= holdingsValue * 0.70;
            default -> costs <= initialCash * 0.002;
        };
        session.recordLearningResult(dayIndex, passed);

        double moveRate = today.getOpen() <= 0 ? 0 : today.getClose() / today.getOpen() - 1;
        double rangeRate = today.getClose() <= 0 ? 0
                : (today.getHigh() - today.getLow()) / today.getClose();
        String lesson;
        if (rangeRate >= 0.05) {
            lesson = "高低價振幅超過 5%，代表風險升高；振幅不是報酬，部位應更保守。";
        } else if (Math.abs(moveRate) >= 0.03) {
            lesson = "單日方向明顯，但一天的漲跌不足以證明長期趨勢，避免只看一根 K 棒追價。";
        } else if (todayTrades.isEmpty()) {
            lesson = "沒有交易也是決策。當條件不明確時保留現金，可以降低不必要成本。";
        } else {
            lesson = "把成交理由、風險上限與結果一起記錄，比只看賺賠更能改善下一次決策。";
        }
        appendCoachMessage("收盤復盤", String.format(
                "開 %.2f｜高 %.2f｜低 %.2f｜收 %.2f｜漲跌 %.2f%%｜振幅 %.2f%%%n"
                        + "今日成交 %d 筆｜交易成本 $%,.0f%n知識重點：%s%n"
                        + "任務結果：%s｜學習點數 %d｜連續達成 %d 天",
                today.getOpen(), today.getHigh(), today.getLow(), today.getClose(),
                moveRate * 100, rangeRate * 100, todayTrades.size(), costs, lesson,
                passed ? "達成 +10" : "未達成 +3（仍獲得復盤分）",
                session.getLearningPoints(), session.getLearningStreak()));
    }

    private void maybePublishIntradayCoachAdvice(StockData today) {
        if (marketMode != com.stockbucks.core.simulation.MarketMode.AI_RANDOM || today == null) return;
        if (tickCount != 60 && tickCount != 150 && tickCount != 240) return;
        double open = today.getOpen() > 0 ? today.getOpen() : currentPrice;
        double moveRate = open <= 0 ? 0 : currentPrice / open - 1;
        String advice;
        if (tickCount == 60) {
            advice = Math.abs(moveRate) >= 0.02
                    ? String.format("開盤一小時波動已達 %.2f%%，避免用市價追漲殺跌。", moveRate * 100)
                    : "開盤波動相對溫和，可檢查委託是否仍符合原本計畫。";
        } else if (tickCount == 150) {
            int pending = tradingEngine == null ? 0 : tradingEngine.getPendingOrders().size();
            advice = pending > 0
                    ? "目前仍有 " + pending + " 筆未成交委託，請確認價格與可用資金是否合理。"
                    : "盤中檢查：沒有未成交委託。比較現金與持股比例，不必為了交易而交易。";
        } else {
            advice = "接近收盤，未成交單將失效。確認是否願意把目前持股風險帶到下一個交易日。";
        }
        appendCoachMessage(MARKET_OPEN_TIME.plusMinutes(tickCount).format(AXIS_TIME_FORMAT), advice);
    }

    private void appendCoachMessage(String title, String message) {
        if (aiChatArea == null || message == null || message.isBlank()) return;
        aiChatArea.appendText("【AI 教練｜" + title + "】\n" + message + "\n\n");
        aiChatArea.setScrollTop(Double.MAX_VALUE);
    }

    private void showAiGameResult() {
        if (aiGameResultShown || aiGameView == null || aiGameView.getSession() == null
                || historyData == null || historyData.isEmpty()) {
            return;
        }
        aiGameResultShown = true;
        AiGameSession gameSession = aiGameView.getSession();
        double equity = gameNetLiquidationValue();
        double playerReturn = equity / gameSession.getScenario().getStartingCash() - 1;
        double opponentReturn = gameSession.getScenario().getOpponent()
                .returnRate(gameSession.getHistory(), gameSession.getHistory().size() - 1);
        double targetReturn = gameSession.getScenario().getDifficulty().getRequiredReturnRate();
        boolean reachedTarget = playerReturn >= targetReturn;
        boolean beatOpponent = playerReturn >= opponentReturn;

        Alert result = new Alert(Alert.AlertType.INFORMATION);
        result.setTitle("遊戲結算");
        result.setHeaderText(reachedTarget && beatOpponent ? "挑戰成功" : "挑戰結束");
        result.setContentText(String.format(
                "帳面現金：$%,.0f%n未交割淨額：$%,.0f%n持股市值：$%,.0f%n期末總資產：$%,.0f%n玩家報酬：%.2f%%%n"
                        + "難度門檻：%.2f%%（%s）%n對手「%s」：%.2f%%%n%n%s / %s",
                user.getCash(), user.getSettlementManager().getPendingNetAmount(),
                gameHoldingsValue(), equity, playerReturn * 100,
                targetReturn * 100, reachedTarget ? "達成" : "未達成",
                gameSession.getScenario().getOpponent().getDisplayName(), opponentReturn * 100,
                reachedTarget ? "已達難度標準" : "未達難度標準",
                beatOpponent ? "已擊敗對手" : "未擊敗對手"));
        result.showAndWait();
    }

    private void handleStartSimulation() {
        // ── 1. 判斷是否真的換了股票 ──────────────────────────────────────────
        // 優先取搜尋欄，但比較對象是「已確認的 currentSelectedStockId」
        String inputId = "";
        if (this.marketMode != com.stockbucks.core.simulation.MarketMode.HISTORY) {
            inputId = stockSearchField != null ? stockSearchField.getText().trim() : "";
            if (inputId.isEmpty() && marketSearchField != null) {
                inputId = marketSearchField.getText().trim();
            }
        }
        final String resolvedId = inputId.isEmpty() ? this.currentSelectedStockId : inputId;

        boolean stockChanged = !resolvedId.equals(this.currentSelectedStockId);
        if (stockChanged) {
            this.currentSelectedStockId = resolvedId;
            this.historyData = null; // 清空舊股票資料
            this.dayIndex = 0;       // 換股才歸零，時空穿梭不歸零
            if (this.marketMode == com.stockbucks.core.simulation.MarketMode.HISTORY) {
                this.historicalUnifiedMarketDate = null;
                this.lastStartedHistoryDate = null;
                this.pendingHistoryStartDate = null;
                this.pendingHistoryStartIndex = -1;
                this.historyStartSnapshotPending = false;
            }
        }

        // 同步更新兩個搜尋欄，避免後續判斷錯亂
        if (this.marketMode != com.stockbucks.core.simulation.MarketMode.HISTORY
                && stockSearchField != null
                && !stockSearchField.getText().trim().equals(resolvedId)) {
            stockSearchField.setText(resolvedId);
        }
        if (marketSearchField != null && !marketSearchField.getText().trim().equals(resolvedId)) {
            marketSearchField.setText(resolvedId);
        }
        updateCurrentStockLabel();

        // 如果定時器正在跑，先無條件關閉它，防止多個執行緒重疊衝突
        if (timeline != null) timeline.stop();

        if (this.marketMode != com.stockbucks.core.simulation.MarketMode.HISTORY
                && historyData != null
                && dayIndex < historyData.size()) {
            String nextDateStr = historyData.get(dayIndex).getDate();
            tradingEngine.checkAndHandleCrossDay(nextDateStr, user);

            refreshHistoryAndSettlementUI();

            // 順便把開盤的 T+2 交割通知倒出來
            String openMsg;
            while ((openMsg = tradingEngine.getReturnMsg()) != null) {
                showNotification(openMsg, "INFO");
            }
        }

        // ====================================================================
        // 🟢 【分流 A】真實即時模式：只抓最新的一筆靜態資料，不跑計時器模擬
        // ====================================================================
        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME) {
            loadRealtimeMarketPreview(this.currentSelectedStockId, false);
            return; // 🛑 核心細節：即時模式到此結束，直接 return，絕對不去碰下方的歷史模擬！
        }

        // ====================================================================
        // 🔵 【分流 B】歷史回測模式：原本的動態 Timeline 跑線邏輯
        // ====================================================================

        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM) {
            if (historyData == null || historyData.isEmpty()) {
                showWarning("請先到遊戲設定生成市場。");
                switchView(MenuType.GAME_SETTINGS);
                return;
            }
            startHistorySimulation();
            return;
        }

        LocalDate requestedStartDate = pendingHistoryStartDate != null
                ? pendingHistoryStartDate
                : (dateSelector == null ? null : dateSelector.getValue());
        if (requestedStartDate == null) {
            setHistoryNextDayVisible(false);
            showWarning("請先選擇歷史模式的開始日期，再按「開始模擬」。");
            return;
        }

        if (historyCanResolveStartDate(historyData, requestedStartDate)) {
            int requestedIndex = pendingHistoryStartIndex >= 0
                    ? pendingHistoryStartIndex
                    : findHistoryStartIndex(historyData, requestedStartDate);
            if (requestedIndex >= 0) {
                this.pendingHistoryStartIndex = requestedIndex;
                this.pendingHistoryStartDate = parseHistoryDate(historyData.get(requestedIndex));
            } else {
                historyData = null;
                pendingHistoryStartIndex = -1;
            }
        } else {
            historyData = null;
            pendingHistoryStartIndex = -1;
        }

        // 2. 若已有歷史資料，直接進入模擬；否則非同步載入後再啟動
        if (historyData != null && !historyData.isEmpty()) {
            beginHistorySimulationAt(requestedStartDate); // 資料已就緒，直接跑
            return;
        }

        // 非同步載入歷史資料，避免 I/O 卡住 UI 執行緒
        final String loadStockId = this.currentSelectedStockId;
        final int preservedDayIndex = this.dayIndex; // 記住當前 dayIndex（時空穿梭已設好）
        final LocalDate loadFromDate = requestedStartDate.minusDays(30);
        final LocalDate loadToDate = LocalDate.now();
        currentPriceLabel.setText("載入歷史資料中…");

        new Thread(() -> {
            try {
                List<StockData> loadedData = dataHub.loadSimulationHistory(loadStockId, loadFromDate, loadToDate, null);
                Platform.runLater(() -> {
                    // 確認換股期間使用者沒又換回別的股票
                    if (!loadStockId.equals(this.currentSelectedStockId)) return;

                    if (loadedData != null && !loadedData.isEmpty()) {
                        this.historyData = loadedData;
                        int startIndex = findHistoryStartIndex(this.historyData, requestedStartDate);
                        this.dayIndex = startIndex >= 0
                                ? startIndex
                                : (preservedDayIndex < this.historyData.size() ? preservedDayIndex : 0);
                    }

                    if (this.historyData == null || this.historyData.isEmpty()) {
                        showWarning("歷史資料載入失敗，無法啟動模擬！");
                        currentPriceLabel.setText("當前市價: --");
                        return;
                    }

                    beginHistorySimulationAt(requestedStartDate); // 資料就緒，正式啟動
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    showWarning("歷史資料載入失敗，無法啟動模擬！");
                    currentPriceLabel.setText("當前市價: --");
                });
            }
        }).start();
    }

    /** 抽出的純模擬啟動邏輯，只在 historyData 已確認就緒後呼叫 */
    private void beginHistorySimulationAt(LocalDate requestedStartDate) {
        if (historyData == null || historyData.isEmpty() || requestedStartDate == null) {
            showWarning("請先選擇有效的歷史開盤日。");
            return;
        }

        int targetIndex = pendingHistoryStartIndex >= 0
                ? pendingHistoryStartIndex
                : findHistoryStartIndex(historyData, requestedStartDate);
        if (targetIndex < 0 || targetIndex >= historyData.size()) {
            showWarning("找不到可用的歷史開盤資料。");
            restoreHistoryDateSelectorToCurrent();
            return;
        }

        LocalDate resolvedStartDate = parseHistoryDate(historyData.get(targetIndex));
        if (resolvedStartDate == null) {
            showWarning("歷史資料日期格式錯誤，無法啟動模擬。");
            restoreHistoryDateSelectorToCurrent();
            return;
        }

        if (lastStartedHistoryDate != null && resolvedStartDate.isBefore(lastStartedHistoryDate)) {
            if (!confirmHistoryRestartSaveChoice(resolvedStartDate)) {
                restoreHistoryDateSelectorToCurrent();
                return;
            }
            resetHistoryTradingSession();
        } else if (lastStartedHistoryDate != null && resolvedStartDate.isAfter(lastStartedHistoryDate)) {
            if (!confirmHistoryJumpForward(resolvedStartDate)) {
                restoreHistoryDateSelectorToCurrent();
                return;
            }
            closeCurrentHistoryDayBeforeJump();
        }

        this.dayIndex = targetIndex;
        startHistorySimulation();
    }

    private void startHistorySimulation() {
        if (historyData == null || historyData.isEmpty() || dayIndex >= historyData.size()) {
            showWarning("暫無可用的回測歷史數據！");
            return;
        }

        StockData today = historyData.get(dayIndex);
        LocalDate simulationDate = parseHistoryDate(today);
        if (simulationDate != null) {
            this.historicalUnifiedMarketDate = simulationDate;
            this.lastStartedHistoryDate = simulationDate;
        }
        this.pendingHistoryStartDate = null;
        this.pendingHistoryStartIndex = -1;

        if (tradingEngine != null) {
            tradingEngine.checkAndHandleCrossDay(normalizedHistoryDate(today), user);
            String openMsg;
            while ((openMsg = tradingEngine.getReturnMsg()) != null) {
                showNotification(openMsg, "INFO");
            }
        }

        double yesterdayClose = (dayIndex == 0) ? today.getOpen() : historyData.get(dayIndex - 1).getClose();

        double limitUp = simulator.calculateLimitPrice(yesterdayClose, true);
        double limitDown = simulator.calculateLimitPrice(yesterdayClose, false);

        if (lineChart != null) {
            NumberAxis xAxis = (NumberAxis) lineChart.getXAxis();
            xAxis.setLowerBound(0);
            xAxis.setUpperBound(MARKET_MINUTES_PER_DAY);
            xAxis.setTickUnit(60);
            applyTickAxisFormatter(xAxis);
            NumberAxis yAxis = (NumberAxis) lineChart.getYAxis();
            yAxis.setLowerBound(limitDown - yesterdayClose*0.01);
            yAxis.setUpperBound(limitUp + yesterdayClose*0.01);
            yAxis.setTickUnit((limitUp - limitDown)/10);
        }
        if (limitUpSeries != null) {
            limitUpSeries.getData().clear();
            limitUpSeries.getData().add(new XYChart.Data<>(0, limitUp));
            limitUpSeries.getData().add(new XYChart.Data<>(MARKET_MINUTES_PER_DAY, limitUp));
            if (limitUpSeries.getNode() != null) { // 紅色虛線
                limitUpSeries.getNode().setStyle("-fx-stroke: #FF3B30; -fx-stroke-dash-array: 5 5; -fx-stroke-width: 1.5px;");
            }
        }
        if (limitDownSeries != null) {
            limitDownSeries.getData().clear();
            limitDownSeries.getData().add(new XYChart.Data<>(0, limitDown));
            limitDownSeries.getData().add(new XYChart.Data<>(MARKET_MINUTES_PER_DAY, limitDown));
            if (limitDownSeries.getNode() != null) { // 綠色虛線
                limitDownSeries.getNode().setStyle("-fx-stroke: #34C759; -fx-stroke-dash-array: 5 5; -fx-stroke-width: 1.5px;");
            }
        }
        if (yesterdayCloseSeries != null) {
            yesterdayCloseSeries.getData().clear();
            yesterdayCloseSeries.getData().add(new XYChart.Data<>(0, yesterdayClose));
            yesterdayCloseSeries.getData().add(new XYChart.Data<>(MARKET_MINUTES_PER_DAY, yesterdayClose));
            if (yesterdayCloseSeries.getNode() != null) { //灰色虛線
                yesterdayCloseSeries.getNode().setStyle("-fx-stroke: #8E8E93; -fx-stroke-dash-array: 5 5; -fx-stroke-width: 1.5px;");
            }
        }

        simulator.generateDayPath(today, yesterdayClose);

        priceSeries.getData().clear();
        tickCount = 0;
        currentPrice = openingReferencePrice(today);
        syncOrderPriceField(currentPrice, true);
        syncAiGameSessionState();
        publishGameDayGuidance(today, yesterdayClose);
        setHistoryNextDayVisible(true);
        setDateSelectorValueSilently(parseHistoryDate(today));
        updateCurrentStockLabel();
        refreshWatchlistTabs();
        if (historyStartSnapshotPending && activeHistorySaveName != null && !isHistoryTestSession()) {
            if (saveGame(activeHistorySaveName)) {
                showNotification("已更新歷史存檔：" + activeHistorySaveName, "INFO");
            }
            historyStartSnapshotPending = false;
        }

        if (timeline != null) timeline.stop();

        timeline = new Timeline(new KeyFrame(Duration.millis(600), e -> {
            currentPrice = simulator.getNextPrice();
            if (currentPrice != -1) {
                LocalTime currentTime = MARKET_OPEN_TIME.plusMinutes(tickCount);
                String currentTimeStr = currentTime.format(DateTimeFormatter.ofPattern("HH:mm"));

                String simDate = historyData.get(dayIndex).getDate().replace("/", "-");
                currentPriceLabel.setText(String.format("日期: %s | 時間: %s | 即時市價: %.2f", simDate, currentTimeStr, currentPrice));
                currentPriceLabel.setStyle("-fx-font-size: 27px; -fx-font-weight: bold;");
                syncOrderPriceField(currentPrice, false);
                priceSeries.getData().add(new XYChart.Data<>(tickCount, currentPrice));
                if (priceSeries.getNode() != null) {
                    if (currentPrice > yesterdayClose * 1.005) {
                        priceSeries.getNode().setStyle("-fx-stroke: #FF3B30; -fx-stroke-width: 2px;");
                    } else if (currentPrice < yesterdayClose * 0.995) {
                        priceSeries.getNode().setStyle("-fx-stroke: #34C759; -fx-stroke-width: 2px;");
                    } else {
                        priceSeries.getNode().setStyle("-fx-stroke: #8E8E93; -fx-stroke-width: 2px;");
                    }
                }

                if (currentPriceSeries != null) {
                    // 1. 先清空上一個 tick 的現價線
                    currentPriceSeries.getData().clear();
                    currentPriceSeries.getData().add(new XYChart.Data<>(0, currentPrice));
                    XYChart.Data<Number, Number> endPoint = new XYChart.Data<>(MARKET_MINUTES_PER_DAY, currentPrice);

                    Label priceLabel = new Label(String.format("%.2f", currentPrice));
                    priceLabel.setStyle("-fx-text-fill: #388bfd; -fx-font-weight: bold; -fx-background-color: rgba(255,255,255,0.8); -fx-padding: 2;");

                    endPoint.setNode(priceLabel);

                    currentPriceSeries.getData().add(endPoint);

                    if (currentPriceSeries.getNode() != null) {
                        currentPriceSeries.getNode().setStyle("-fx-stroke: #388bfd; -fx-stroke-dash-array: 4 4; -fx-stroke-width: 2px;");
                    }
                }

                tradingEngine.onPriceUpdate(this.currentSelectedStockId, currentPrice, tickCount++);
                maybePublishIntradayCoachAdvice(today);
                // 節流：每 10 個 tick 才重建資產頁 UI，避免每秒鐘多次重建導致卡頓
                assetRefreshCounter++;
                if (assetRefreshCounter >= 10) {
                    assetRefreshCounter = 0;
                    refreshAssetView();
                }

                List <TradeRecord> records = tradingEngine.getDailyRecords();
                observableRecords.clear();
                for (int i = records.size() - 1; i >= 0; i--) {
                    observableRecords.add(records.get(i));
                }

                if (activeOrderTable != null) {
                    observableOrders.clear();

                    List <Order> uiOrderList = tradingEngine.getAllOrders();

                    if (uiOrderList != null) {
                        for (int i = uiOrderList.size() - 1; i >= 0; i--) {
                            observableOrders.add(uiOrderList.get(i));
                        }
                    }

                    refreshActiveOrderVisibility();
                }

                updateInfoLabel();

                String msg;
                while ((msg = tradingEngine.getReturnMsg()) != null) {
                    String type = "INFO";
                    if (msg.contains("證交稅")) {
                        type = "SELL";
                    }
                    else if (msg.contains("成交價")) {
                        type = "BUY";
                    }
                    showNotification(msg, type);
                }
            }
            else {
                // 當天數據跑完了，先把 Timeline 停下來
                timeline.stop();

                // 收盤結算，把 PENDING 改為 INVALID，但「保留當日紀錄」給表格顯示！
                tradingEngine.marketCloseCleanup();

                // 重新整理表格！此時玩家會親眼看到表格內沒成交的單子，狀態欄啪一聲全部變成 INVALID！
                if (activeOrderTable != null) {
                    observableOrders.clear();
                    List<Order> uiOrderList = tradingEngine.getAllOrders(); // 裡面依然有今天的所有單子
                    if (uiOrderList != null) {
                        for (int i = uiOrderList.size() - 1; i >= 0; i--) {
                            observableOrders.add(uiOrderList.get(i));
                        }
                    }
                    refreshActiveOrderVisibility(); // 繼續讓表格亮著，不會消失
                }

                // 倒出收盤通知訊息
                String closeMsg;
                while ((closeMsg = tradingEngine.getReturnMsg()) != null) {
                    showNotification(closeMsg, "INFO");
                }

                // 更新資產數據
                refreshAssetView();
                updateInfoLabel();
                recordHistoricalPerformance(today);
                syncAiGameSessionState();
                publishGameCloseRecap(today);
                if (this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM
                        && dayIndex + 1 >= historyData.size()) {
                    setHistoryNextDayVisible(false);
                    showAiGameResult();
                }

                // 日終停在當天，等待玩家手動按「下一天」
                tickCount = 0;

                refreshHistoryAndSettlementUI();

                // 每日結束後停一下，等待玩家點擊「下一天」
                showNotification("📅 今日交易已結束！未成交單已轉為 INVALID。可點擊「下一天」開盤下一個交易日。", "INFO");
            }
        }));
        timeline.setCycleCount(Animation.INDEFINITE);
        if (speedSlider != null) {
            updateTimelineSpeed(speedSlider.getValue());
        }
        timeline.play();
    }

    private void loadRealtimeMarketUniverse() {
        if (this.marketMode != com.stockbucks.core.simulation.MarketMode.REALTIME
                || realtimeMarketLoading
                || !realtimeMarketStocks.isEmpty()) {
            return;
        }

        realtimeMarketLoading = true;
        new Thread(() -> {
            try {
                List<com.stockbucks.core.stocklive.StockProfile> profiles = dataHub.fetchAllListedStocks();
                List<String> loadedStocks = new ArrayList<>();
                Map<String, String> loadedNames = new HashMap<>();
                Map<String, Integer> loadedOrder = new HashMap<>();

                if (profiles != null) {
                    int index = 0;
                    for (com.stockbucks.core.stocklive.StockProfile profile : profiles) {
                        if (profile == null || profile.getStockId() == null || profile.getStockId().isBlank()) {
                            continue;
                        }
                        String stockId = profile.getStockId().trim();
                        if (loadedOrder.containsKey(stockId)) {
                            continue;
                        }
                        loadedStocks.add(stockId);
                        loadedNames.put(stockId, profile.getStockName() == null || profile.getStockName().isBlank()
                                ? stockId
                                : profile.getStockName().trim());
                        loadedOrder.put(stockId, index++);
                    }
                }

                loadedStocks.remove("2330");
                loadedStocks.remove("0050");
                loadedStocks.add(0, "2330");
                loadedStocks.add(0, "0050");
                loadedNames.putIfAbsent("0050", "元大台灣50");
                loadedNames.putIfAbsent("2330", "台積電");
                loadedOrder.clear();
                for (int i = 0; i < loadedStocks.size(); i++) {
                    loadedOrder.put(loadedStocks.get(i), i);
                }

                Platform.runLater(() -> {
                    realtimeMarketStocks = loadedStocks;
                    realtimeMarketStockNames.clear();
                    realtimeMarketStockNames.putAll(loadedNames);
                    realtimeMarketBaseOrder.clear();
                    realtimeMarketBaseOrder.putAll(loadedOrder);
                    realtimeMarketLoading = false;
                    refreshWatchlistTabs();
                });
            } catch (RuntimeException ex) {
                Platform.runLater(() -> {
                    realtimeMarketLoading = false;
                    showNotification("即時市場股票清單載入失敗", "INFO");
                });
            }
        }).start();
    }

    private List<String> sortedRealtimeMarketStocks() {
        List<String> sorted = new ArrayList<>(realtimeMarketStocks);
        sorted.sort(Comparator
                .comparingDouble(this::realtimeEffectiveWeight).reversed()
                .thenComparing(Comparator.comparingLong((String stockId) -> realtimeBrowseRecency.getOrDefault(stockId, 0L)).reversed())
                .thenComparingInt(stockId -> realtimeMarketBaseOrder.getOrDefault(stockId, Integer.MAX_VALUE))
                .thenComparing(stockId -> stockId));
        return sorted;
    }

    private double realtimeEffectiveWeight(String stockId) {
        return REALTIME_BASE_WEIGHTS.getOrDefault(stockId, 0.0)
                + realtimeBrowseWeights.getOrDefault(stockId, 0.0);
    }

    private void recordRealtimeBrowse(String stockId, double weightDelta, boolean refreshCards) {
        if (this.marketMode != com.stockbucks.core.simulation.MarketMode.REALTIME
                || stockId == null
                || stockId.isBlank()) {
            return;
        }

        String normalizedStockId = stockId.trim();
        realtimeBrowseWeights.merge(normalizedStockId, weightDelta, Double::sum);
        realtimeBrowseRecency.put(normalizedStockId, ++realtimeBrowseCounter);
        if (refreshCards) {
            refreshWatchlistTabs();
        }
    }

    private String realtimeStockTitle(String stockId) {
        String name = realtimeMarketStockNames.get(stockId);
        return name == null || name.isBlank() || name.equals(stockId)
                ? stockId
                : name + " (" + stockId + ")";
    }

    private void refreshWatchlistTabs() {
        // 記錄當前使用者選中的分頁名稱，避免重整後焦點跑掉
        String selectedTabName = marketTabPane.getSelectionModel().getSelectedItem() != null
                ? marketTabPane.getSelectionModel().getSelectedItem().getText() : "全部最愛";
        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME
                && (selectedTabName == null || selectedTabName.equals("全部最愛") || selectedTabName.equals("＋"))) {
            selectedTabName = REALTIME_MARKET_TAB_NAME;
        }

        marketTabPane.getSelectionModel().clearSelection();
        marketTabPane.getTabs().clear();

        // 取得統一市場日期：歷史模式優先用正在預覽/已開跑的日期，避免各股票字卡時間不同步。
        final String currentSimDate;
        LocalDate marketDateForCards = this.marketMode == com.stockbucks.core.simulation.MarketMode.HISTORY
                ? (pendingHistoryStartDate != null ? pendingHistoryStartDate : currentHistoryMarketDate())
                : null;
        if (marketDateForCards != null) {
            currentSimDate = marketDateForCards.toString();
        } else if (this.historyData != null && !this.historyData.isEmpty() && this.dayIndex < this.historyData.size()) {
            currentSimDate = this.historyData.get(this.dayIndex).getDate().replace("/", "-").trim();
        } else {
            // historyData 還沒載入時，暫不渲染字卡（等 historyData 就緒後會再次 refresh）
            currentSimDate = null;
        }

        // 1. 根據資料結構中的每一個 Key，建立對應的 Tab
        List<String> tabNames = new ArrayList<>();
        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME) {
            tabNames.add(REALTIME_MARKET_TAB_NAME);
        }
        tabNames.addAll(watchlistData.keySet());

        for (String tabName : tabNames) {
            boolean realtimeMarketTab = this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME
                    && REALTIME_MARKET_TAB_NAME.equals(tabName);
            Tab tab = new Tab(tabName);

            // 建立這個分頁專屬的卡片網格佈局
            ScrollPane scrollPane = new ScrollPane();
            scrollPane.setFitToWidth(true);
            scrollPane.setStyle("-fx-background: #22272e; -fx-background-color: #22272e;");

            GridPane grid = new GridPane();
            grid.setHgap(15);
            grid.setVgap(15);
            grid.setPadding(new Insets(15));

            List<String> stocksInTab = realtimeMarketTab
                    ? sortedRealtimeMarketStocks()
                    : watchlistData.get(tabName);
            if (realtimeMarketTab && stocksInTab.size() > REALTIME_MARKET_VISIBLE_LIMIT) {
                stocksInTab = new ArrayList<>(stocksInTab.subList(0, REALTIME_MARKET_VISIBLE_LIMIT));
            }
            final int[] cardCount = {0};

            if (stocksInTab == null || stocksInTab.isEmpty()) {
                Label emptyMarketLabel = new Label(realtimeMarketTab && realtimeMarketLoading
                        ? "載入即時市場..."
                        : "沒有股票資料");
                emptyMarketLabel.setStyle("-fx-text-fill: #8b949e; -fx-font-size: 13px;");
                grid.add(emptyMarketLabel, 0, 0);
                stocksInTab = List.of();
            }

            for (String stockInput : stocksInTab) {
                String targetStockId = stockInput.trim();
                // 建立股票字卡
                AnchorPane cardContainer = new AnchorPane();

                VBox card = new VBox(10);
                card.setStyle("-fx-background-color: #2d333b; -fx-border-color: #444; -fx-border-radius: 8; -fx-background-radius: 8;");
                card.setPadding(new Insets(20));
                card.setPrefSize(220, 150);
                card.setAlignment(Pos.CENTER);

                Label lblName = new Label(stockInput + " 讀取中...");
                lblName.getStyleClass().add(Styles.TITLE_4);

                Label lblPrice = new Label("$ --.--");
                lblPrice.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #adbac7;");

                Label lblPercent = new Label("0.00%");
                lblPercent.setStyle("-fx-text-fill: #8b949e;");

                card.getChildren().addAll(lblName, lblPrice, lblPercent);

                // 2.刪除按鈕
                Button deleteBtn = new Button();
                deleteBtn.getStyleClass().addAll(Styles.BUTTON_CIRCLE, Styles.FLAT, Styles.DANGER);
                deleteBtn.setStyle("-fx-font-size: 10px; -fx-padding: 2 6 2 6;");

                javafx.scene.shape.SVGPath xIcon = new javafx.scene.shape.SVGPath();
                xIcon.setContent("M18 6L6 18M6 6l12 12");
                xIcon.setStroke(javafx.scene.paint.Color.web("#a59d9d"));
                xIcon.setStrokeWidth(1.5);
                deleteBtn.setGraphic(xIcon);

                deleteBtn.setOnAction(e -> {
                    e.consume();
                    if (tabName.equals("全部最愛")) {
                        for (String key : watchlistData.keySet()) {
                            watchlistData.get(key).remove(stockInput);
                        }
                    } else {
                        watchlistData.get(tabName).remove(stockInput);
                    }
                    refreshWatchlistTabs();
                });

                // 4. 將字卡本體與刪除按鈕裝進 Container 中
                AnchorPane.setTopAnchor(card, 0.0);
                AnchorPane.setLeftAnchor(card, 0.0);
                AnchorPane.setRightAnchor(card, 0.0);
                AnchorPane.setBottomAnchor(card, 0.0);
                AnchorPane.setTopAnchor(deleteBtn, 5.0);
                AnchorPane.setRightAnchor(deleteBtn, 5.0);

                // ⚠️ 微調點 2：必須先組合完 container 的內容物，才能加進 grid 裡！
                cardContainer.getChildren().add(card);
                if (!realtimeMarketTab) {
                    cardContainer.getChildren().add(deleteBtn);
                }

                // ✨ 組合完畢後，在這裡把完整的 cardContainer 提早加入 grid 卡位
                int currentCount = cardCount[0];
                int col = currentCount % 4;
                int row = currentCount / 4;
                grid.add(cardContainer, col, row);
                cardCount[0]++;

                card.setOnMouseEntered(e -> recordRealtimeBrowse(stockInput, 0.15, false));
                card.setOnMouseClicked(e -> {
                    if (this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME) {
                        recordRealtimeBrowse(stockInput, 3.0, true);
                        loadRealtimeMarketPreview(stockInput, true);
                        return;
                    }
                    setPrimaryStock(stockInput, true);
                    refreshWatchlistTabs();
                });

                if (this.marketMode == com.stockbucks.core.simulation.MarketMode.HISTORY && currentSimDate == null) {
                    boolean selectedPrimary = targetStockId.equals(currentSelectedStockId);
                    card.setStyle(selectedPrimary
                            ? "-fx-background-color: #2d333b; -fx-border-color: #58a6ff; -fx-border-width: 1; -fx-border-radius: 8; -fx-background-radius: 8;"
                            : "-fx-background-color: #2d333b; -fx-border-color: #444; -fx-border-radius: 8; -fx-background-radius: 8;");
                    lblName.setText(targetStockId + (selectedPrimary ? "  目前主股票" : ""));
                    lblPrice.setText(selectedPrimary ? "主要歷史模擬" : "點選設為主股票");
                    lblPrice.setStyle(selectedPrimary
                            ? "-fx-text-fill: #58a6ff; -fx-font-size: 14px; -fx-font-weight: bold;"
                            : "-fx-text-fill: #adbac7; -fx-font-size: 14px; -fx-font-weight: bold;");
                    lblPercent.setText("進入委託與購買後載入歷史資料");
                    lblPercent.setStyle("-fx-text-fill: #8b949e; -fx-font-size: 12px;");
                    continue;
                }

                new Thread(() -> {
                    try {
                        double realPrice = 0.0;
                        double changePercent = 0.0;
                        String detectedName = realtimeMarketTab
                                ? realtimeMarketStockNames.getOrDefault(targetStockId, targetStockId)
                                : targetStockId; // 預設為代號
                        boolean isCompanyExistInThisEra = true; // 標記該公司在該時代是否存在

                        // 雙重保險第一層：從全市場清單中，用 2330 匹配出中文名稱
                        List<com.stockbucks.core.stocklive.StockProfile> profiles =
                                realtimeMarketTab || this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM
                                        ? null : dataHub.fetchAllListedStocks();
                        if (profiles != null) {
                            for (com.stockbucks.core.stocklive.StockProfile p : profiles) {
                                if (p.getStockId() != null && p.getStockId().equals(targetStockId)) {
                                    detectedName = p.getStockName();
                                    break;
                                }
                            }
                        }

                        if (this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME) {
                            com.stockbucks.core.stocklive.StockQuote quote = dataHub.fetchStockQuote(targetStockId);
                            if (quote != null) {
                                realPrice = quote.getLastPrice();

                                // 雙重保險第二層：如果第一層沒撈到名字，且 quote 裡有名字，就用 quote 的
                                if (detectedName.equals(targetStockId) && quote.getStockName() != null && !quote.getStockName().isBlank()) {
                                    detectedName = quote.getStockName();
                                }

                                double open = quote.getOpenPrice();
                                if (open > 0) {
                                    changePercent = ((realPrice - open) / open) * 100;
                                }
                            }
                        } else if (this.marketMode == com.stockbucks.core.simulation.MarketMode.AI_RANDOM
                                && aiGameView != null && aiGameView.getSession() != null) {
                            List<StockData> gameRows = aiGameView.getSession()
                                    .getOrCreateMarketHistory(targetStockId);
                            if (!gameRows.isEmpty()) {
                                int gameIndex = Math.max(0, Math.min(dayIndex, gameRows.size() - 1));
                                StockData gameRow = gameRows.get(gameIndex);
                                realPrice = gameRow.getClose();
                                double open = gameRow.getOpen();
                                changePercent = open <= 0 ? 0 : (realPrice - open) / open * 100;
                                detectedName = targetStockId + "（遊戲市場）";
                            }
                        } else {
                            //歷史回測模式：若 currentSimDate 尚未確定（historyData 未載入），隱藏字卡
                            if (currentSimDate == null) {
                                isCompanyExistInThisEra = false;
                            } else {
                            List<?> hist = dataHub.loadSimulationHistory(targetStockId, null);
                            if (hist != null && !hist.isEmpty()) {
                                int targetIndex = -1;

                                // 1. 尋找精確匹配當前穿梭日期（currentSimDate）的 K 線索引
                                for (int i = 0; i < hist.size(); i++) {
                                    Object dataRow = hist.get(i);
                                    if (dataRow instanceof com.stockbucks.core.stockhistory.StockData) {
                                        String histDate = ((com.stockbucks.core.stockhistory.StockData) dataRow).getDate().replace("/", "-").trim();
                                        if (histDate.equals(currentSimDate)) {
                                            targetIndex = i;
                                            break;
                                        }
                                    }
                                }

                                // 🛡️ 2. 時空防禦檢查：如果比最早的歷史還要早，代表這家公司「在此時代尚未上市」
                                Object firstRow = hist.get(0);
                                if (firstRow instanceof com.stockbucks.core.stockhistory.StockData) {
                                    String firstAvailDate = ((com.stockbucks.core.stockhistory.StockData) firstRow).getDate().replace("/", "-").trim();
                                    if (targetIndex == -1 && currentSimDate.compareTo(firstAvailDate) < 0) {
                                        isCompanyExistInThisEra = false;
                                    }
                                }

                                // 3. 如果已上市但碰上休市日，則往前尋找最近一個交易日
                                if (isCompanyExistInThisEra && targetIndex == -1) {
                                    for (int i = hist.size() - 1; i >= 0; i--) {
                                        Object dataRow = hist.get(i);
                                        if (dataRow instanceof com.stockbucks.core.stockhistory.StockData) {
                                            String histDate = ((com.stockbucks.core.stockhistory.StockData) dataRow).getDate().replace("/", "-").trim();
                                            if (histDate.compareTo(currentSimDate) <= 0) {
                                                targetIndex = i;
                                                break;
                                            }
                                        }
                                    }
                                }

                                // 4. 撈出數據並計算相較於前一天的漲跌幅
                                if (targetIndex >= 0) {
                                    com.stockbucks.core.stockhistory.StockData currentDay = (com.stockbucks.core.stockhistory.StockData) hist.get(targetIndex);
                                    realPrice = currentDay.getClose();

                                    if (targetIndex > 0) {
                                        Object prevRow = hist.get(targetIndex - 1);
                                        if (prevRow instanceof com.stockbucks.core.stockhistory.StockData) {
                                            double prevClose = ((com.stockbucks.core.stockhistory.StockData) prevRow).getClose();
                                            if (prevClose > 0) {
                                                changePercent = ((realPrice - prevClose) / prevClose) * 100;
                                            }
                                        }
                                    }
                                } else {
                                    isCompanyExistInThisEra = false;
                                }
                            } else {
                                isCompanyExistInThisEra = false;
                            }
                            } // end if (currentSimDate != null)
                        }

                        // 傳遞給 UI 執行緒刷新
                        final double finalPrice = realPrice;
                        final double finalPercent = changePercent;
                        final boolean finalShowCard = isCompanyExistInThisEra;

                        final String finalTitle = detectedName.equals(targetStockId)
                                ? targetStockId
                                : detectedName + " (" + targetStockId + ")";

                        Platform.runLater(() -> {
                            //如果這家公司在當前時空不存在，直接中斷不顯示
                            if (!finalShowCard) {
                                cardContainer.setVisible(false);
                                cardContainer.setManaged(false);
                                return;
                            }

                            cardContainer.setVisible(true);
                            cardContainer.setManaged(true);

                            lblName.setText(finalTitle);
                            lblPrice.setText(String.format("$%,.2f", finalPrice));
                            lblPercent.setText(String.format("%s%.2f%%", finalPercent >= 0 ? "+" : "", finalPercent));

                            if (finalPercent > 0) {
                                lblPrice.setStyle("-fx-text-fill: #ea4335; -fx-font-size: 24px; -fx-font-weight: bold;");
                                lblPercent.setStyle("-fx-text-fill: #ea4335;");
                            } else if (finalPercent < 0) {
                                lblPrice.setStyle("-fx-text-fill: #34a853; -fx-font-size: 24px; -fx-font-weight: bold;");
                                lblPercent.setStyle("-fx-text-fill: #34a853;");
                            } else {
                                lblPrice.setStyle("-fx-text-fill: #adbac7; -fx-font-size: 24px; -fx-font-weight: bold;");
                                lblPercent.setStyle("-fx-text-fill: #adbac7;");
                            }
                        });

                    } catch (Exception ex) {
                        Platform.runLater(() -> lblName.setText(stockInput + " (載入失敗)"));
                    }
                }).start();

                // 點擊字卡本體只切換主股票；進入交易由上方按鈕控制。
                card.setOnMouseClicked(e -> {
                    if (this.marketMode == com.stockbucks.core.simulation.MarketMode.REALTIME) {
                        recordRealtimeBrowse(stockInput, 3.0, true);
                        loadRealtimeMarketPreview(stockInput, true);
                        return;
                    }
                    setPrimaryStock(stockInput, true);
                    refreshWatchlistTabs();
                });
            }

            scrollPane.setContent(grid);
            tab.setContent(scrollPane);
            marketTabPane.getTabs().add(tab);

            // 恢復原本選取的分頁焦點
            if (tabName.equals(selectedTabName)) {
                marketTabPane.getSelectionModel().select(tab);
            }
        }

        // 2. 建立最後一頁：特殊「+」號按鈕分頁
        Tab addTab = new Tab("＋");
        marketTabPane.getTabs().add(addTab);

        marketTabPane.getSelectionModel().selectedItemProperty().removeListener(this::watchlistTabChangeListener);
        marketTabPane.getSelectionModel().selectedItemProperty().addListener(this::watchlistTabChangeListener);

        // 監聽分頁切換事件：當點到「＋」號時，觸發新增分頁對話框
        for (Tab t : marketTabPane.getTabs()) {
            if (t.getText().equals(selectedTabName)) {
                marketTabPane.getSelectionModel().select(t);
                break;
            }
        }
    }

    private void watchlistTabChangeListener(javafx.beans.value.ObservableValue<? extends Tab> observable, Tab oldTab, Tab newTab) {
        if (newTab != null && "＋".equals(newTab.getText())) {
            Platform.runLater(() -> handleAddNewWatchlistPage());
        }
    }

    /**
     * 處理使用者點擊「＋」號新增並命名新分頁
     */
    private void handleAddNewWatchlistPage() {
        TextInputDialog dialog = new TextInputDialog("行動自選" + watchlistData.size());
        dialog.setTitle("新增自選股分頁");
        dialog.setHeaderText("建立專屬的股票投資清單");
        dialog.setContentText("請輸入新分頁的名稱:");
        dialog.getDialogPane().setStyle("-fx-background-color: #1c2128;");

        dialog.showAndWait().ifPresent(pageName -> {
            String trimmedName = pageName.trim();
            if (trimmedName.isEmpty() || trimmedName.equals("＋")) {
                showWarning("分頁名稱無效！");
                refreshWatchlistTabs(); // 跳回原分頁
                return;
            }
            if (watchlistData.containsKey(trimmedName)) {
                showWarning("分頁名稱已存在！");
                refreshWatchlistTabs();
                return;
            }

            // 新增空的分頁清單到資料結構中
            watchlistData.put(trimmedName, FXCollections.observableArrayList());

            // 重新渲染，並將焦點自動選中新建立的分頁
            marketTabPane.getSelectionModel().clearSelection();
            refreshWatchlistTabs();

            // 找到剛建好的分頁並選中它
            for (Tab t : marketTabPane.getTabs()) {
                if (t.getText().equals(trimmedName)) {
                    marketTabPane.getSelectionModel().select(t);
                    break;
                }
            }
        });

        // 如果使用者點取消，重整以確保焦點不會卡在「＋」上面
        if (!dialog.isShowing() && marketTabPane.getSelectionModel().getSelectedItem().getText().equals("＋")) {
            marketTabPane.getSelectionModel().select(0);
        }
    }

    private void showWarning(String msg) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }

    /**
     * ✨ 動態對接 User 數據，渲染仿國泰/富邦風格的圓餅圖資產面板
     */
    private void refreshAssetView() {
        if (assetViewComponent != null) {
            assetViewComponent.refresh();
        }
    }

    public void refreshHistoryAndSettlementUI() {
        refreshAssetView();
    }

    public static void startApp(String[] args) {
        launch(args);
    }
}
