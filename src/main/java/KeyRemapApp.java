import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;

import java.util.Optional;

public class KeyRemapApp extends Application {

    private final KeyboardHookService hookService = new KeyboardHookService();
    private final ObservableList<KeyMapping> mappings = FXCollections.observableArrayList();

    private Circle statusDot;
    private Label statusLabel;
    private Button startBtn;
    private Button stopBtn;
    private TableView<KeyMapping> table;
    private boolean captureActive;

    // ---- Key mapping model ----

    public static class KeyMapping {
        private final int fromVk;
        private final int toVk;

        public KeyMapping(int fromVk, int toVk) {
            this.fromVk = fromVk;
            this.toVk = toVk;
        }

        public int getFromVk() { return fromVk; }
        public int getToVk() { return toVk; }

        public String getFromKey() { return VkKeyNames.getKeyName(fromVk); }
        public String getToKey() { return VkKeyNames.getKeyName(toVk); }
    }

    // ---- Lifecycle ----

    @Override
    public void start(Stage primaryStage) {
        VBox root = new VBox(12);
        root.setPadding(new Insets(18));
        root.getChildren().addAll(
                buildTitle(),
                buildStatusBar(),
                buildTable(),
                buildTableButtons(),
                buildControlBar()
        );

        Scene scene = new Scene(root, 520, 460);
        primaryStage.setTitle("Key Remapper");
        primaryStage.setScene(scene);
        primaryStage.setOnCloseRequest(e -> hookService.stop());
        primaryStage.show();
    }

    @Override
    public void stop() {
        hookService.stop();
    }

    // ---- Title ----

    private Label buildTitle() {
        Label title = new Label("Key Remapper");
        title.setFont(Font.font("System", FontWeight.BOLD, 20));
        return title;
    }

    // ---- Status bar ----

