package com.stockbucks.gui;

import javafx.collections.FXCollections;
import javafx.scene.Group;
import javafx.scene.chart.Axis;
import javafx.scene.chart.XYChart;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;

public final class CandleStickChart extends XYChart<Number, Number> {
    public CandleStickChart(Axis<Number> xAxis, Axis<Number> yAxis) {
        super(xAxis, yAxis);
        setData(FXCollections.observableArrayList());
        setAnimated(false);
    }

    @Override
    protected void layoutPlotChildren() {
        if (getData() == null) {
            return;
        }
        for (Series<Number, Number> series : getData()) {
            for (Data<Number, Number> data : series.getData()) {
                if (!(data.getNode() instanceof CandleNode candle)
                        || !(data.getExtraValue() instanceof double[] ohlc)
                        || ohlc.length < 4) {
                    continue;
                }
                double x = getXAxis().getDisplayPosition(data.getXValue());
                double openY = getYAxis().getDisplayPosition(ohlc[0]);
                double closeY = getYAxis().getDisplayPosition(ohlc[1]);
                double highY = getYAxis().getDisplayPosition(ohlc[2]);
                double lowY = getYAxis().getDisplayPosition(ohlc[3]);
                candle.update(x, openY, closeY, highY, lowY, ohlc[1] >= ohlc[0]);
            }
        }
    }

    @Override
    protected void dataItemAdded(Series<Number, Number> series,
                                 int itemIndex,
                                 Data<Number, Number> item) {
        CandleNode candle = new CandleNode();
        item.setNode(candle);
        getPlotChildren().add(candle);
    }

    @Override
    protected void dataItemRemoved(Data<Number, Number> item, Series<Number, Number> series) {
        getPlotChildren().remove(item.getNode());
        item.setNode(null);
    }

    @Override
    protected void dataItemChanged(Data<Number, Number> item) {
        requestChartLayout();
    }

    @Override
    protected void seriesAdded(Series<Number, Number> series, int seriesIndex) {
        for (int i = 0; i < series.getData().size(); i++) {
            Data<Number, Number> item = series.getData().get(i);
            if (item.getNode() == null) {
                dataItemAdded(series, i, item);
            }
        }
    }

    @Override
    protected void seriesRemoved(Series<Number, Number> series) {
        for (Data<Number, Number> item : series.getData()) {
            getPlotChildren().remove(item.getNode());
        }
    }

    private static final class CandleNode extends Group {
        private final Line wick = new Line();
        private final Rectangle body = new Rectangle();

        private CandleNode() {
            getChildren().addAll(wick, body);
        }

        private void update(double x,
                            double openY,
                            double closeY,
                            double highY,
                            double lowY,
                            boolean up) {
            Color color = up ? Color.web("#ef5350") : Color.web("#26a69a");
            wick.setStartX(x);
            wick.setEndX(x);
            wick.setStartY(highY);
            wick.setEndY(lowY);
            wick.setStroke(color);
            body.setX(x - 4);
            body.setY(Math.min(openY, closeY));
            body.setWidth(8);
            body.setHeight(Math.max(1, Math.abs(closeY - openY)));
            body.setFill(color);
        }
    }
}
