package com.datapulse.ui;

import com.datapulse.parallel.ArrayDemo;
import java.util.List;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Modules K and L: multiple-array thread demo and the Java-thread equivalent of the OpenMP "hello" lab. */
public final class ArraysTab extends Tab {
    public ArraysTab() {
        super("Array & Thread Demos");
        setClosable(false);
        Spinner<Integer> size = new Spinner<>(10, 20_000_000, 1_000_000, 100_000);
        Spinner<Integer> threads = new Spinner<>(2, 16, 4);
        Button arrays = new Button("Run multi-array demo");
        Button hello = new Button("Run parallel hello demo");
        TextArea out = new TextArea();
        out.setEditable(false);
        VBox.setVgrow(out, Priority.ALWAYS);

        arrays.setOnAction(e -> {
            arrays.setDisable(true);
            int n = size.getValue();
            UiUtil.<List<String>>runAsync(() -> ArrayDemo.runArrays(n),
                    lines -> out.setText(String.join("\n", lines) + "\n\n(The order of thread messages can change from run to run.)"),
                    () -> arrays.setDisable(false));
        });
        hello.setOnAction(e -> {
            hello.setDisable(true);
            int n = threads.getValue();
            UiUtil.<List<String>>runAsync(() -> ArrayDemo.runHello(n),
                    lines -> out.setText(String.join("\n", lines)
                            + "\n\nThis is a Java-thread equivalent of the basic OpenMP parallel-hello lab. It does NOT use the OpenMP library; "
                            + "OpenMP is a C/C++ API. The order of the messages is not deterministic."),
                    () -> hello.setDisable(false));
        });
        VBox box = new VBox(8, new HBox(8, new Label("Array size:"), size, arrays),
                new HBox(8, new Label("Threads:"), threads, hello), out);
        box.getStyleClass().add("section-box");
        setContent(box);
    }
}
