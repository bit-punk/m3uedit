package org.bitpunk.m3uedit.util;

import javafx.application.HostServices;

import java.util.function.Consumer;

/**
 * Opens web pages in the default browser of the system. The {@link HostServices} of the JavaFX application are
 * used for that, they are set when the application starts ({@link #use(HostServices)}).
 */
public final class WebBrowser {
    private static volatile Consumer<String> opener;

    private WebBrowser() {
        // Utility class
    }

    public static void use(HostServices hostServices) {
        opener = hostServices::showDocument;
    }

    /**
     * Replaces the way the pages are opened, e.g. in tests.
     */
    public static void use(Consumer<String> pageOpener) {
        opener = pageOpener;
    }

    /**
     * Opens the page in the default browser. Does nothing if the application has not been started (yet).
     */
    public static void open(String url) {
        Consumer<String> current = opener;
        if (current != null) {
            current.accept(url);
        }
    }
}
