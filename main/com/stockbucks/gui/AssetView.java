package com.stockbucks.gui;

import atlantafx.base.theme.Styles;
import com.stockbucks.core.simulation.Order;
import com.stockbucks.core.simulation.SettlementManager;
import com.stockbucks.core.simulation.StockHoldings;
import com.stockbucks.core.simulation.TradingEngine;
import com.stockbucks.core.simulation.User;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

public final class AssetView {
    private final Supplier<User> userSupplier;
    private final Supplier<TradingEngine> engineSupplier;
    private final Supplier<String> stockIdSupplier;
    private final DoubleSupplier priceSupplier;
    private final Window owner;
    private final Consumer<String> notifier;
    private final VBox root = new VBox(15);

    public AssetView(Supplier<User> userSupplier,
                     Supplier<TradingEngine> engineSupplier,
                     Supplier<String> stockIdSupplier,
                     DoubleSupplier priceSupplier,
                     Window owner,
                     Consumer<String> notifier) {
        this.userSupplier = userSupplier;
        this.engineSupplier = engineSupplier;
        this.stockIdSupplier = stockIdSupplier;
        this.priceSupplier = priceSupplier;
        this.owner = owner;
        this.notifier = notifier;
        root.setPadding(new Insets(15));
        refresh();
    }

    public VBox getRoot() {
        return root;
    }

