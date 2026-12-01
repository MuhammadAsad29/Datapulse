package com.datapulse.ui;

import com.datapulse.model.Dataset;
import com.datapulse.model.ProcessingReport;
import com.datapulse.model.StatsResult;
import com.datapulse.parallel.ParallelProcessor;
import com.datapulse.parallel.ParallelProcessor.Mode;
import com.datapulse.parallel.ParallelProcessor.PriorityMode;
import com.datapulse.parallel.SequentialProcessor;
import java.util.ArrayList;
import java.util.List;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/** Modules B, C, D, F, H(config): run sequential / column-wise / row-wise analysis and show the statistics. */
public final class AnalysisTab extends Tab {
    public AnalysisTab(AppState st) {
        super("Statistical Analysis");
        setClosable(false);

        ComboBox<String> modeBox = new ComboBox<>(FXCollections.observableArrayList(
                "Sequential (1 thread)", "Parallel - column-wise", "Parallel - row-wise"));
        modeBox.getSelectionModel().selectFirst();
        Spinner<Integer> workers = new Spinner<>(1, 64, st.configuredWorkers.get());
        workers.valueProperty().addListener((o, a, b) -> { if (b != null) st.configuredWorkers.set(b); });
        ComboBox<PriorityMode> prio = new ComboBox<>(FXCollections.observableArrayList(PriorityMode.values()));
        prio.getSelectionModel().selectFirst();
        Spinner<Integer> delay = new Spinner<>(0, 5000, 0, 100);
        Button run = new Button("Run analysis");
        ProgressBar bar = new ProgressBar(0);
        bar.setPrefWidth(180);
        Label summary = new Label("Import a dataset, select numerical columns, then run.");
        TableView<StatsResult> table = UiUtil.statsTable();
        VBox.setVgrow(table, Priority.ALWAYS);

        Timeline poll = new Timeline(new KeyFrame(Duration.millis(150), e -> bar.setProgress(st.progress.fraction())));
        poll.setCycleCount(Timeline.INDEFINITE);
        poll.play();

        run.setOnAction(e -> {
            Dataset ds = st.dataset.get();
            if (ds == null) { UiUtil.info("Import a dataset first (Dataset Import tab)."); return; }
            List<Integer> cols = new ArrayList<>(st.selectedColumns);
            if (cols.isEmpty()) { UiUtil.info("Select at least one numerical column."); return; }
            int idx = modeBox.getSelectionModel().getSelectedIndex();
            int w = workers.getValue();
            PriorityMode pm = prio.getValue();
            long d = delay.getValue();
            run.setDisable(true);
            summary.setText("Running...");
            UiUtil.<ProcessingReport>runAsync(
                    () -> idx == 0 ? SequentialProcessor.run(ds, cols)
                            : ParallelProcessor.run(ds, cols, w, idx == 1 ? Mode.COLUMN_WISE : Mode.ROW_WISE, pm, d, st.monitor, st.progress),
                    rep -> {
                        table.getItems().setAll(rep.results());
                        summary.setText(String.format("%s | time = %.3f ms | workers = %d | values processed = %,d",
                                rep.label(), rep.elapsedMs(), rep.workers(), rep.valuesProcessed()));
                    },
                    () -> run.setDisable(false));
        });

        Label formulas = new Label("Population: σ² = Σ(x−μ)² / N, σ = √σ²    |    Sample: s² = Σ(x−x̄)² / (N−1), s = √s²\n"
                + "Parallel partial results are merged with Chan's formula (variances are NOT averaged). "
                + "Priority is only a scheduling hint. Demo delay (ms per task) only makes threads visible in the Worker Monitor and slows the run.");
        formulas.setWrapText(true);
        formulas.getStyleClass().add("hint-label");

        HBox controls = new HBox(8, new Label("Mode:"), modeBox, new Label("Workers:"), workers, new Label("Priority:"), prio,
                new Label("Demo delay ms:"), delay, run, bar);
        VBox box = new VBox(8, controls, formulas, summary, table);
        box.getStyleClass().add("section-box");
        setContent(box);
    }
}
