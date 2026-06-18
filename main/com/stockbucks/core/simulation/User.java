package com.stockbucks.core.simulation;

import java.util.List;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.io.Serializable;

public class User implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final double DEFAULT_INITIAL_CASH = 1_200_000;

    private double cash;
    private LinkedHashMap <String, StockHoldings> holdings = new LinkedHashMap<>();
    private SettlementManager settlement = new SettlementManager();
    private List <TradeRecord> tradeHistory = new ArrayList<>();
    private List <Order> orderHistory = new ArrayList<>();

    private double realizedProfit = 0.0;

    public User() {
        this(DEFAULT_INITIAL_CASH);
    }

    public User(double initialCash) {
        this.cash = initialCash > 0 ? initialCash : DEFAULT_INITIAL_CASH;
    }

    public List <TradeRecord> getTradeHistory() {
        return tradeHistory;
    }

    public List <Order> getOrderHistory() {
        return orderHistory;
    }

    public void addTradeRecord(TradeRecord record) {
        this.tradeHistory.add(record);
    }

    public void stockBuying(String stockID, int amount, double cost) {
        if (amount <= 0) {
            return;
        }

        double unitCost = cost / amount;
        if (!holdings.containsKey(stockID)) {
            holdings.put(stockID, new StockHoldings(stockID, amount, unitCost));
        }
        else {
            holdings.get(stockID).updateAdd(amount, unitCost);
        }
    }

    public double stockSelling(String stockID, int amount) {
        if (holdings.containsKey(stockID)) {
            StockHoldings data = holdings.get(stockID);
            double cost = data.updateRemove(amount);
            if (data.getQuantity() == 0) {
                holdings.remove(stockID);
            }
            return cost;
        }
        return 0;
    }

    //提供給外部（如 TradingEngine 或 MainApp）在賣出股票成功時，用來灌入已實現損益的方法
    public void addRealizedProfit(double amount) {
        this.realizedProfit += amount;
    }

    //給 MainApp.java 分頁顯示用的開關
    public double getRealizedProfit() {
        return this.realizedProfit;
    }

    public double getOneTotalCost(String stockID) {
        StockHoldings data = holdings.get(stockID);
        if (data == null) return 0;
        return data.getTotalCost();
    }

    public double getOnePresentValue(String stockID, double currentPrice) {
        StockHoldings data = holdings.get(stockID);
        if (data == null) return 0;
        return data.getQuantity()*currentPrice;
    }

    public double getOneNetWorth(String stockID, double currentPrice) {
        StockHoldings data = holdings.get(stockID);
        if (data == null) return 0;
        return data.getQuantity()*currentPrice - data.getTotalCost();
    }

    public double getOneAveragePrice(String stockID) {
        StockHoldings data = holdings.get(stockID);
        if (data == null || data.getQuantity() == 0) return 0;
        return data.getTotalCost()/data.getQuantity();
    }

    public double getTotalPresentValue(String mainStockID, double currentPrice) {
        double totalValue = 0;
        for (String stockID: holdings.keySet()) {
            if (stockID.equals(mainStockID)) {
                totalValue += getOnePresentValue(mainStockID, currentPrice);
            }
            else {
                totalValue += getOneTotalCost(stockID);
            }
        }
        return totalValue;
    }

    public double getCash() {
        return cash;
    }

    public double getAvailableCash() {
        return cash + settlement.getPendingDebitAmount();
    }

    public double getNetLiquidationValue(String stockID, double currentPrice) {
        return cash + settlement.getPendingNetAmount()
                + getTotalPresentValue(stockID, currentPrice);
    }

    public void addCash(double amount) {
        this.cash += amount;
        if (this.cash < 0) {
            System.out.println("違約交割，信用破產");
        }
    }

    public int getStockQuantity(String stockID) {
        StockHoldings data = holdings.get(stockID);
        if (data == null) return 0;
        return data.getQuantity();
    }

    public SettlementManager getSettlementManager() {
        return settlement;
    }

    public LinkedHashMap <String, StockHoldings> getHolding() {
        return holdings;
    }
}
