package com.stockbucks.gui;

import atlantafx.base.theme.Styles;
import com.stockbucks.core.simulation.MarketMode;
import com.stockbucks.core.simulation.User;
import com.stockbucks.other.SaveData;
import com.stockbucks.other.SaveManager;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WelcomeUI {
    private final Map<String, SaveData> saveDataCache = new HashMap<>();
    private final Stage stage;
    private final StackPane rootContainer;
    private VBox mainMenuRoot;

    public WelcomeUI(Stage stage) {
        this.stage = stage;
        this.rootContainer = new StackPane();
        initUI();
    }

    private void initUI() {
        ImageView backgroundView = new ImageView();
        try {
            String imagePath = getClass().getResource("stonks-meme.gif").toExternalForm();
            backgroundView.setImage(new Image(imagePath));
        } catch (Exception e) {
            System.out.println("暫時找不到 GIF 背景圖，將使用純色備用背景。");
        }

        backgroundView.fitWidthProperty().bind(stage.widthProperty());
        backgroundView.fitHeightProperty().bind(stage.heightProperty());
        backgroundView.setPreserveRatio(false);

        this.mainMenuRoot = createMainMenu();

        rootContainer.setStyle("-fx-background-color: #1c2128;");
        rootContainer.getChildren().addAll(backgroundView, mainMenuRoot);
    }

    public void show() {
        javafx.application.Application.setUserAgentStylesheet(new atlantafx.base.theme.PrimerDark().getUserAgentStylesheet());
        Scene scene = new Scene(rootContainer, 600, 450);
        stage.setScene(scene);
        stage.setTitle("StockBucks 模擬交易系統");
        stage.show();
        Platform.runLater(rootContainer::requestFocus);
    }

    private VBox createMainMenu() {
        VBox root = new VBox(25);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(50));
        root.setStyle("-fx-background-color: rgba(28, 33, 40, 0.75);");

        Label titleLabel = new Label("StockBucks");
        titleLabel.getStyleClass().add(Styles.TITLE_1);
        titleLabel.setStyle("-fx-text-fill: #adbac7; -fx-font-size: 36px; -fx-font-weight: bold;");

        Label subTitle = new Label("擬真股票交易與策略模擬工具");
        subTitle.getStyleClass().add(Styles.TEXT_MUTED);

        root.getChildren().addAll(
                titleLabel,
                subTitle,
                createModeButton("即時工具模式", MarketMode.REALTIME, Styles.ACCENT),
                createModeButton("歷史模擬模式", MarketMode.HISTORY, Styles.SUCCESS, Styles.BUTTON_OUTLINED),
                createModeButton("單機 AI 遊戲模式", MarketMode.AI_RANDOM, Styles.BUTTON_OUTLINED),
                createGuideButton()
        );
        return root;
    }

    private Button createModeButton(String title, MarketMode mode, String... styleClasses) {
        Button button = new Button(title);
        button.getStyleClass().add(Styles.LARGE);
        button.getStyleClass().addAll(styleClasses);
        button.setPrefWidth(250);
        button.setAlignment(Pos.CENTER);
        button.setOnAction(e -> handleModeSelected(mode));
        return button;
    }

    private Button createGuideButton() {
        Button button = new Button("模式說明");
        button.getStyleClass().addAll(Styles.LARGE, Styles.BUTTON_OUTLINED);
        button.setPrefWidth(250);
        button.setAlignment(Pos.CENTER);
        button.setOnAction(e -> GuideDialog.showOperationGuide(stage));
        return button;
    }

    private void handleModeSelected(MarketMode mode) {
        List<String> saveFiles = SaveManager.getSaveFiles(mode);
        if (saveFiles.isEmpty()) {
            startNewMarket(mode);
            return;
        }
        switchToModeEntry(mode, saveFiles.size());
    }

    private void switchToModeEntry(MarketMode mode, int saveCount) {
        VBox root = new VBox(18);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(48));
        root.setStyle("-fx-background-color: rgba(28, 33, 40, 0.82);");

        Label title = new Label(mode.getDisplayName());
        title.getStyleClass().add(Styles.TITLE_2);
        title.setStyle("-fx-text-fill: #adbac7;");

        Label hint = new Label("此模式目前有 " + saveCount + " 個存檔。");
        hint.getStyleClass().add(Styles.TEXT_MUTED);

        Button newMarketBtn = new Button("開啟新市場");
        newMarketBtn.getStyleClass().addAll(Styles.LARGE, Styles.ACCENT);
        newMarketBtn.setPrefWidth(260);
        newMarketBtn.setOnAction(e -> startNewMarket(mode));

        Button loadArchiveBtn = new Button("開啟舊存檔");
        loadArchiveBtn.getStyleClass().addAll(Styles.LARGE, Styles.SUCCESS, Styles.BUTTON_OUTLINED);
        loadArchiveBtn.setPrefWidth(260);
        loadArchiveBtn.setOnAction(e -> switchToArchiveList(mode));

        Button backBtn = new Button("返回模式選擇");
        backBtn.getStyleClass().add(Styles.FLAT);
        backBtn.setOnAction(e -> setForeground(mainMenuRoot));

        root.getChildren().addAll(title, hint, newMarketBtn, loadArchiveBtn, backBtn);
        setForeground(root);
    }

    private void startNewMarket(MarketMode mode) {
        User newUser = new User();
        String entryTime = SaveData.nowText();
        SaveData newData = new SaveData(
                newUser,
                0,
                defaultSessionName(mode),
                mode,
                null,
                entryTime,
                newUser.getCash(),
                entryTime
        );
        enterMainApp(newData);
    }

    private String defaultSessionName(MarketMode mode) {
        if (mode == MarketMode.AI_RANDOM) {
            return "StockBucks玩家的新存檔";
        }
        return "StockBucks投資客";
    }

    private void switchToArchiveList(MarketMode mode) {
        saveDataCache.clear();
        List<String> saveFiles = SaveManager.getSaveFiles(mode);
        if (saveFiles.isEmpty()) {
            startNewMarket(mode);
            return;
        }

        VBox archiveRoot = new VBox(15);
        archiveRoot.setAlignment(Pos.CENTER);
        archiveRoot.setPadding(new Insets(30));
        archiveRoot.setStyle("-fx-background-color: rgba(28, 33, 40, 0.88);");

        Label headerLabel = new Label(mode.getDisplayName() + "存檔");
        headerLabel.getStyleClass().add(Styles.TITLE_3);
        headerLabel.setStyle("-fx-text-fill: #adbac7;");

        ListView<String> archiveListView = new ListView<>(FXCollections.observableArrayList(saveFiles));
        archiveListView.setPrefHeight(240);
        archiveListView.setMaxWidth(560);
        archiveListView.setCellFactory(param -> new ListCell<String>() {
            @Override
            protected void updateItem(String fileName, boolean empty) {
                super.updateItem(fileName, empty);
                if (empty || fileName == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }

                HBox row = new HBox(10);
                row.setAlignment(Pos.CENTER_LEFT);

                VBox textBox = new VBox(3);
                String displayName = fileName.replace(".dat", "");
                Label nameLabel = new Label(displayName);
                nameLabel.setStyle("-fx-text-fill: #bec0c1; -fx-font-weight: bold;");

                Label metaLabel = new Label("選取後載入完整存檔");
                metaLabel.setStyle("-fx-text-fill: #8b949e; -fx-font-size: 12px;");
                textBox.getChildren().addAll(nameLabel, metaLabel);

                Region spacer = new Region();
                HBox.setHgrow(spacer, Priority.ALWAYS);

                Label modeBadge = new Label(modeBadgeText(mode));
                modeBadge.setStyle(modeBadgeStyle(mode));

                row.getChildren().addAll(textBox, spacer, modeBadge);
                setGraphic(row);
            }
        });

        HBox btnBox = new HBox(15);
        btnBox.setAlignment(Pos.CENTER);

        Button backBtn = new Button("返回模式選單");
        backBtn.getStyleClass().add(Styles.FLAT);
        backBtn.setOnAction(e -> switchToModeEntry(mode, SaveManager.getSaveFiles(mode).size()));

        Button confirmLoadBtn = new Button("載入檔案");
        confirmLoadBtn.getStyleClass().add(Styles.SUCCESS);
        confirmLoadBtn.disableProperty().bind(archiveListView.getSelectionModel().selectedItemProperty().isNull());

        Button deleteBtn = new Button("刪除檔案");
        deleteBtn.getStyleClass().addAll(Styles.DANGER, Styles.BUTTON_OUTLINED);
        deleteBtn.disableProperty().bind(archiveListView.getSelectionModel().selectedItemProperty().isNull());

        confirmLoadBtn.setOnAction(e -> {
            String selectedFile = archiveListView.getSelectionModel().getSelectedItem();
            if (selectedFile == null) {
                return;
            }
            headerLabel.setText("正在載入 " + selectedFile + "...");
            archiveListView.setDisable(true);
            Thread loader = new Thread(() -> {
                SaveData loadedData = SaveManager.loadGame(mode, selectedFile);
                Platform.runLater(() -> {
                    if (loadedData != null) {
                        enterMainApp(loadedData);
                    } else {
                        archiveListView.setDisable(false);
                        headerLabel.setText(mode.getDisplayName() + "存檔");
                        showErrorAlert("損壞的存檔", "該存檔檔案可能已損壞，無法載入。");
                    }
                });
            }, "save-game-loader");
            loader.setDaemon(true);
            loader.start();
        });

        deleteBtn.setOnAction(e -> {
            String selectedFile = archiveListView.getSelectionModel().getSelectedItem();
            if (selectedFile != null && SaveManager.deleteGame(mode, selectedFile)) {
                archiveListView.getItems().remove(selectedFile);
                saveDataCache.remove(selectedFile);
            }
        });

        btnBox.getChildren().addAll(backBtn, confirmLoadBtn, deleteBtn);
        archiveRoot.getChildren().addAll(headerLabel, archiveListView, btnBox);
        setForeground(archiveRoot);
    }

    private SaveData cachedSave(MarketMode mode, String fileName) {
        return saveDataCache.computeIfAbsent(fileName, key -> SaveManager.loadGame(mode, key));
    }

    private String saveMetaText(MarketMode mode, SaveData saveData) {
        if (saveData == null) {
            return "無法讀取存檔資訊";
        }
        if (mode == MarketMode.AI_RANDOM) {
            return "存檔時間：" + saveData.getSavedAt();
        }
        return "入場時間：" + saveData.getEntryTime()
                + " | 初始金額：" + String.format("$%,.0f", saveData.getInitialCash());
    }

    private String modeBadgeText(MarketMode mode) {
        return switch (mode) {
            case REALTIME -> "即時";
            case HISTORY -> "歷史";
            case AI_RANDOM -> "遊戲";
        };
    }

    private String modeBadgeStyle(MarketMode mode) {
        return switch (mode) {
            case REALTIME -> "-fx-background-color: #388bfd; -fx-text-fill: white; -fx-padding: 2 8; -fx-background-radius: 4; -fx-font-size: 11px; -fx-font-weight: bold;";
            case HISTORY -> "-fx-background-color: #d29922; -fx-text-fill: #1c2128; -fx-padding: 2 8; -fx-background-radius: 4; -fx-font-size: 11px; -fx-font-weight: bold;";
            case AI_RANDOM -> "-fx-background-color: #56d364; -fx-text-fill: #1c2128; -fx-padding: 2 8; -fx-background-radius: 4; -fx-font-size: 11px; -fx-font-weight: bold;";
        };
    }

    private void enterMainApp(SaveData loadedData) {
        VBox loadingRoot = new VBox(20);
        loadingRoot.setAlignment(Pos.CENTER);
        loadingRoot.setPadding(new Insets(50));
        loadingRoot.setStyle("-fx-background-color: #1c2128;");

        Label lblStatus = new Label("正在初始化 " + loadedData.getMarketMode().getDisplayName() + "...");
        lblStatus.getStyleClass().add(Styles.TITLE_3);
        lblStatus.setStyle("-fx-text-fill: #9ba9b9;");

        ProgressBar progressBar = new ProgressBar(0.0);
        progressBar.setPrefWidth(350);
        progressBar.getStyleClass().add(Styles.SMALL);

        Label lblSubStatus = new Label("正在整理模式資料...");
        lblSubStatus.getStyleClass().add(Styles.TEXT_MUTED);
        lblSubStatus.setStyle("-fx-font-size: 12px;");

        loadingRoot.getChildren().addAll(lblStatus, progressBar, lblSubStatus);
        setForeground(loadingRoot);

        progressBar.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
        lblSubStatus.setText("模式：" + loadedData.getMarketMode().getDisplayName());
        Platform.runLater(() -> {
            MainApp mainApp = new MainApp();
            mainApp.setInitialSaveData(loadedData);
            try {
                mainApp.start(stage);
            } catch (Exception ex) {
                ex.printStackTrace();
                showErrorAlert("啟動失敗", "主模擬介面啟動時發生錯誤。");
            }
        });
    }

    private void setForeground(VBox foreground) {
        if (rootContainer.getChildren().size() > 1) {
            rootContainer.getChildren().set(1, foreground);
        } else {
            rootContainer.getChildren().add(foreground);
        }
    }

    private void showErrorAlert(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
