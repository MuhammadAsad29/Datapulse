package com.datapulse;

import com.datapulse.ui.AppState;
import com.datapulse.ui.ArraysTab;
import com.datapulse.ui.AnalysisTab;
import com.datapulse.ui.ComparisonTab;
import com.datapulse.ui.DashboardTab;
import com.datapulse.ui.DistributedTab;
import com.datapulse.ui.ImportTab;
import com.datapulse.ui.MonitorTab;
import com.datapulse.ui.PriorityTab;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;

/** JavaFX entry point: one TabPane with one tab per module. */
public class Main extends Application {
    private AppState state;

    @Override
    public void start(Stage stage) {
        state = new AppState();
        TabPane tabs = new TabPane(
                new DashboardTab(state), new ImportTab(state), new AnalysisTab(state), new ComparisonTab(state),
                new MonitorTab(state), new PriorityTab(), new DistributedTab(state), new ArraysTab());
        Scene scene = new Scene(tabs, 1200, 780);
        scene.getStylesheets().add(getClass().getResource("/css/style.css").toExternalForm());
        stage.setTitle("DataPulse - Parallel Dataset Processing & Statistical Analysis");
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        if (state != null) state.master.stopLaunchedWorkers(); // do not leave worker JVMs running
    }

    public static void main(String[] args) { launch(args); }
}
