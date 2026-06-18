package com.stockbucks.core.stockaiengineer;

import com.stockbucks.core.stockhistory.StockData;

final class MarketEventEngine {
    private MarketEventEngine() {
    }

    static MarketEvent resolve(StockData previous, StockData current, int dayIndex, int dataQualityScore) {
        if (current == null) {
            return MarketEvent.opening();
        }

        double changeRate = changeRate(previous, current);
        double intradayRange = intradayRange(current);
        double volumeRatio = volumeRatio(previous, current);

        if (dataQualityScore < 55 && dayIndex % 3 == 0) {
            return new MarketEvent(
                    "資料落差警報",
                    "今天的資料品質偏低，可能代表來源不足、價格延遲或不同來源差異較大。",
                    "資料不穩時，股票分析的第一步不是預測漲跌，而是先判斷資料能不能信。",
                    "保守操作或升級資料，避免在低可信資料下重倉。"
            );
        }

        if (Math.abs(changeRate) >= 0.06) {
            boolean up = changeRate > 0;
            return new MarketEvent(
                    up ? "重大利多發酵" : "重大利空衝擊",
                    up
                            ? "股價出現單日大漲，市場可能正在反映財報、產業消息或資金追價。"
                            : "股價出現單日大跌，市場可能正在反映財報失望、系統性風險或資金撤出。",
                    "大漲大跌通常不是單一價格現象，而是市場重新評價風險與預期。",
                    up ? "追價前先確認成交量與回撤風險。" : "不要只看便宜，先確認跌勢是否已經擴大。"
            );
        }

        if (volumeRatio >= 1.8 && Math.abs(changeRate) >= 0.025) {
            return new MarketEvent(
                    "成交量放大",
                    "今天成交量明顯高於前一日，代表市場參與者變多，價格訊號更值得注意。",
                    "量價關係是股票入門的重要概念：有量的上漲或下跌，通常比無量波動更有參考價值。",
                    "觀察這次放量是突破、出貨，還是恐慌換手。"
            );
        }

        if (intradayRange >= 0.05) {
            return new MarketEvent(
                    "多空拉鋸",
                    "今天高低價差較大，盤中買方與賣方力量拉扯明顯。",
                    "高波動日不一定代表趨勢確立，也可能只是市場正在重新定價。",
                    "避免在波動最大的位置一次押滿，保留現金會更有彈性。"
            );
        }

        if (changeRate >= 0.03) {
            return new MarketEvent(
                    "題材推升",
                    "股價穩定上漲，市場可能正在反映產業題材、資金輪動或短線信心。",
                    "題材可以推動價格，但題材不等於基本面已經改善。",
                    "可以順勢，但要用回撤與停利規則管理風險。"
            );
        }

        if (changeRate <= -0.03) {
            return new MarketEvent(
                    "風險降溫",
                    "股價走弱，市場可能正在降低對這檔股票的短期評價。",
                    "下跌時要分辨是短期震盪、產業逆風，還是公司基本面變差。",
                    "先降低部位或觀望，等價格與資料穩定後再決定。"
            );
        }

        return switch (Math.floorMod(dayIndex, 4)) {
            case 0 -> new MarketEvent(
                    "財報觀察日",
                    "市場進入等待資訊的狀態，股價變化不大。",
                    "財報、營收與展望會影響市場對未來獲利的想像。",
                    "整理持股成本，避免在資訊不明時過度交易。"
            );
            case 1 -> new MarketEvent(
                    "資金輪動",
                    "今天沒有明顯單股衝擊，比較像是資金在不同族群間移動。",
                    "股市常見的輪動代表資金不是消失，而是在尋找更有機會的標的。",
                    "觀察自選股是否同步上漲或只有單一股票獨強。"
            );
            case 2 -> new MarketEvent(
                    "技術整理",
                    "價格在相對窄幅區間移動，市場暫時沒有明確方向。",
                    "整理區間常用來觀察支撐、壓力與後續突破方向。",
                    "可以觀望或小部位測試，不需要每一天都交易。"
            );
            default -> new MarketEvent(
                    "消息空窗",
                    "今天缺少明顯事件，價格主要受一般買賣力道影響。",
                    "不是每天都有重大事件，無事件本身也是市場狀態。",
                    "把注意力放在風險、現金與下一個可能事件。"
            );
        };
    }

    private static double changeRate(StockData previous, StockData current) {
        if (previous == null || previous.getClose() <= 0 || current == null) {
            return 0;
        }
        return (current.getClose() - previous.getClose()) / previous.getClose();
    }

    private static double intradayRange(StockData current) {
        if (current == null || current.getClose() <= 0 || current.getHigh() <= 0 || current.getLow() <= 0) {
            return 0;
        }
        return (current.getHigh() - current.getLow()) / current.getClose();
    }

    private static double volumeRatio(StockData previous, StockData current) {
        if (previous == null || previous.getVolume() <= 0 || current == null || current.getVolume() <= 0) {
            return 0;
        }
        return current.getVolume() / (double) previous.getVolume();
    }
}
