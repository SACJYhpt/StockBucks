package com.stockbucks.gui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

public final class GuideDialog {
    private static final String PAGE_STYLE = "-fx-background-color: #1c2128;";
    private static final String TITLE_STYLE = "-fx-text-fill: #adbac7; -fx-font-size: 18px; -fx-font-weight: bold;";
    private static final String TEXT_STYLE = "-fx-text-fill: #c9d1d9; -fx-font-size: 13px;";
    private static final String MUTED_STYLE = "-fx-text-fill: #8b949e; -fx-font-size: 12px;";

    private GuideDialog() {
    }

    public static void showOperationGuide(Window owner) {
        showGuide(
                owner,
                "StockBucks 操作說明",
                tab("起始頁", section(
                        "起始頁操作",
                        "開始新局：建立新的交易流程，並選擇即時工具、歷史模擬或單機 AI 遊戲模式。",
                        "讀取存檔：載入過去保存的進度，右側標籤會顯示該存檔所屬模式。",
                        "操作說明：打開目前這個說明介面，快速了解各模式與按鈕用途。"
                )),
                tab("主要介面", section(
                        "主要介面導覽",
                        "市場頁：搜尋股票、加入自選清單，查看追蹤股票。",
                        "交易頁：輸入股票、價格與股數，執行買進或賣出操作。",
                        "資產頁：查看現金、持股、損益、交割與交易紀錄。",
                        "委託頁：查看目前未成交、已成交或失效的委託。"
                )),
                tab("三種模式", section(
                        "模式差異",
                        "即時工具模式：以目前報價與資料查詢為主，適合當作工具使用。",
                        "歷史模擬模式：用歷史資料逐日推進，適合練習交易與回測流程。",
                        "單機 AI 遊戲模式：沒有 AI 對手，玩家自己做決策；AI 只作為資料品質、提示與能力升級系統。"
                )),
                tab("即時工具", section(
                        "即時行情與 5 日均價",
                        "即時圖表：以 30 分鐘為一個價格點，換日時顯示日期與 09:00 開盤時間。",
                        "盤中更新：交易日 09:00 至 13:30 會持續更新目前市價與圖表最後一點。",
                        "5日均價：只在即時模式提供；勾選後會顯示前 4 個完整交易日收盤價加目前市價的平均。",
                        "均價解讀：現價在均價上方或下方只能協助觀察短期成本與趨勢，不是保證買進或賣出的訊號。"
                )),
                tab("模擬控制", section(
                        "模擬操作",
                        "開始模擬：載入股票資料並準備進入模擬流程。",
                        "下一天：在歷史或單機 AI 遊戲模式中推進一個交易日。",
                        "模擬速度：控制自動推進速度；0x 代表暫停。",
                        "資料品質：分數越高，代表來源越完整、價格越一致，遊戲提示也越可靠。"
                )),
                tab("分析工具", section(
                        "共用分析工具",
                        "技術指標：顯示 K 線、MA5／20／60、RSI、MACD 與量比。",
                        "市場篩選：依漲跌幅、成交量、成交金額或波動率掃描全市場。",
                        "條件警示：即時報價更新或歷史收盤時檢查價格、漲跌、量比與均線條件。",
                        "歷史績效：比較策略與主股票基準，並計算回撤、波動率與 Sharpe Ratio。"
                ))
        );
    }

