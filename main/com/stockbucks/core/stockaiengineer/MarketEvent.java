package com.stockbucks.core.stockaiengineer;

import java.io.Serializable;

public final class MarketEvent implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String title;
    private final String description;
    private final String lesson;
    private final String playerHint;

    public MarketEvent(String title, String description, String lesson, String playerHint) {
        this.title = title == null ? "" : title;
        this.description = description == null ? "" : description;
        this.lesson = lesson == null ? "" : lesson;
        this.playerHint = playerHint == null ? "" : playerHint;
    }

    public static MarketEvent opening() {
        return new MarketEvent(
                "盤前觀察",
                "關卡開始，先確認資料品質、現金、持股與目前價格。",
                "股票決策通常不是只看價格，而是同時看資料可信度、波動與自己的資金配置。",
                "先不要急著交易，觀察資料品質與價格位置。"
        );
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getLesson() {
        return lesson;
    }

    public String getPlayerHint() {
        return playerHint;
    }
}
