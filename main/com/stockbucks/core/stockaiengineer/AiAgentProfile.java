package com.stockbucks.core.stockaiengineer;

import java.io.Serializable;

public final class AiAgentProfile implements Serializable {
    private static final long serialVersionUID = 1L;
    private int trendJudgement;
    private int riskControl;
    private int dataSensitivity;
    private int discipline;

    public AiAgentProfile(int trendJudgement, int riskControl, int dataSensitivity, int discipline) {
        this.trendJudgement = clamp(trendJudgement);
        this.riskControl = clamp(riskControl);
        this.dataSensitivity = clamp(dataSensitivity);
        this.discipline = clamp(discipline);
    }

    public static AiAgentProfile rookie() {
        return new AiAgentProfile(45, 45, 40, 50);
    }

    public void trainDataSensitivity() {
        dataSensitivity = clamp(dataSensitivity + 7);
        discipline = clamp(discipline + 2);
    }

    public void trainRiskControl() {
        riskControl = clamp(riskControl + 7);
        trendJudgement = clamp(trendJudgement + 2);
    }

    public void trainTrendJudgement() {
        trendJudgement = clamp(trendJudgement + 6);
        dataSensitivity = clamp(dataSensitivity + 3);
    }

    public int getTrendJudgement() {
        return trendJudgement;
    }

    public int getRiskControl() {
        return riskControl;
    }

    public int getDataSensitivity() {
        return dataSensitivity;
    }

    public int getDiscipline() {
        return discipline;
    }

    public int getOverallPower() {
        return (trendJudgement + riskControl + dataSensitivity + discipline) / 4;
    }

    public String abilitySummary() {
        return "趨勢 " + trendJudgement
                + " / 風控 " + riskControl
                + " / 資料 " + dataSensitivity
                + " / 紀律 " + discipline;
    }

    private int clamp(int value) {
        return Math.max(1, Math.min(100, value));
    }
}
