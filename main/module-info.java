module com.stockbucks {
    requires javafx.controls;
    requires java.sql;
    requires java.net.http;
    requires atlantafx.base;
    requires transitive javafx.graphics;

    opens com.stockbucks.gui to javafx.graphics, javafx.base;
    opens com.stockbucks to javafx.graphics;
    opens com.stockbucks.core.simulation to javafx.base;
    opens com.stockbucks.core.stocklive to javafx.base;
    opens com.stockbucks.core.stockaiengineer to javafx.base;

    exports com.stockbucks;
    exports com.stockbucks.core.simulation;
    exports com.stockbucks.core.stockaiengineer;
    exports com.stockbucks.core.stockhistory;
    exports com.stockbucks.core.stocklive;
    exports com.stockbucks.data;
    exports com.stockbucks.gui;
    exports com.stockbucks.other;

}
