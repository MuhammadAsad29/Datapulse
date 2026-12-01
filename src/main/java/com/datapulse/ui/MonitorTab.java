package com.datapulse.ui;

import com.datapulse.model.Dataset;
import com.datapulse.parallel.ParallelProcessor;
import com.datapulse.parallel.ParallelProcessor.Mode;
import com.datapulse.parallel.ParallelProcessor.PriorityMode;
import com.datapulse.parallel.WorkerMonitor.WorkerRow;
import java.util.ArrayList;
import java.util.List;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Module G: live view of worker threads (name, task, Thread.getState(), isAlive(), priority, status).
 * A JavaFX Timeline on the FX thread polls the WorkerMonitor snapshot, so worker threads never touch UI nodes.
 */
public final class MonitorTab extends Tab {
    public MonitorTab(AppState st) {
        super("Worker Monitor");
        setClosable(false);
        TableView<WorkerRow> table = new TableView<>();
        table.getColumns().add(UiUtil.<WorkerRow>col("Worker", WorkerRow::name, 120));
        table.getColumns().add(UiUtil.<WorkerRow>col("Assigned task", WorkerRow::task, 330));
        table.getColumns().add(UiUtil.<WorkerRow>col("Thread state", WorkerRow::state, 120));
        table.getColumns().add(UiUtil.<WorkerRow>col("isAlive()", r -> String.valueOf(r.alive()), 80));
        table.getColumns().add(UiUtil.<WorkerRow>col("Priority", r -> String.valueOf(r.priority()), 70));
        table.getColumns().add(UiUtil.<WorkerRow>col("Status", WorkerRow::status, 260));
        VBox.setVgrow(table, Priority.ALWAYS);

        Label counts = new Label();
        Timeline poll = new Timeline(new KeyFrame(Duration.millis(150), e -> {
            table.getItems().setAll(st.monitor.snapshot());
            counts.setText("Logical processors: " + Runtime.getRuntime().availableProcessors()
                    + " | configured workers: " + st.configuredWorkers.get()
                    + " | active (alive) workers: " + st.monitor.activeCount());
        }));
        poll.setCycleCount(Timeline.INDEFINITE);
        poll.play();

        Button demo = new Button("Run slow demo (1 s per task, row-wise)");
        demo.setOnAction(e -> {
            Dataset ds = st.dataset.get();
            if (ds == null) { UiUtil.info("Import a dataset first (Dataset Import tab)."); return; }
            List<Integer> cols = new ArrayList<>(st.selectedColumns);
            if (cols.isEmpty()) { UiUtil.info("Select at least one numerical column."); return; }
            int w = st.configuredWorkers.get();
            demo.setDisable(true);
            UiUtil.<Object>runAsync(() -> ParallelProcessor.run(ds, cols, w, Mode.ROW_WISE, PriorityMode.MIXED, 1000, st.monitor, st.progress),
                    r -> { }, () -> demo.setDisable(false));
        });
        Label hint = new Label("Pool threads stay alive (WAITING) between tasks; after the run they show TERMINATED / isAlive() = false. "
                + "You can also start any run from the Statistical Analysis tab and watch it here.");
        hint.setWrapText(true);
        hint.getStyleClass().add("hint-label");
        VBox box = new VBox(8, new HBox(8, demo, counts), hint, table);
        box.getStyleClass().add("section-box");
        setContent(box);
    }
}
