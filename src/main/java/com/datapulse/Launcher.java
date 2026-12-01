package com.datapulse;

/** Plain main class (does not extend Application). Needed for jpackage / running JavaFX from the classpath. */
public final class Launcher {
    private Launcher() { }
    public static void main(String[] args) { Main.main(args); }
}
