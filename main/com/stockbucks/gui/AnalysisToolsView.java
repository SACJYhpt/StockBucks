package com.stockbucks.gui;

import atlantafx.base.theme.Styles;
import com.stockbucks.core.analysis.AlertRule;
import com.stockbucks.core.analysis.MarketScreener;
import com.stockbucks.core.analysis.PerformanceTracker;
import com.stockbucks.core.analysis.TechnicalIndicatorService;
import com.stockbucks.core.analysis.TradeNote;
import com.stockbucks.core.stockhistory.StockData;
import com.stockbucks.data.DataHub;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.layout.*;
import javafx.scene.text.Font;

import java.util.List;
import java.util.function.Supplier;

public final class AnalysisToolsView {
    private static final String FONT_FAMILY = "Microsoft JhengHei UI";
    private static final String BASE_STYLE = "-fx-font-family: '" + FONT_FAMILY
            + "'; -fx-font-size: 13px;";
    private static final String SUMMARY_STYLE = BASE_STYLE + " -fx-text-fill: #c9d1d9;";
    private static final String MUTED_STYLE = "-fx-font-family: '" + FONT_FAMILY
            + "'; -fx-font-size: 12px; -fx-text-fill: #8b949e;";
    private final DataHub dataHub;
    private final Supplier<String> stockIdSupplier;
    private final Supplier<List<StockData>> historySupplier;
    private final List<AlertRule> alertRules;
    private final PerformanceTracker performanceTracker;
    private final List<TradeNote> tradeNotes;
    private final Supplier<String> marketDateSupplier;
    private final BorderPane root = new BorderPane();
    private final Label indicatorSummary = new Label();
    private final Label performanceSummary = new Label();
    private final ListView<AlertRule> alertList = new ListView<>();
    private final ListView<TradeNote> noteList = new ListView<>();
    private final TextArea screenerResults = new TextArea();
    private final NumberAxis candleXAxis = new NumberAxis();
    private final NumberAxis candleYAxis = new NumberAxis();
    private final CandleStickChart candleChart = new CandleStickChart(candleXAxis, candleYAxis);

    public AnalysisToolsView(DataHub dataHub,
                             Supplier<String> stockIdSupplier,
                             Supplier<List<StockData>> historySupplier,
                             List<AlertRule> alertRules,
                             PerformanceTracker performanceTracker,
                             List<TradeNote> tradeNotes,
                             Supplier<String> marketDateSupplier) {
        this.dataHub = dataHub;
        this.stockIdSupplier = stockIdSupplier;
        this.historySupplier = historySupplier;
        this.alertRules = alertRules;
        this.performanceTracker = performanceTracker;
        this.tradeNotes = tradeNotes;
        this.marketDateSupplier = marketDateSupplier;
        build();
    }

    public BorderPane getRoot() {
        return root;
    }

    public void refresh() {
        refreshIndicators();
        refreshAlerts();
        refreshPerformance();
    }

    private void build() {
        root.setPadding(new Insets(15));
        root.setStyle("-fx-background-color: #22272e; " + BASE_STYLE);
        Label title = new Label("市場分析工具");
        title.getStyleClass().add(Styles.TITLE_2);
        BorderPane.setMargin(title, new Insets(0, 0, 12, 0));
        root.setTop(title);

        TabPane tabs = new TabPane(
                tab("技術指標", createIndicatorsPane()),
                tab("市場篩選", createScreenerPane()),
                tab("條件警示", createAlertPane()),
                tab("交易筆記", createJournalPane()),
                tab("歷史績效", createPerformancePane())
        );
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.setStyle(BASE_STYLE);
        root.setCenter(tabs);
        refresh();
    }

    private VBox createIndicatorsPane() {
        VBox pane = contentPane();
        indicatorSummary.setWrapText(true);
        indicatorSummary.setStyle(SUMMARY_STYLE);
        candleChart.setPrefHeight(320);
        candleChart.setLegendVisible(false);
        candleXAxis.setForceZeroInRange(false);
        candleYAxis.setForceZeroInRange(false);
        candleXAxis.setTickLabelFont(Font.font(FONT_FAMILY, 12));
        candleYAxis.setTickLabelFont(Font.font(FONT_FAMILY, 12));
        Button refresh = new Button("重新計算");
        refresh.setOnAction(event -> refreshIndicators());
        pane.getChildren().addAll(
                help("使用目前模式可見的行情計算，不會在歷史重播中讀取未來資料。"),
                candleChart,
                refresh,
                indicatorSummary
        );
        return pane;
    }

