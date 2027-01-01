package interpreter.view.gui;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class InterpreterApp extends Application {
    @Override
    public void start(Stage stage) {
        stage.setScene(new Scene(new StackPane(), 760, 420));
        stage.setTitle("Toy interpreter");
        stage.show();
    }
}
