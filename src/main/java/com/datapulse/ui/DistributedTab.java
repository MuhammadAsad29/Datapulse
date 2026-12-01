package com.datapulse.ui;

import com.datapulse.distributed.DistributedMaster;
import com.datapulse.model.Dataset;
import com.datapulse.model.ProcessingReport;
import com.datapulse.model.StatsResult;
import com.datapulse.parallel.SequentialProcessor;
import com.datapulse.utils.Compare;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Module J GUI: Master (this JVM) + two Worker JVMs on localhost sockets (ports 5001 and 5002). */
public final class DistributedTab extends Tab {
    private static final int[] PORTS = DistributedMaster.DEFAULT_PORTS;

    public DistributedTab(AppState st) {
        super("Distributed Memory");
        setClosable(false);
        TextArea log = new TextArea();
        log.setEditable(false);
        VBox.setVgrow(log, Priority.ALWAYS);
        // Called from background threads -> always hop to the JavaFX thread before touching the TextArea.
        Consumer<String> logger = s -> Platform.runLater(() -> log.appendText(s + "\n"));
        TableView<StatsResult> table = UiUtil.statsTable();
        table.setPrefHeight(150);
        Label summary = new Label("Master = this application. Workers = separate Java processes with their own memory, "
                + "reached through localhost sockets (ports " + PORTS[0] + ", " + PORTS[1] + ").");
        summary.setWrapText(true);
        summary.getStyleClass().add("hint-label");

        Button start = new Button("1. Start / connect 2 workers");
        Button run = new Button("2. Run distributed computation");
        Button stop = new Button("3. Stop workers");

        start.setOnAction(e -> {
            start.setDisable(true);
            UiUtil.<Boolean>runAsync(() -> { st.master.ensureWorkers(PORTS, logger); return true; }, ok -> { }, () -> start.setDisable(false));
        });
        stop.setOnAction(e -> {
            stop.setDisable(true);
            UiUtil.<Boolean>runAsync(() -> { st.master.stopWorkers(PORTS, logger); return true; }, ok -> { }, () -> stop.setDisable(false));
        });
        run.setOnAction(e -> {
            Dataset ds = st.dataset.get();
            if (ds == null) { UiUtil.info("Import a dataset first (Dataset Import tab)."); return; }
            List<Integer> cols = new ArrayList<>(st.selectedColumns);
            if (cols.isEmpty()) { UiUtil.info("Select at least one numerical column."); return; }
            run.setDisable(true);
            UiUtil.<ProcessingReport>runAsync(() -> {
                st.master.ensureWorkers(PORTS, logger);
                ProcessingReport r = st.master.compute(ds, cols, PORTS, logger);
                ProcessingReport seq = SequentialProcessor.run(ds, cols);
                logger.accept("Check: distributed result equals sequential result on the master: " + Compare.matches(seq.results(), r.results()));
                return r;
            }, r -> {
                table.getItems().setAll(r.results());
                summary.setText(String.format("%s | total time %.2f ms (includes socket transfer of the data) | values: %,d",
                        r.label(), r.elapsedMs(), r.valuesProcessed()));
            }, () -> run.setDisable(false));
        });

        VBox box = new VBox(8, new HBox(8, start, run, stop), summary, table, new Label("Master / worker message log:"), log);
        box.getStyleClass().add("section-box");
        setContent(box);
    }
}
