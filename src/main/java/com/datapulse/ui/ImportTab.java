package com.datapulse.ui;

import com.datapulse.model.Dataset;
import com.datapulse.service.DatasetLoader;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Spinner;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

/** Module A: import CSV / Excel, preview, detect numeric columns, choose columns. */
public final class ImportTab extends Tab {
    private final AppState st;
    private final TableView<String[]> preview = new TableView<>();
    private final ListView<String> numericList = new ListView<>();
    private final List<Integer> numericIdx = new ArrayList<>();
    private final Label info = new Label("No dataset loaded.");
    private final TextArea details = new TextArea();

    public ImportTab(AppState st) {
        super("Dataset Import");
        this.st = st;
        setClosable(false);

        Button importBtn = new Button("Import CSV / Excel...");
        Button genBtn = new Button("Generate synthetic dataset");
        TextField rowsField = new TextField("2000000");
        rowsField.setPrefColumnCount(9);
        Spinner<Integer> colsSpin = new Spinner<>(1, 8, 3);

        importBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Choose a dataset");
            fc.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter("Datasets (*.csv, *.xlsx, *.xls)", "*.csv", "*.xlsx", "*.xls"),
                    new FileChooser.ExtensionFilter("All files", "*.*"));
            File f = fc.showOpenDialog(importBtn.getScene().getWindow());
            if (f == null) return;
            importBtn.setDisable(true);
            UiUtil.<Dataset>runAsync(() -> DatasetLoader.load(f), this::show, () -> importBtn.setDisable(false));
        });

        genBtn.setOnAction(e -> {
            int rows;
            try { rows = Integer.parseInt(rowsField.getText().trim()); }
            catch (NumberFormatException ex) { rows = -1; }
            if (rows < 1000 || rows > 10_000_000) {
                UiUtil.info("Enter a whole number of rows between 1,000 and 10,000,000.");
                return;
            }
            int r = rows;
            int c = colsSpin.getValue();
            genBtn.setDisable(true);
            UiUtil.<Dataset>runAsync(() -> Dataset.synthetic("synthetic (" + r + " rows)", r, c, 12345L), this::show,
                    () -> genBtn.setDisable(false));
        });

        numericList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        numericList.getSelectionModel().getSelectedIndices().addListener((ListChangeListener<Integer>) ch -> {
            List<Integer> sel = new ArrayList<>();
            for (int i : numericList.getSelectionModel().getSelectedIndices()) {
                if (i >= 0 && i < numericIdx.size()) sel.add(numericIdx.get(i));
            }
            st.selectedColumns.setAll(sel);
        });

        details.setEditable(false);
        details.setPrefRowCount(7);
        Label policy = new Label("Missing/invalid policy: empty cells and non-numeric text are EXCLUDED from the "
                + "calculation of that column and counted in 'Excluded'. The original data is never changed.");
        policy.getStyleClass().add("hint-label");
        policy.setWrapText(true);

        VBox left = new VBox(6, new Label("Numerical columns (select one or more):"), numericList);
        left.setPrefWidth(260);
        VBox.setVgrow(numericList, Priority.ALWAYS);
        SplitPane split = new SplitPane(left, preview);
        split.setDividerPositions(0.2);
        VBox.setVgrow(split, Priority.ALWAYS);

        HBox top = new HBox(8, importBtn, new Label("   or synthetic rows:"), rowsField, new Label("columns:"), colsSpin, genBtn);
        VBox box = new VBox(8, top, policy, info, split, new Label("Column report:"), details);
        box.getStyleClass().add("section-box");
        setContent(box);
    }

    private void show(Dataset ds) {
        st.dataset.set(ds);
        info.setText(String.format("Dataset: %s | rows: %,d | columns: %d | numerical columns: %d | preview shows first %d rows",
                ds.getName(), ds.getRowCount(), ds.getColumnCount(), countNumeric(ds), ds.getPreviewRows().size()));
        preview.getColumns().clear();
        for (int c = 0; c < ds.getColumnCount(); c++) {
            final int ci = c;
            TableColumn<String[], String> col = new TableColumn<>(ds.getColumnNames().get(c));
            col.setCellValueFactory(cd -> new SimpleStringProperty(
                    ci < cd.getValue().length && cd.getValue()[ci] != null ? cd.getValue()[ci] : ""));
            preview.getColumns().add(col);
        }
        preview.setItems(FXCollections.observableArrayList(ds.getPreviewRows()));

        numericIdx.clear();
        numericList.getItems().clear();
        StringBuilder sb = new StringBuilder();
        for (int c = 0; c < ds.getColumnCount(); c++) {
            long valid = ds.getRowCount() - ds.excluded(c);
            sb.append(String.format("%-20s numeric=%-5s valid=%,d empty=%,d invalid(non-numeric)=%,d%n",
                    ds.getColumnNames().get(c), ds.isNumeric(c), valid, ds.emptyCount(c), ds.invalidCount(c)));
            if (ds.isNumeric(c)) {
                numericIdx.add(c);
                numericList.getItems().add(ds.getColumnNames().get(c) + "  (valid " + valid + ", excluded " + ds.excluded(c) + ")");
            }
        }
        details.setText(sb.toString());
        numericList.getSelectionModel().selectAll();
    }

    private static int countNumeric(Dataset ds) {
        int n = 0;
        for (int c = 0; c < ds.getColumnCount(); c++) if (ds.isNumeric(c)) n++;
        return n;
    }
}
