package org.example.invaders.rocketblasters;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import org.example.invaders.rocketblasters.net.NetLink;

import java.net.ServerSocket;
import java.net.Socket;

public class HeadToHeadController {

    @FXML private TextField portField;
    @FXML private TextField hostField;
    @FXML private TextField joinPortField;
    @FXML private Label statusLabel;

    @FXML
    public void initialize() {
        portField.setText("5555");
        joinPortField.setText("5555");
        hostField.setText("127.0.0.1");
    }

    @FXML
    private void onHost() {
        int port = parse(portField.getText(), 5555);
        new Thread(() -> {
            try (ServerSocket ss = new ServerSocket(port)) {
                setStatus("Waiting for client on " + port + " …");
                Socket client = ss.accept();
                setStatus("Client connected: " + client.getInetAddress().getHostAddress());
                Platform.runLater(() -> launchGame(client, 1)); // host = player 1
            } catch (Exception e) { setStatus("Error: " + e.getMessage()); }
        }, "H2H-Host").start();
    }

    @FXML
    private void onJoin() {
        String host = hostField.getText().trim();
        int port = parse(joinPortField.getText(), 5555);
        new Thread(() -> {
            try {
                Socket sock = new Socket(host, port);
                setStatus("Connected to " + host + ":" + port);
                Platform.runLater(() -> launchGame(sock, 2)); // client = player 2
            } catch (Exception e) { setStatus("Error: " + e.getMessage()); }
        }, "H2H-Join").start();
    }

    @FXML
    private void onBackToMenu() {
        MainApp.setRoot("/org/example/invaders/rocketblasters/Menu.fxml");
    }

    private void launchGame(Socket sock, int playerId) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(
                    "/org/example/invaders/rocketblasters/H2HGameView.fxml"));
            Parent root = loader.load();
            H2HGameController gc = loader.getController();
            NetLink link = new NetLink(sock, gc, playerId);
            gc.setNetLink(link, playerId);
            new Thread(link, "NetLink").start();
            MainApp.PRIMARY_STAGE.getScene().setRoot(root);
        } catch (Exception e) {
            setStatus("Launch failed: " + e.getMessage());
        }
    }

    private int parse(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }
    private void setStatus(String s) { Platform.runLater(() -> statusLabel.setText("Status: " + s)); }
}
