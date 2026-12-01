module com.ermaker {
    requires javafx.controls;
    requires java.desktop;
    requires java.xml;
    // aggiornamenti: collegamento HTTPS alle GitHub Releases
    requires java.net.http;

    // JavaFX deve poter istanziare la classe Application
    exports com.ermaker to javafx.graphics;
}
