package com.datapulse.ui;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/** Dashboard + Module M (CPU / Hyperthreading information). */
public final class DashboardTab extends Tab {
    public DashboardTab(AppState st) {
        super("Dashboard & System Info");
        setClosable(false);
        Label title = new Label("DataPulse - Parallel Dataset Processing & Statistical Analysis");
        title.getStyleClass().add("title-label");
        Label flow = new Label("Workflow: 1) Dataset Import  2) Statistical Analysis  3) Sequential vs Parallel  "
                + "4) Worker Monitor / Priorities  5) Distributed Memory  6) Array & Thread demos");

        Label cpu = new Label("Available logical processors (Runtime.availableProcessors()): "
                + Runtime.getRuntime().availableProcessors());
        Label configured = new Label();
        Label active = new Label();
        Label java = new Label("Java " + System.getProperty("java.version") + " on " + System.getProperty("os.name")
                + " | max heap " + Runtime.getRuntime().maxMemory() / (1024 * 1024) + " MB");

        TextArea ht = new TextArea(
                "About Intel Hyperthreading (conceptual):\n"
              + "Hyperthreading (simultaneous multithreading) lets ONE physical CPU core present TWO logical processors to the "
              + "operating system. The two hardware threads share the core's execution units, so they can fill each other's idle "
              + "slots, but they do not give twice the speed of a real second core.\n\n"
              + "What Java can and cannot do:\n"
              + "- Runtime.availableProcessors() only reports the number of logical processors available to the JVM. "
              + "It does NOT tell you the number of physical cores and does NOT prove that Hyperthreading is on or off.\n"
              + "- Java cannot enable, disable or control Hyperthreading. That is a BIOS/OS setting.\n"
              + "- The operating system scheduler decides which thread runs on which logical processor.\n\n"
              + "Why this matters here: using more worker threads than logical processors rarely helps CPU-bound work, "
              + "and small datasets can run slower in parallel because thread creation and synchronization cost time.");
        ht.setEditable(false);
        ht.setWrapText(true);
        ht.setPrefRowCount(14);

        Timeline poll = new Timeline(new KeyFrame(Duration.millis(300), e -> {
            configured.setText("Configured worker count: " + st.configuredWorkers.get());
            active.setText("Active (alive) worker threads right now: " + st.monitor.activeCount());
        }));
        poll.setCycleCount(Timeline.INDEFINITE);
        poll.play();

        VBox box = new VBox(10, title, flow, cpu, configured, active, java, ht);
        box.getStyleClass().add("section-box");
        setContent(box);
    }
}
