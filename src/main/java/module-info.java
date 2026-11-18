module com.ermaker {
    requires javafx.controls;
    requires java.desktop;
    requires java.xml;

    // JavaFX deve poter istanziare la classe Application
    exports com.ermaker to javafx.graphics;
}
