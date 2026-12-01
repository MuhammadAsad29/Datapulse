package com.datapulse.ui;

import com.datapulse.model.StatsResult;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.scene.control.Alert;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

/** Small GUI helpers. Background work always runs in a Task; results come back on the JavaFX thread. */
public final class UiUtil {
    private UiUtil() { }

    public static String num(double v) {
        return (Double.isNaN(v) || Double.isInfinite(v)) ? "N/A" : String.format(Locale.US, "%.6f", v);
    }

    public static void info(String message) {
        Platform.runLater(() -> {
            Alert a = new Alert(Alert.AlertType.INFORMATION);
            a.setHeaderText(null);
            a.setContentText(message);
            a.show();
        });
    }

    public static void error(String title, Throwable t) {
        Platform.runLater(() -> {
            Alert a = new Alert(Alert.AlertType.ERROR);
            a.setTitle(title);
            a.setHeaderText(title);
            a.setContentText(t.getMessage() != null ? t.getMessage() : t.toString());
            a.show();
        });
    }

    /** Runs work on a background thread; onOk runs on the JavaFX thread; finallyAction always runs afterwards. */
    public static <T> void runAsync(Callable<T> work, Consumer<T> onOk, Runnable finallyAction) {
        Task<T> task = new Task<>() {
            @Override protected T call() throws Exception { return work.call(); }
        };
        task.setOnSucceeded(e -> {
            try { onOk.accept(task.getValue()); }
            finally { if (finallyAction != null) finallyAction.run(); }
        });
        task.setOnFailed(e -> {
            error("Operation failed", task.getException());
            if (finallyAction != null) finallyAction.run();
        });
        Thread t = new Thread(task, "DataPulse-Task");
        t.setDaemon(true);
        t.start();
    }

    public static <T> TableColumn<T, String> col(String title, Function<T, String> f, double width) {
        TableColumn<T, String> c = new TableColumn<>(title);
        c.setCellValueFactory(cd -> new SimpleStringProperty(f.apply(cd.getValue())));
        c.setPrefWidth(width);
        return c;
    }

    public static TableView<StatsResult> statsTable() {
        TableView<StatsResult> t = new TableView<>();
        t.getColumns().add(UiUtil.<StatsResult>col("Column", StatsResult::column, 110));
        t.getColumns().add(UiUtil.<StatsResult>col("Count", r -> String.valueOf(r.count()), 80));
        t.getColumns().add(UiUtil.<StatsResult>col("Excluded", r -> String.valueOf(r.excluded()), 70));
        t.getColumns().add(UiUtil.<StatsResult>col("Sum", r -> num(r.sum()), 110));
        t.getColumns().add(UiUtil.<StatsResult>col("Mean", r -> num(r.mean()), 100));
        t.getColumns().add(UiUtil.<StatsResult>col("Median", r -> num(r.median()), 100));
        t.getColumns().add(UiUtil.<StatsResult>col("Min", r -> num(r.min()), 100));
        t.getColumns().add(UiUtil.<StatsResult>col("Max", r -> num(r.max()), 100));
        t.getColumns().add(UiUtil.<StatsResult>col("Range", r -> num(r.range()), 100));
        t.getColumns().add(UiUtil.<StatsResult>col("Pop. Var (σ²)", r -> num(r.popVariance()), 120));
        t.getColumns().add(UiUtil.<StatsResult>col("Sample Var (s²)", r -> num(r.sampleVariance()), 120));
        t.getColumns().add(UiUtil.<StatsResult>col("Pop. Std (σ)", r -> num(r.popStd()), 110));
        t.getColumns().add(UiUtil.<StatsResult>col("Sample Std (s)", r -> num(r.sampleStd()), 110));
        return t;
    }
}