    private VBox createScreenerPane() {
        VBox pane = contentPane();
        ComboBox<MarketScreener.Metric> metricBox = new ComboBox<>();
        metricBox.getItems().addAll(MarketScreener.Metric.values());
        metricBox.setValue(MarketScreener.Metric.GAINERS);
        Spinner<Integer> limitSpinner = new Spinner<>(5, 50, 15, 5);
        Button run = new Button("掃描全市場");
        run.getStyleClass().add(Styles.ACCENT);
        HBox controls = new HBox(8, new Label("排序"), metricBox, new Label("筆數"), limitSpinner, run);
        screenerResults.setEditable(false);
        screenerResults.setWrapText(false);
        screenerResults.setStyle(BASE_STYLE);
        VBox.setVgrow(screenerResults, Priority.ALWAYS);
        run.setOnAction(event -> runScreener(metricBox.getValue(), limitSpinner.getValue(), run));
        pane.getChildren().addAll(
                help("依官方／已設定資料來源取得全市場日行情，可看漲跌、量能、成交金額與波動率。"),
                controls,
                screenerResults
        );
        return pane;
    }

    private VBox createAlertPane() {
        VBox pane = contentPane();
        TextField stockId = new TextField();
        stockId.setPromptText("股票代號");
        stockId.setPrefWidth(110);
        ComboBox<AlertRule.Type> typeBox = new ComboBox<>();
        typeBox.getItems().addAll(AlertRule.Type.values());
        typeBox.setValue(AlertRule.Type.PRICE_ABOVE);
        TextField threshold = new TextField();
        threshold.setPromptText("門檻");
        threshold.setPrefWidth(100);
        Button add = new Button("新增警示");
        Button remove = new Button("刪除選取");
        HBox controls = new HBox(8, stockId, typeBox, threshold, add, remove);

        alertList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(AlertRule item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null
                        : "%s｜%s｜門檻 %.2f".formatted(item.stockId(), item.type(), item.threshold()));
            }
        });
        alertList.setStyle(BASE_STYLE);
        VBox.setVgrow(alertList, Priority.ALWAYS);
        add.setOnAction(event -> {
            try {
                String id = stockId.getText().isBlank() ? stockIdSupplier.get() : stockId.getText().trim();
                alertRules.add(AlertRule.create(id, typeBox.getValue(), Double.parseDouble(threshold.getText())));
                threshold.clear();
                refreshAlerts();
            } catch (NumberFormatException exception) {
                threshold.setPromptText("請輸入數字");
                threshold.clear();
            }
        });
        remove.setOnAction(event -> {
            AlertRule selected = alertList.getSelectionModel().getSelectedItem();
            if (selected != null) {
                alertRules.removeIf(rule -> rule.id().equals(selected.id()));
                refreshAlerts();
            }
        });
        pane.getChildren().addAll(
                help("即時模式每次報價、歷史模式每日收盤時都會檢查；警示觸發後顯示通知。"),
                controls,
                alertList
        );
        return pane;
    }

    private VBox createPerformancePane() {
        VBox pane = contentPane();
        performanceSummary.setWrapText(true);
        performanceSummary.setStyle(SUMMARY_STYLE);
        Button refresh = new Button("更新績效");
        refresh.setOnAction(event -> refreshPerformance());
        pane.getChildren().addAll(
                help("歷史模式每日收盤記錄資產，並與目前主股票的買進持有報酬比較。"),
                refresh,
                performanceSummary
        );
        return pane;
    }

    private VBox createJournalPane() {
        VBox pane = contentPane();
        TextArea note = new TextArea();
        note.setPromptText("記錄進場理由、風險、預期與事後檢討...");
        note.setPrefRowCount(3);
        note.setStyle(BASE_STYLE);
        Button add = new Button("新增筆記");
        Button remove = new Button("刪除選取");
        add.setOnAction(event -> {
            if (!note.getText().isBlank()) {
                tradeNotes.add(TradeNote.create(
                        stockIdSupplier.get(), marketDateSupplier.get(), note.getText()));
                note.clear();
                refreshJournal();
            }
        });
        remove.setOnAction(event -> {
            TradeNote selected = noteList.getSelectionModel().getSelectedItem();
            if (selected != null) {
                tradeNotes.removeIf(item -> item.id().equals(selected.id()));
                refreshJournal();
            }
        });
        noteList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(TradeNote item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null
                        : "%s｜%s｜%s".formatted(item.marketDate(), item.stockId(), item.text()));
                setWrapText(true);
            }
        });
        noteList.setStyle(BASE_STYLE);
        VBox.setVgrow(noteList, Priority.ALWAYS);
        pane.getChildren().addAll(
                help("筆記會跟著存檔保存，可用來比較當時理由與後續結果。"),
                note,
                new HBox(8, add, remove),
                noteList
        );
        refreshJournal();
        return pane;
    }

    private void refreshIndicators() {
        List<StockData> history = safeHistory();
        TechnicalIndicatorService.IndicatorSnapshot value =
                TechnicalIndicatorService.analyze(history);
        String provider = dataHub.getLastStockProviderUsed();
        String fallback = dataHub.getLastStockFallbackReason();
        indicatorSummary.setText(String.format(
                "%s｜可見資料 %d 筆｜來源 %s%n%s%n%n現價      %,.2f%nMA5       %,.2f%nMA20      %,.2f%nMA60      %,.2f%n"
                        + "RSI(14)   %.2f%nMACD      %.3f%nSignal    %.3f%n柱狀值     %.3f%n量比       %.2f",
                stockIdSupplier.get(), history.size(),
                provider == null || provider.isBlank() ? "尚無" : provider,
                fallback == null || fallback.isBlank() ? "" : "備援：" + fallback,
                value.price(), value.sma5(), value.sma20(),
                value.sma60(), value.rsi14(), value.macd(), value.macdSignal(),
                value.macdHistogram(), value.volumeRatio()
        ));
        renderCandles(history);
    }

    private void runScreener(MarketScreener.Metric metric, int limit, Button button) {
        button.setDisable(true);
        screenerResults.setText("正在取得全市場行情...");
        Thread worker = new Thread(() -> {
            try {
                List<MarketScreener.ScreenResult> results =
                        new MarketScreener().screen(dataHub.fetchAllStocksDailyMarket(), metric, limit);
                StringBuilder text = new StringBuilder();
                text.append(String.format("%-8s %-12s %10s %9s %14s %9s%n",
                        "代號", "名稱", "收盤", "漲跌%", "成交量", "波動%"));
                for (MarketScreener.ScreenResult row : results) {
                    text.append(String.format("%-8s %-12s %10.2f %9.2f %14d %9.2f%n",
                            row.stockId(), row.stockName(), row.close(), row.changeRate(),
                            row.volume(), row.volatility()));
                }
                Platform.runLater(() -> screenerResults.setText(
                        results.isEmpty() ? "目前資料來源沒有回傳全市場行情。" : text.toString()));
            } catch (RuntimeException exception) {
                Platform.runLater(() -> screenerResults.setText("市場掃描失敗：" + exception.getMessage()));
            } finally {
                Platform.runLater(() -> button.setDisable(false));
            }
        }, "market-screener");
        worker.setDaemon(true);
        worker.start();
    }

    private void refreshAlerts() {
        alertList.setItems(FXCollections.observableArrayList(alertRules));
    }

    private void refreshPerformance() {
        PerformanceTracker.PerformanceReport report = performanceTracker.report();
        performanceSummary.setText(report.observations() == 0
                ? "尚無績效資料。請在歷史模式完成至少一個交易日。"
                : String.format(
                        "觀察日數       %d%n策略總報酬     %.2f%%%n基準總報酬     %.2f%%%n超額報酬       %.2f%%%n"
                                + "最大回撤       %.2f%%%n年化波動率     %.2f%%%nSharpe Ratio  %.2f%n正報酬日比率   %.2f%%",
                        report.observations(), report.totalReturn() * 100,
                        report.benchmarkReturn() * 100,
                        (report.totalReturn() - report.benchmarkReturn()) * 100,
                        report.maxDrawdown() * 100, report.annualizedVolatility() * 100,
                        report.sharpeRatio(), report.positiveDayRate() * 100));
    }

    private void refreshJournal() {
        noteList.setItems(FXCollections.observableArrayList(
                tradeNotes.stream()
                        .sorted(java.util.Comparator.comparing(TradeNote::createdAt).reversed())
                        .toList()));
    }

    private List<StockData> safeHistory() {
        List<StockData> history = historySupplier.get();
        return history == null ? List.of() : history;
    }

    private void renderCandles(List<StockData> history) {
        int start = Math.max(0, history.size() - 60);
        XYChart.Series<Number, Number> series = new XYChart.Series<>();
        double min = Double.MAX_VALUE;
        double max = 0;
        for (int i = start; i < history.size(); i++) {
            StockData row = history.get(i);
            if (row == null || row.getClose() <= 0) {
                continue;
            }
            XYChart.Data<Number, Number> point = new XYChart.Data<>(i - start, row.getClose());
            point.setExtraValue(new double[]{row.getOpen(), row.getClose(), row.getHigh(), row.getLow()});
            series.getData().add(point);
            min = Math.min(min, row.getLow());
            max = Math.max(max, row.getHigh());
        }
        candleChart.getData().setAll(series);
        candleXAxis.setAutoRanging(false);
        candleXAxis.setLowerBound(0);
        candleXAxis.setUpperBound(Math.max(1, series.getData().size()));
        candleXAxis.setTickUnit(Math.max(1, series.getData().size() / 8.0));
        if (min < Double.MAX_VALUE && max > min) {
            double padding = (max - min) * 0.08;
            candleYAxis.setAutoRanging(false);
            candleYAxis.setLowerBound(Math.max(0, min - padding));
            candleYAxis.setUpperBound(max + padding);
            candleYAxis.setTickUnit(Math.max(0.01, (max - min) / 8));
        }
    }

    private Tab tab(String title, Region content) {
        Tab tab = new Tab(title, content);
        return tab;
    }

    private VBox contentPane() {
        VBox pane = new VBox(12);
        pane.setPadding(new Insets(15));
        return pane;
    }

    private Label help(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setStyle(MUTED_STYLE);
        return label;
    }
}
