package org.example.invaders.rocketblasters;

import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputDialog;
import org.example.invaders.rocketblasters.util.GameMode;
import org.example.invaders.rocketblasters.util.HighScore;

import java.util.Optional;

public class MenuController {
    @FXML private Label bestLabel;

    public static GameMode SELECTED_MODE = GameMode.SINGLE_PLAYER;
    public static String PLAYER_NAME = "Player";

    @FXML
    public void initialize() {
        int best = HighScore.loadBest();
        bestLabel.setText("Best: " + best);
    }

    @FXML
    private void onSinglePlayer() {
        SELECTED_MODE = GameMode.SINGLE_PLAYER;
        MainApp.setRoot("/org/example/invaders/rocketblasters/GameView.fxml");
    }

    @FXML
    private void onMultiplayerRanked() {
        TextInputDialog d = new TextInputDialog(PLAYER_NAME);
        d.setHeaderText("Enter your player name");
        d.setTitle("Multiplayer Ranked");
        Optional<String> name = d.showAndWait();
        if (name.isEmpty() || name.get().trim().isEmpty()) return;

        PLAYER_NAME = name.get().trim();
        SELECTED_MODE = GameMode.MULTIPLAYER_RANKED;
        MainApp.setRoot("/org/example/invaders/rocketblasters/GameView.fxml");
    }

    @FXML
    private void onHeadToHead() {
        SELECTED_MODE = GameMode.HEAD_TO_HEAD;
        MainApp.setRoot("/org/example/invaders/rocketblasters/BattleView.fxml");
    }

    @FXML
    private void onLeaderboard() {
        MainApp.setRoot("/org/example/invaders/rocketblasters/LeaderboardView.fxml");
    }

    @FXML private void onQuit()  { MainApp.PRIMARY_STAGE.close(); }

    static void info(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, msg);
        a.setTitle(title); a.setHeaderText(null); a.showAndWait();
    }
}
