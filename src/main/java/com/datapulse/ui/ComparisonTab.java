package com.datapulse.ui;

import com.datapulse.model.Dataset;
import com.datapulse.model.ProcessingReport;
import com.datapulse.parallel.ParallelProcessor;
import com.datapulse.parallel.ParallelProcessor.Mode;
import com.datapulse.parallel.ParallelProcessor.PriorityMode;
import com.datapulse.parallel.SequentialProcessor;
import com.datapulse.utils.Compare;
import java.util.ArrayList;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Module I: measured comparison of sequential and parallel execution (speedup, efficiency). */
public final class ComparisonTab extends Tab {
    public ComparisonTab(AppState st) {
        super("Sequential vs Parallel");
        setClosable(false);
        ComboBox<String> modeBox = new ComboBox<>(FXCollections.observableArrayList("Column-wise", "Row-wise"));
        modeBox.getSelectionModel().select(1);
        Spinner<Integer> workers = new Spinner<>(1, 64, st.configuredWorkers.get());
        Spinner<Integer> repeats = new Spinner<>(1, 10, 3);
        Button run = new Button("Run comparison");
        TextArea out = new TextArea("Results will appear here. Nothing is pre-filled: every number is measured on your machine.");
        out.setEditable(false);
        VBox.setVgrow(out, Priority.ALWAYS);

        run.setOnAction(e -> {
            Dataset ds = st.dataset.get();
            if (ds == null) { UiUtil.info("Import a dataset first (Dataset Import tab)."); return; }
            List<Integer> cols = new ArrayList<>(st.selectedColumns);
            if (cols.isEmpty()) { UiUtil.info("Select at least one numerical column."); return; }
            int w = workers.getValue();
            int reps = repeats.getValue();
            Mode mode = modeBox.getSelectionModel().getSelectedIndex() == 0 ? Mode.COLUMN_WISE : Mode.ROW_WISE;
            run.setDisable(true);
            out.setText("Running (1 untimed warm-up + " + reps + " timed runs of each mode)...");
            UiUtil.<String>runAsync(() -> {
                SequentialProcessor.run(ds, cols); // warm-up so JIT compilation is not counted
                ParallelProcessor.run(ds, cols, w, mode, PriorityMode.ALL_NORMAL, 0, st.monitor, st.progress);
                double seqSum = 0, parSum = 0;
                ProcessingReport lastSeq = null, lastPar = null;
                StringBuilder runs = new StringBuilder();
                for (int i = 1; i <= reps; i++) {
                    lastSeq = SequentialProcessor.run(ds, cols);
                    lastPar = ParallelProcessor.run(ds, cols, w, mode, PriorityMode.ALL_NORMAL, 0, st.monitor, st.progress);
                    seqSum += lastSeq.elapsedMs();
                    parSum += lastPar.elapsedMs();
                    runs.append(String.format("  run %d: sequential %.3f ms | parallel %.3f ms%n", i, lastSeq.elapsedMs(), lastPar.elapsedMs()));
                }
                double seq = seqSum / reps, par = parSum / reps;
                double speedup = par > 0 ? seq / par : Double.NaN;           // Speedup = Ts / Tp
                double eff = Double.isNaN(speedup) ? Double.NaN : speedup / w; // Efficiency = Speedup / workers
                boolean same = Compare.matches(lastSeq.results(), lastPar.results());
                return String.format("Dataset size (values processed): %,d in %d column(s)%n"
                        + "Parallel mode: %s with %d worker thread(s) (logical processors: %d)%n%n"
                        + "Sequential average : %.3f ms%nParallel average   : %.3f ms%n"
                        + "Speedup            : %s%nEfficiency         : %s%n"
                        + "Results identical (tolerance 1e-9): %s%n%nIndividual runs:%n%s%n"
                        + "Notes:%n- Speedup = Ts / Tp ; Efficiency = Speedup / workers.%n"
                        + "- Parallel time includes thread creation and synchronization overhead; for small datasets sequential can be faster.%n"
                        + "- Column-wise mode can use at most as many threads as there are selected columns.%n"
                        + "- Memory bandwidth, sorting for the median and the OS scheduler limit the achievable speedup.",
                        lastSeq.valuesProcessed(), cols.size(), lastPar.label(), w, Runtime.getRuntime().availableProcessors(),
                        seq, par, Double.isNaN(speedup) ? "N/A" : String.format("%.3f x", speedup),
                        Double.isNaN(eff) ? "N/A" : String.format("%.1f %%", eff * 100), same ? "YES" : "NO - investigate", runs);
            }, out::setText, () -> run.setDisable(false));
        });

        VBox box = new VBox(8, new HBox(8, new Label("Parallel mode:"), modeBox, new Label("Workers:"), workers,
                new Label("Timed repeats:"), repeats, run), out);
        box.getStyleClass().add("section-box");
        setContent(box);
    }
}
