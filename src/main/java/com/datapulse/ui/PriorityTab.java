package com.datapulse.ui;

import com.datapulse.parallel.PriorityDemo;
import com.datapulse.parallel.PriorityDemo.Row;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Module H: Thread.setPriority() demonstration with an honest disclaimer. */
public final class PriorityTab extends Tab {
    public PriorityTab() {
        super("Thread Priorities");
        setClosable(false);
        Spinner<Integer> threads = new Spinner<>(3, 12, 6);
        Spinner<Integer> work = new Spinner<>(50, 3000, 400, 50);
        Button run = new Button("Run priority demo");
        TableView<Row> table = new TableView<>();
        table.getColumns().add(UiUtil.<Row>col("Finish order", r -> String.valueOf(r.finishOrder()), 100));
        table.getColumns().add(UiUtil.<Row>col("Thread", Row::thread, 140));
        table.getColumns().add(UiUtil.<Row>col("Configured priority", r -> priorityName(r.priority()), 180));
        table.getColumns().add(UiUtil.<Row>col("Time (ms)", r -> String.format("%.2f", r.millis()), 120));
        VBox.setVgrow(table, Priority.ALWAYS);
        Label note = new Label("IMPORTANT: Java thread priorities are only HINTS to the operating system scheduler. They do not "
                + "guarantee execution order, CPU share or better performance. If there are enough free logical processors, all threads "
                + "may finish at about the same time regardless of priority, and results differ between runs and operating systems.");
        note.setWrapText(true);
        note.getStyleClass().add("hint-label");
        run.setOnAction(e -> {
            run.setDisable(true);
            long units = work.getValue() * 1_000_000L;
            int n = threads.getValue(); // read on the JavaFX thread, not in the worker
            UiUtil.runAsync(() -> PriorityDemo.run(n, units),
                    rows -> table.getItems().setAll(rows), () -> run.setDisable(false));
        });
        VBox box = new VBox(8, new HBox(8, new Label("Threads:"), threads, new Label("Work per thread (millions of loop steps):"), work, run),
                note, table);
        box.getStyleClass().add("section-box");
        setContent(box);
    }

    private static String priorityName(int p) {
        return p + (p == Thread.MIN_PRIORITY ? " (MIN)" : p == Thread.MAX_PRIORITY ? " (MAX)" : p == Thread.NORM_PRIORITY ? " (NORM)" : "");
    }
}
