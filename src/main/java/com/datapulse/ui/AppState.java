package com.datapulse.ui;

import com.datapulse.distributed.DistributedMaster;
import com.datapulse.model.Dataset;
import com.datapulse.parallel.ProgressTracker;
import com.datapulse.parallel.WorkerMonitor;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/** State shared by all tabs (always touched on the JavaFX thread, except monitor/progress which are thread-safe). */
public final class AppState {
    public final ObjectProperty<Dataset> dataset = new SimpleObjectProperty<>();
    public final ObservableList<Integer> selectedColumns = FXCollections.observableArrayList();
    public final IntegerProperty configuredWorkers =
            new SimpleIntegerProperty(Math.min(64, Runtime.getRuntime().availableProcessors()));
    public final WorkerMonitor monitor = new WorkerMonitor();
    public final ProgressTracker progress = new ProgressTracker();
    public final DistributedMaster master = new DistributedMaster();
}
