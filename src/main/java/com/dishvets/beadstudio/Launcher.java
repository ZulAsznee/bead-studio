package com.dishvets.beadstudio;

/**
 * Non-JavaFX-Application launcher entry point used for standalone JAR and {@code jpackage}
 * classpath distributions so JavaFX runtime libraries load cleanly from the classpath.
 */
public final class Launcher {

    private Launcher() {
    }

    /**
     * Delegates application startup to {@link App#main(String[])}.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        App.main(args);
    }
}
