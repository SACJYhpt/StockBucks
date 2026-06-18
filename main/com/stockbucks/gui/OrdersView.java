package com.stockbucks.gui;

import atlantafx.base.theme.Styles;
import com.stockbucks.core.simulation.Order;
import com.stockbucks.core.simulation.TradeRecord;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public final class OrdersView {
    private final ObservableList<TradeRecord> records;
    private final ObservableList<Order> orders;
    private final VBox root = new VBox(15);
    private final TableView<TradeRecord> historyTable = new TableView<>();
    private final TableView<Order> activeOrderTable = new TableView<>();
    private final VBox emptyPlaceholder = new VBox(10);

    public OrdersView(ObservableList<TradeRecord> records, ObservableList<Order> orders) {
        this.records = records;
        this.orders = orders;
        build();
    }

    public VBox getRoot() {
        return root;
    }

    public TableView<TradeRecord> getHistoryTable() {
        return historyTable;
    }

    public TableView<Order> getActiveOrderTable() {
        return activeOrderTable;
    }

    public void refreshVisibility() {
        boolean empty = orders == null || orders.isEmpty();
        emptyPlaceholder.setVisible(empty);
        emptyPlaceholder.setManaged(empty);
        activeOrderTable.setVisible(!empty);
        activeOrderTable.setManaged(!empty);
    }

    private void build() {
        root.setPadding(new Insets(15));
        Label title = new Label("歷史成交與委託明細");
        title.getStyleClass().add(Styles.TITLE_2);
        TabPane tabs = new TabPane(
                new Tab("現存委託", activeOrdersPane()),
                new Tab("歷史成交", historyPane()),
                new Tab("股票說明", guidePane())
        );
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs, Priority.ALWAYS);
        root.getChildren().addAll(title, new Separator(), tabs);
        setupHistoryTable();
        setupActiveOrderTable();
        refreshVisibility();
    }

    private VBox activeOrdersPane() {
        VBox pane = contentPane();
        emptyPlaceholder.setAlignment(Pos.CENTER);
        emptyPlaceholder.setPadding(new Insets(50));
        Label icon = new Label("💤");
        icon.setStyle("-fx-font-size: 40px;");
        Label text = new Label("目前沒有進行中的委託單");
        text.setStyle("-fx-text-fill: #8b949e;");
        emptyPlaceholder.getChildren().addAll(icon, text);
        VBox.setVgrow(activeOrderTable, Priority.ALWAYS);
        pane.getChildren().addAll(emptyPlaceholder, activeOrderTable);
        return pane;
    }

    private VBox historyPane() {
        VBox pane = contentPane();
        VBox.setVgrow(historyTable, Priority.ALWAYS);
        pane.getChildren().add(historyTable);
        return pane;
    }

    private VBox guidePane() {
        VBox pane = contentPane();
        Label text = new Label(
                "股票代號：目前交易或委託使用的股票代碼。\n"
                        + "委託限價：送出買進或賣出時指定的價格。\n"
                        + "委託股數：本次委託的股數。\n"
                        + "狀態：PENDING 等待成交，FILLED 已成交，INVALID 跨日失效。");
        text.setWrapText(true);
        text.setStyle("-fx-text-fill: #adbac7;");
        pane.getChildren().add(text);
        return pane;
    }

    @SuppressWarnings("unchecked")
    private void setupHistoryTable() {
        TableColumn<TradeRecord, String> date = propertyColumn("日期", "date");
        TableColumn<TradeRecord, String> time = propertyColumn("時間", "time");
        TableColumn<TradeRecord, String> stock = propertyColumn("股票代號", "stockID");
        TableColumn<TradeRecord, String> type = propertyColumn("類型", "type");
        type.setCellFactory(column -> coloredTypeCell());
        TableColumn<TradeRecord, Double> price = propertyColumn("成交價", "price");
        TableColumn<TradeRecord, Integer> shares = propertyColumn("股數", "shares");
        TableColumn<TradeRecord, Double> total = propertyColumn("結算金額", "totalCost");
        historyTable.getColumns().addAll(date, time, stock, type, price, shares, total);
        historyTable.setItems(records);
        historyTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
    }

    @SuppressWarnings("unchecked")
    private void setupActiveOrderTable() {
        TableColumn<Order, String> date = propertyColumn("委託日期", "date");
        TableColumn<Order, String> time = propertyColumn("時間", "time");
        TableColumn<Order, String> stock = propertyColumn("股票代號", "stockID");
        TableColumn<Order, Boolean> type = propertyColumn("類型", "buy");
        type.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(Boolean buy, boolean empty) {
                super.updateItem(buy, empty);
                setText(empty || buy == null ? null : buy ? "買入" : "賣出");
                setStyle(empty || buy == null ? ""
                        : buy ? "-fx-text-fill: #FF3B30; -fx-font-weight: bold;"
                        : "-fx-text-fill: #34C759; -fx-font-weight: bold;");
            }
        });
        TableColumn<Order, Double> price = propertyColumn("委託限價", "limitPrice");
        TableColumn<Order, Integer> shares = propertyColumn("委託股數", "shares");
        TableColumn<Order, Order.OrderStatus> status = propertyColumn("狀態", "status");
        status.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(Order.OrderStatus value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : value.toString());
                setStyle(switch (empty || value == null ? Order.OrderStatus.CANCELLED : value) {
                    case FILLED -> "-fx-text-fill: #007AFF; -fx-font-weight: bold;";
                    case PENDING -> "-fx-text-fill: #FF9500; -fx-font-weight: bold;";
                    case FAILED -> "-fx-text-fill: #ff0d00; -fx-font-weight: bold;";
                    default -> "-fx-text-fill: #8E8E93;";
                });
            }
        });
        activeOrderTable.getColumns().addAll(date, time, stock, type, price, shares, status);
        activeOrderTable.setItems(orders);
        activeOrderTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
    }

    private <S, T> TableColumn<S, T> propertyColumn(String title, String property) {
        TableColumn<S, T> column = new TableColumn<>(title);
        column.setCellValueFactory(new PropertyValueFactory<>(property));
        return column;
    }

    private TableCell<TradeRecord, String> coloredTypeCell() {
        return new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                setStyle(empty || value == null ? ""
                        : value.contains("買入") ? "-fx-text-fill: #FF3B30; -fx-font-weight: bold;"
                        : value.contains("賣出") ? "-fx-text-fill: #34C759; -fx-font-weight: bold;" : "");
            }
        };
    }

    private VBox contentPane() {
        VBox pane = new VBox(10);
        pane.setPadding(new Insets(10));
        return pane;
    }
}