    private HBox buildStatusBar() {
        statusDot = new Circle(5);
        statusDot.setFill(Color.CRIMSON);

        statusLabel = new Label("Hook Stopped");
        statusLabel.setFont(Font.font("System", FontWeight.NORMAL, 13));

        HBox bar = new HBox(8, statusDot, statusLabel);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(6, 10, 6, 10));
        bar.setStyle("-fx-background-color: #f0f0f0; -fx-background-radius: 4;");
        return bar;
    }

    private void updateStatus(boolean running) {
        if (running) {
            statusDot.setFill(Color.LIMEGREEN);
            statusLabel.setText("Hook Running — remapping active");
            startBtn.setDisable(true);
            stopBtn.setDisable(false);
        } else {
            statusDot.setFill(Color.CRIMSON);
            statusLabel.setText("Hook Stopped");
            startBtn.setDisable(false);
            stopBtn.setDisable(true);
        }
    }

    // ---- Table ----

    private TableView<KeyMapping> buildTable() {
        table = new TableView<>();
        table.setItems(mappings);
        table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("No mappings configured.\nClick '+ Add Mapping' to start."));

        TableColumn<KeyMapping, String> fromCol = new TableColumn<>("Original Key");
        fromCol.setCellValueFactory(new PropertyValueFactory<>("fromKey"));

        TableColumn<KeyMapping, String> arrowCol = new TableColumn<>("");
        arrowCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty("→"));
        arrowCol.setCellFactory(col -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? "" : "→");
                setAlignment(Pos.CENTER);
                setFont(Font.font("System", FontWeight.BOLD, 16));
            }
        });
        arrowCol.setMaxWidth(50);
        arrowCol.setMinWidth(50);
        arrowCol.setResizable(false);

        TableColumn<KeyMapping, String> toCol = new TableColumn<>("Remapped To");
        toCol.setCellValueFactory(new PropertyValueFactory<>("toKey"));

        table.getColumns().addAll(fromCol, arrowCol, toCol);
        VBox.setVgrow(table, Priority.ALWAYS);
        return table;
    }

    // ---- Table action buttons ----

    private HBox buildTableButtons() {
        Button addBtn = new Button("+ Add Mapping");
        Button removeBtn = new Button("− Remove Selected");
        Button clearBtn = new Button("Clear All");

        addBtn.setOnAction(e -> showCaptureDialog());
        removeBtn.setOnAction(e -> removeSelected());
        clearBtn.setOnAction(e -> clearAll());

        HBox bar = new HBox(10, addBtn, removeBtn, clearBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    private void removeSelected() {
        KeyMapping selected = table.getSelectionModel().getSelectedItem();
        if (selected != null) {
            hookService.removeMapping(selected.getFromVk());
            mappings.remove(selected);
        }
    }

    private void clearAll() {
        hookService.clearMappings();
        mappings.clear();
    }

    // ---- Start / Stop bar ----

    private HBox buildControlBar() {
        startBtn = new Button("▶ Start Hook");
        stopBtn = new Button("■ Stop Hook");
        stopBtn.setDisable(true);

        startBtn.setPrefWidth(140);
        stopBtn.setPrefWidth(140);

        startBtn.setOnAction(e -> {
            // Sync current mappings to the service before starting
            syncMappingsToService();
            hookService.start();
            updateStatus(true);
        });

        stopBtn.setOnAction(e -> {
            hookService.stop();
            updateStatus(false);
        });

        HBox bar = new HBox(12, startBtn, stopBtn);
        bar.setAlignment(Pos.CENTER);
        bar.setPadding(new Insets(8, 0, 0, 0));
        return bar;
    }

    // ---- Capture dialog ----

    private void showCaptureDialog() {
        if (captureActive) return;
        captureActive = true;

        boolean hookWasRunning = hookService.isRunning();
        if (!hookWasRunning) {
            syncMappingsToService();
            hookService.start();
            updateStatus(true);
        }

        Stage dialog = new Stage();
        dialog.initOwner(table.getScene().getWindow());
        dialog.setTitle("Add Key Mapping");

        Label instruction = new Label("Press the SOURCE key — the key you want to change");
        instruction.setFont(Font.font("System", FontWeight.NORMAL, 14));
        instruction.setWrapText(true);

        Label sourceLabel = new Label("?");
        sourceLabel.setFont(Font.font("System", FontWeight.BOLD, 28));
        sourceLabel.setTextFill(Color.DODGERBLUE);

        Label arrowLabel = new Label("→");
        arrowLabel.setFont(Font.font("System", FontWeight.BOLD, 28));

        Label targetLabel = new Label("?");
        targetLabel.setFont(Font.font("System", FontWeight.BOLD, 28));
        targetLabel.setTextFill(Color.FORESTGREEN);

        HBox keysRow = new HBox(15, sourceLabel, arrowLabel, targetLabel);
        keysRow.setAlignment(Pos.CENTER);

        Button cancelBtn = new Button("Cancel");
        Button confirmBtn = new Button("Confirm");
        confirmBtn.setDisable(true);
        confirmBtn.setDefaultButton(true);

        HBox btnRow = new HBox(12, cancelBtn, confirmBtn);
        btnRow.setAlignment(Pos.CENTER);

        VBox content = new VBox(18, instruction, keysRow, btnRow);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(25));
        content.setPrefWidth(380);
        content.setPrefHeight(200);

        Scene dialogScene = new Scene(content);
        dialog.setScene(dialogScene);
        dialog.setResizable(false);

        // Capture state
        final int[] sourceVk = {-1};
        final int[] targetVk = {-1};

        // Source capture
        hookService.captureNextKey(vk -> {
            sourceVk[0] = vk;
            Platform.runLater(() -> {
                sourceLabel.setText(VkKeyNames.getKeyName(vk));
                sourceLabel.setTextFill(Color.DODGERBLUE);
                instruction.setText("Press the TARGET key — the key you want it to become");

                // Target capture
                hookService.captureNextKey(vk2 -> {
                    targetVk[0] = vk2;
                    Platform.runLater(() -> {
                        targetLabel.setText(VkKeyNames.getKeyName(vk2));
                        targetLabel.setTextFill(Color.FORESTGREEN);
                        instruction.setText("Mapping ready. Confirm or Cancel.");
                        confirmBtn.setDisable(false);
                    });
                });
            });
        });

        cancelBtn.setOnAction(e -> {
            hookService.cancelCapture();
            captureActive = false;
            dialog.close();
        });

        confirmBtn.setOnAction(e -> {
            int sv = sourceVk[0];
            int tv = targetVk[0];
            if (sv < 0 || tv < 0 || sv == tv) {
                captureActive = false;
                dialog.close();
                return;
            }

            // Check for duplicate source key
            KeyMapping existing = null;
            for (KeyMapping m : mappings) {
                if (m.getFromVk() == sv) {
                    existing = m;
                    break;
                }
            }

            if (existing != null) {
                Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
                alert.initOwner(dialog);
                alert.setTitle("Duplicate Mapping");
                alert.setHeaderText("Key '" + VkKeyNames.getKeyName(sv) +
                        "' is already mapped to '" + VkKeyNames.getKeyName(existing.getToVk()) + "'.");
                alert.setContentText("Update it to '" + VkKeyNames.getKeyName(tv) + "' instead?");

                Optional<ButtonType> result = alert.showAndWait();
                if (result.isEmpty() || result.get() != ButtonType.OK) {
                    captureActive = false;
                    dialog.close();
                    return;
                }
                hookService.removeMapping(sv);
                mappings.remove(existing);
            }

            hookService.addMapping(sv, tv);
            mappings.add(new KeyMapping(sv, tv));
            captureActive = false;
            dialog.close();
        });

        dialog.setOnCloseRequest(e -> {
            hookService.cancelCapture();
            captureActive = false;
            if (!hookWasRunning) {
                hookService.stop();
                updateStatus(false);
            }
        });

        dialog.show();
    }

    // ---- Helpers ----

    private void syncMappingsToService() {
        hookService.clearMappings();
        for (KeyMapping m : mappings) {
            hookService.addMapping(m.getFromVk(), m.getToVk());
        }
    }
}