    public void refresh() {
        User user = userSupplier.get();
        if (user == null) {
            return;
        }
        root.getChildren().clear();
        Label title = new Label("我的帳務資產總覽");
        title.getStyleClass().add(Styles.TITLE_2);
        TabPane tabs = new TabPane(
                tab("未實現資產", holdingsPane(user)),
                tab("已實現損益", realizedPane(user)),
                tab("銀行與交割", settlementPane(user)),
                tab("歷史對帳", statementPane())
        );
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs, Priority.ALWAYS);
        root.getChildren().addAll(title, new Separator(), tabs);
    }

    private VBox holdingsPane(User user) {
        VBox pane = contentPane();
        String currentStockId = stockIdSupplier.get();
        double currentPrice = priceSupplier.getAsDouble();
        double totalValue = user.getTotalPresentValue(currentStockId, currentPrice);
        double totalCost = user.getHolding().values().stream()
                .mapToDouble(StockHoldings::getTotalCost)
                .sum();
        double profit = totalValue - totalCost;

        Label value = new Label(String.format("庫存總現值  $ %,.2f", totalValue));
        value.setStyle("-fx-font-size: 26px; -fx-font-weight: bold;");
        Label pnl = new Label(String.format(
                "成本 $ %,.2f｜未實現損益 %s$ %,.2f (%.2f%%)",
                totalCost, profit >= 0 ? "+" : "", profit,
                totalCost <= 0 ? 0 : profit / totalCost * 100));
        pnl.setStyle(profit >= 0 ? "-fx-text-fill: #da3633;" : "-fx-text-fill: #2da44e;");

        TableView<StockHoldings> table = new TableView<>();
        TableColumn<StockHoldings, String> id = textColumn("股票", item -> item.getStockID());
        TableColumn<StockHoldings, String> shares = textColumn(
                "股數", item -> String.format("%,d", item.getQuantity()));
        TableColumn<StockHoldings, String> cost = textColumn(
                "成本", item -> String.format("$ %,.2f", item.getTotalCost()));
        TableColumn<StockHoldings, String> average = textColumn(
                "均價", item -> String.format("$ %,.2f",
                        item.getQuantity() <= 0 ? 0 : item.getTotalCost() / item.getQuantity()));
        table.getColumns().addAll(id, shares, cost, average);
        table.setItems(FXCollections.observableArrayList(user.getHolding().values()));
        table.setPlaceholder(new Label("目前沒有庫存"));
        VBox.setVgrow(table, Priority.ALWAYS);
        pane.getChildren().addAll(value, pnl, table);
        return pane;
    }

    private VBox realizedPane(User user) {
        VBox pane = contentPane();
        double realized = user.getRealizedProfit();
        Label value = new Label(String.format("%s$ %,.2f", realized >= 0 ? "+" : "", realized));
        value.setStyle("-fx-font-size: 32px; -fx-font-weight: bold;"
                + (realized >= 0 ? " -fx-text-fill: #da3633;" : " -fx-text-fill: #2da44e;"));
        pane.getChildren().addAll(new Label("累積已實現損益"), value,
                help("已賣出持股扣除成本、手續費與證交稅後的損益。"));
        return pane;
    }

    private VBox settlementPane(User user) {
        VBox pane = contentPane();
        Label cash = new Label(String.format("可用現金  $ %,.2f", user.getCash()));
        cash.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #2da44e;");
        TableView<SettlementManager.Settlement> table = new TableView<>();
        table.getColumns().addAll(
                textColumn("交割日期", SettlementManager.Settlement::getDate),
                textColumn("扣／入帳金額", item -> String.format("%s$ %,.2f",
                        item.getPrice() >= 0 ? "+" : "", item.getPrice()))
        );
        table.setItems(FXCollections.observableArrayList(
                user.getSettlementManager().getSettlementQueue()));
        table.setPlaceholder(new Label("目前沒有待交割款項"));
        VBox.setVgrow(table, Priority.ALWAYS);
        pane.getChildren().addAll(cash, new Label("T+1 / T+2 交割排程"), table);
        return pane;
    }

    private VBox statementPane() {
        VBox pane = contentPane();
        TradingEngine engine = engineSupplier.get();
        List<Order> orders = engine == null ? List.of() : engine.getHistoryOrders();
        Label count = new Label("現有紀錄：" + orders.size() + " 筆");
        Button export = new Button("匯出 TXT");
        Button exportAndClear = new Button("匯出並清空");
        export.setOnAction(event -> exportOrders(orders, false));
        exportAndClear.setOnAction(event -> exportOrders(orders, true));

        TableView<Order> table = new TableView<>();
        table.getColumns().addAll(
                textColumn("日期", Order::getDate),
                textColumn("時間", Order::getTime),
                textColumn("股票", Order::getStockID),
                textColumn("類型", item -> item.isBuy() ? "買入" : "賣出"),
                textColumn("委託價", item -> String.format("%.2f", item.getLimitPrice())),
                textColumn("股數", item -> String.format("%,d", item.getShares())),
                textColumn("狀態", item -> item.getStatus().toString()),
                textColumn("交割淨額", item -> String.format("$ %,.2f", item.getTotalSettlementAmount()))
        );
        table.setItems(FXCollections.observableArrayList(orders));
        table.setPlaceholder(new Label("尚無跨日歷史對帳紀錄"));
        VBox.setVgrow(table, Priority.ALWAYS);
        pane.getChildren().addAll(new javafx.scene.layout.HBox(8, count, export, exportAndClear), table);
        return pane;
    }

    private void exportOrders(List<Order> orders, boolean clearAfterExport) {
        if (orders == null || orders.isEmpty()) {
            notifier.accept("沒有可匯出的歷史委託。");
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("儲存 StockBucks 交易對帳單");
        chooser.setInitialFileName("StockBucks-statement.txt");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("文字明細檔", "*.txt"));
        File target = chooser.showSaveDialog(owner);
        if (target == null) {
            return;
        }
        try (PrintWriter writer = new PrintWriter(target, java.nio.charset.StandardCharsets.UTF_8)) {
            writer.println("StockBucks 交易對帳單");
            writer.println("日期\t時間\t股票\t類型\t價格\t股數\t狀態\t手續費\t證交稅\t交割淨額");
            for (Order order : orders) {
                writer.printf("%s\t%s\t%s\t%s\t%.2f\t%d\t%s\t%d\t%d\t%.2f%n",
                        order.getDate(), order.getTime(), order.getStockID(),
                        order.isBuy() ? "買入" : "賣出", order.getLimitPrice(), order.getShares(),
                        order.getStatus(), order.getCommission(), order.getTax(),
                        order.getTotalSettlementAmount());
            }
            if (clearAfterExport) {
                orders.clear();
            }
            notifier.accept("成功匯出至：" + target.getName());
            refresh();
        } catch (IOException exception) {
            notifier.accept("匯出失敗：" + exception.getMessage());
        }
    }

    private <T> TableColumn<T, String> textColumn(String title,
                                                   java.util.function.Function<T, String> mapper) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new SimpleStringProperty(mapper.apply(data.getValue())));
        return column;
    }

    private Tab tab(String title, VBox content) {
        return new Tab(title, content);
    }

    private VBox contentPane() {
        VBox pane = new VBox(12);
        pane.setPadding(new Insets(15));
        return pane;
    }

    private Label help(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setStyle("-fx-text-fill: #8b949e;");
        return label;
    }
}