    public static void showAiGameGuide(Window owner) {
        showGuide(
                owner,
                "單機 AI 遊戲模式說明",
                tab("玩法定位", section(
                        "單機 AI 遊戲模式",
                        "這不是 AI 對戰模式，也不是讓 AI 自動替你交易。",
                        "主要玩法是單機關卡：玩家先選難度、天數與對手，再推進日期、做買賣或升級。",
                        "AI 遊戲模式不需要玩家選公司或股票；股票與財務資料會收在遊戲內部，由關卡系統載入。",
                        "AI 在這裡是遊戲系統的一部分，負責資料品質評分、風險提示與能力升級效果。",
                        "當 AI 服務不穩時，遊戲會改用本地市場事件引擎，仍然能產生事件背景、股市概念與操作提示。"
                )),
                tab("事件引擎", section(
                        "AI 的替代方式",
                        "本地事件引擎會依每日漲跌、成交量、盤中波動與資料品質產生事件卡。",
                        "事件卡會說明今天可能發生的股市情境，例如重大利多、利空衝擊、成交量放大、多空拉鋸或資金輪動。",
                        "每張事件卡都會附上學習重點，幫助使用者理解股票背後的事件邏輯。",
                        "未來 AI 服務穩定後，可以用 AI 潤飾或擴寫事件文字，但不影響單機玩法。"
                )),
                tab("回合操作", section(
                        "每回合可以做的事",
                        "開始關卡：使用開始前設定建立一局單機挑戰，不需要先選股票或公司。",
                        "難度：同時影響通關分數、最大容許回撤與交易成本。",
                        "天數：只限制可操作的交易日範圍，不代表難度或第幾關。",
                        "對手：會執行買進持有、穩健配置或動能策略，不依賴 AI 服務。",
                        "關卡目標：可選綜合績效、擊敗對手、控制回撤或保住本金。",
                        "下一天：不交易，直接推進一個交易日。",
                        "買進 / 賣出：可自訂股數，並計入手續費與賣出證交稅。",
                        "升級資料：提高資料判讀能力，降低低品質資料造成的誤判懲罰。",
                        "升級風控：提高回撤承受與風險調整能力。",
                        "升級趨勢：部位方向與市場趨勢一致時可提高策略表現。"
                )),
                tab("分數規則", section(
                        "分數與關卡結果",
                        "分數由報酬、回撤、資料品質與升級狀態共同決定。",
                        "通關門檻由難度決定，實際分數還會依關卡目標採不同權重。",
                        "報酬提高會加分，回撤擴大會扣分。",
                        "如果回撤過大，關卡會提前結束。",
                        "每回合後會顯示系統提示，提醒你本次決策的風險與下一步方向。"
                )),
                tab("建議策略", section(
                        "單機玩法建議",
                        "資料品質低時，先觀望或升級資料，不要急著買進。",
                        "連續大漲或大跌時，優先檢查回撤和持股集中度。",
                        "如果資產波動太大，先升級風控，再恢復交易。",
                        "把這個模式當成交易策略遊戲，而不是聊天 AI 或 AI 對手。"
                ))
        );
    }

    private static void showGuide(Window owner, String title, Tab... tabs) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText(null);
        if (owner != null) {
            dialog.initOwner(owner);
        }

        TabPane tabPane = new TabPane(tabs);
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabPane.setStyle(PAGE_STYLE);

        dialog.getDialogPane().setContent(tabPane);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.getDialogPane().setPrefSize(680, 500);
        dialog.getDialogPane().setStyle(PAGE_STYLE);

        Node closeNode = dialog.getDialogPane().lookupButton(ButtonType.CLOSE);
        if (closeNode instanceof Button closeButton) {
            closeButton.setText("關閉");
        }
        dialog.showAndWait();
    }

    private static Tab tab(String title, VBox content) {
        Tab tab = new Tab(title);
        ScrollPane scrollPane = new ScrollPane(content);
        scrollPane.setFitToWidth(true);
        scrollPane.setStyle(PAGE_STYLE);
        tab.setContent(scrollPane);
        return tab;
    }

    private static VBox section(String title, String... paragraphs) {
        VBox box = new VBox(12);
        box.setPadding(new Insets(18));
        box.setStyle(PAGE_STYLE);

        Label titleLabel = new Label(title);
        titleLabel.setStyle(TITLE_STYLE);
        box.getChildren().add(titleLabel);

        for (String paragraph : paragraphs) {
            Label label = new Label(paragraph);
            label.setWrapText(true);
            label.setStyle(paragraph.startsWith("這不是")
                    || paragraph.startsWith("資料品質")
                    || paragraph.startsWith("難度")
                    || paragraph.startsWith("天數")
                    || paragraph.startsWith("對手")
                    || paragraph.startsWith("把這個模式")
                    ? MUTED_STYLE
                    : TEXT_STYLE);
            box.getChildren().add(label);
        }
        return box;
    }
}
