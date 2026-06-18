package com.stockbucks.gui;

import atlantafx.base.theme.Styles;
import com.stockbucks.core.stockaiengineer.AiGameDifficulty;
import com.stockbucks.core.stockaiengineer.AiGameObjective;
import com.stockbucks.core.stockaiengineer.AiGameOpponent;
import com.stockbucks.core.stockaiengineer.AiGameSession;
import com.stockbucks.core.stockaiengineer.AiGameState;
import com.stockbucks.data.DataHub;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.function.Consumer;

/** Configures a generated game market; trading itself happens in MainApp. */
public final class AiGameView {
    private final DataHub dataHub;
    private final Window owner;
    private final Consumer<AiGameSession> gameStartedHandler;
    private final VBox root;
    private AiGameSession session;

    public AiGameView(DataHub dataHub, Window owner) {
        this(dataHub, owner, null, null);
    }

    public AiGameView(DataHub dataHub, Window owner, AiGameSession restoredSession) {
        this(dataHub, owner, restoredSession, null);
    }

    public AiGameView(DataHub dataHub,
                      Window owner,
                      AiGameSession restoredSession,
                      Consumer<AiGameSession> gameStartedHandler) {
        this.dataHub = dataHub;
        this.owner = owner;
        this.session = restoredSession;
        this.gameStartedHandler = gameStartedHandler;
        this.root = createView();
    }

    public VBox getRoot() { return root; }
    public boolean isStarted() { return session != null; }
    public AiGameSession getSession() { return session; }

    public String answerQuestion(String question) {
        if (session == null) {
            return "請先選擇遊戲難度、天數與對手，再生成市場。";
        }
        AiGameState state = session.currentState();
        return "目前關卡：" + session.getScenario().getDifficulty().getDisplayName()
                + "，共 " + session.getScenario().getMaxDays() + " 個交易日，對手為 "
                + session.getScenario().getOpponent().getDisplayName()
                + "。請在下單交易頁輸入價格與股數；1 張等於 1,000 股，零股可直接輸入實際股數。"
                + " 目前遊戲市場價格為 " + String.format("%.2f", state.getCurrentPrice()) + "。";
    }

    private VBox createView() {
        VBox view = new VBox(14);
        view.setPadding(new Insets(18));
        view.setStyle("-fx-background-color: #22272e;");

        Label title = new Label("遊戲設定");
        title.getStyleClass().add(Styles.TITLE_2);
        Label intro = mutedLabel("選擇條件後，系統會自主生成市場與每日價格曲線，並進入統一交易介面。遊戲不需要選擇歷史日期。");
        TextArea gameLog = new TextArea();
        gameLog.setEditable(false);
        gameLog.setWrapText(true);
        gameLog.setPrefRowCount(8);
        VBox.setVgrow(gameLog, Priority.ALWAYS);

        ComboBox<AiGameDifficulty> difficultyBox = new ComboBox<>();
        difficultyBox.getItems().addAll(AiGameDifficulty.values());
        difficultyBox.setValue(AiGameDifficulty.NORMAL);
        difficultyBox.setMaxWidth(Double.MAX_VALUE);

        Spinner<Integer> daySpinner = new Spinner<>(5, 120, 30, 5);
        daySpinner.setEditable(true);
        daySpinner.setMaxWidth(Double.MAX_VALUE);

        ComboBox<AiGameOpponent> opponentBox = new ComboBox<>();
        opponentBox.getItems().addAll(AiGameOpponent.values());
        opponentBox.setValue(AiGameOpponent.INTERMEDIATE);
        opponentBox.setMaxWidth(Double.MAX_VALUE);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.add(new Label("市場難度"), 0, 0);
        grid.add(difficultyBox, 1, 0);
        grid.add(new Label("遊戲長度（交易日）"), 0, 1);
        grid.add(daySpinner, 1, 1);
        grid.add(new Label("遊戲對手"), 0, 2);
        grid.add(opponentBox, 1, 2);

        Label tradeHint = mutedLabel("交易股數說明：1 張 = 1,000 股；例如輸入 2,000 代表 2 張，輸入 300 代表 300 股零股。");
        Button startButton = new Button("生成市場並開始遊戲");
        startButton.getStyleClass().add(Styles.ACCENT);
        Button guideButton = new Button("操作說明");
        guideButton.setOnAction(event -> GuideDialog.showAiGameGuide(owner));
        startButton.setOnAction(event -> startGame(
                difficultyBox, daySpinner, opponentBox, startButton, gameLog));

        if (session != null) {
            difficultyBox.setValue(session.getScenario().getDifficulty());
            daySpinner.getValueFactory().setValue(session.getScenario().getMaxDays());
            opponentBox.setValue(session.getScenario().getOpponent());
            gameLog.setText("已載入遊戲進度，可按開始回到交易畫面。\n");
            startButton.setText("進入交易畫面");
            startButton.setOnAction(event -> {
                if (gameStartedHandler != null) gameStartedHandler.accept(session);
            });
        }

        view.getChildren().addAll(title, intro, grid, tradeHint,
                new HBox(8, startButton, guideButton), gameLog);
        return view;
    }

    private void startGame(ComboBox<AiGameDifficulty> difficultyBox,
                           Spinner<Integer> daySpinner,
                           ComboBox<AiGameOpponent> opponentBox,
                           Button startButton,
                           TextArea gameLog) {
        AiGameDifficulty difficulty = difficultyBox.getValue();
        AiGameOpponent opponent = opponentBox.getValue();
        int maxDays = daySpinner.getValue();
        startButton.setDisable(true);
        gameLog.setText("正在生成 " + maxDays + " 個交易日的遊戲市場...\n");

        Thread loader = new Thread(() -> {
            try {
                AiGameSession generated = dataHub.startAiGameSession(
                        difficulty, maxDays, opponent, AiGameObjective.BALANCED);
                Platform.runLater(() -> {
                    session = generated;
                    startButton.setDisable(false);
                    gameLog.appendText("市場生成完成，正在進入下單交易畫面。\n");
                    if (gameStartedHandler != null) gameStartedHandler.accept(generated);
                });
            } catch (RuntimeException exception) {
                Platform.runLater(() -> {
                    startButton.setDisable(false);
                    gameLog.appendText("市場生成失敗：" + exception.getMessage() + "\n");
                });
            }
        }, "game-market-generator");
        loader.setDaemon(true);
        loader.start();
    }

    private Label mutedLabel(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setStyle("-fx-text-fill: #8b949e; -fx-font-size: 12px;");
        return label;
    }
}
