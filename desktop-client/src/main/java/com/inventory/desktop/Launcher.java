package com.inventory.desktop;

import javafx.application.Application;

/**
 * Starts the program. It is separate from {@link DesktopApp} so that the packaged JAR can be run
 * with {@code java -jar}: Java refuses to start a JavaFX application class from the class path.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(DesktopApp.class, args);
    }
}
