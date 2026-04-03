package org.example.invaders.rocketblasters;

import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.input.KeyCode;
import javafx.scene.paint.Color;
import org.example.invaders.rocketblasters.net.NetLink;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class H2HGameController {

    @FXML private Canvas canvas;
    @FXML private Label lblP1, lblP2, lblTimer, lblGameOver;
    @FXML private VBox gameOverBox;

    private GraphicsContext g;
    private NetLink link;
    private int playerId = 1;

    private double p1x = 100, p2x = 700;
    private final double p1y = 560, p2y = 60;
    private final double width = 40, height = 20;
    private final double bulletSpeed = 400;

    private boolean left, right, shooting;
    private double shootCooldown = 0;

    private int p1hp = 5, p2hp = 5;
    private int p1score = 0, p2score = 0;

    private final List<Bullet> bullets = new ArrayList<>();
    private AnimationTimer loop;

    private final double matchDuration = 180.0; // 3 minutes
    private double timeLeft = matchDuration;
    private boolean gameOver = false;

    public void setNetLink(NetLink link, int playerId) {
        this.link = link;
        this.playerId = playerId;
        startLoop();
    }

    @FXML
    public void initialize() {
        g = canvas.getGraphicsContext2D();
        Platform.runLater(this::bindKeys);
    }

    private void bindKeys() {
        canvas.getScene().setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.A || e.getCode() == KeyCode.LEFT)  left = true;
            if (e.getCode() == KeyCode.D || e.getCode() == KeyCode.RIGHT) right = true;
            if (e.getCode() == KeyCode.SPACE) shooting = true;
        });
        canvas.getScene().setOnKeyReleased(e -> {
            if (e.getCode() == KeyCode.A || e.getCode() == KeyCode.LEFT)  left = false;
            if (e.getCode() == KeyCode.D || e.getCode() == KeyCode.RIGHT) right = false;
            if (e.getCode() == KeyCode.SPACE) shooting = false;
        });
    }

    private void startLoop() {
        loop = new AnimationTimer() {
            long last = System.nanoTime();
            @Override
            public void handle(long now) {
                double dt = (now - last) / 1e9;
                last = now;
                update(dt);
                render();
            }
        };
        loop.start();
    }

    private void update(double dt) {
        if (gameOver) return;

        int dir = 0;
        if (left)  { dir = -1; move(dir, dt); }
        if (right) { dir = 1;  move(dir, dt); }
        if (dir != 0 && link != null) link.send("MOVE:" + playerId + ":" + dir);

        shootCooldown -= dt;
        if (shooting && shootCooldown <= 0) {
            double bx = (playerId == 1 ? p1x : p2x) + width/2 - 2;
            double by = (playerId == 1 ? p1y - 10 : p2y + 20);
            double vy = (playerId == 1 ? -bulletSpeed : bulletSpeed);
            bullets.add(new Bullet(bx, by, vy, playerId));
            if (link != null) link.send("SHOT:" + playerId + ":" + bx + ":" + by);
            shootCooldown = 0.4;
        }

        // bullets + collisions
        for (Iterator<Bullet> it = bullets.iterator(); it.hasNext();) {
            Bullet b = it.next();
            b.y += b.vy * dt;

            if (b.owner == 1 && b.y <= p2y + height && b.y >= p2y &&
                    b.x >= p2x && b.x <= p2x + width) {
                p2hp--; p1score++; if (link != null) link.send("HIT:2"); it.remove();
            } else if (b.owner == 2 && b.y + 5 >= p1y && b.y <= p1y + height &&
                    b.x >= p1x && b.x <= p1x + width) {
                p1hp--; p2score++; if (link != null) link.send("HIT:1"); it.remove();
            } else if (b.y < 0 || b.y > canvas.getHeight()) {
                it.remove();
            }
        }

        timeLeft -= dt;
        if (timeLeft <= 0) { timeLeft = 0; checkTimeWin(); }

        if (p1hp <= 0 || p2hp <= 0) handleGameEnd();
        updateHUD();
    }

    private void updateHUD() {
        lblP1.setText("Green HP: " + p1hp);
        lblP2.setText("Red HP: " + p2hp);
        lblTimer.setText(String.format("%02d:%02d", (int)(timeLeft/60), (int)(timeLeft%60)));
    }

    private void move(int dir, double dt) {
        double dx = dir * 220 * dt;
        if (playerId == 1) p1x = clamp(p1x + dx, 0, 860);
        else p2x = clamp(p2x + dx, 0, 860);
    }

    // inbound events from NetLink
    public void onRemoteMove(int id, int dir) {
        double dx = dir * 12;
        if (id == 1) p1x = clamp(p1x + dx, 0, 860);
        else p2x = clamp(p2x + dx, 0, 860);
    }
    public void onRemoteShot(int id, double bx, double by) {
        double vy = (id == 1 ? -bulletSpeed : bulletSpeed);
        bullets.add(new Bullet(bx, by, vy, id));
    }
    public void onRemoteHit(int targetId) {
        if (targetId == 1) p1hp--; else p2hp--;
    }

    private void checkTimeWin() {
        if (gameOver) return;
        String msg;
        if (p1hp == p2hp) {
            if (p1score > p2score) msg = "Green wins (score)!";
            else if (p2score > p1score) msg = "Red wins (score)!";
            else msg = "Draw!";
        } else if (p1hp > p2hp) msg = "Green wins (time)!";
        else msg = "Red wins (time)!";
        showGameOver(msg);
    }

    private void handleGameEnd() {
        if (gameOver) return;
        String msg = (p1hp <= 0 && p2hp <= 0) ? "Draw!"
                : (p1hp <= 0 ? "Red wins!" : "Green wins!");
        showGameOver(msg);
    }

    private void showGameOver(String msg) {
        gameOver = true;
        if (loop != null) loop.stop();
        lblGameOver.setText(msg);
        gameOverBox.setVisible(true);
    }

    private void render() {
        g.setFill(Color.web("#0b1220"));
        g.fillRect(0, 0, 900, 620);
        g.setFill(Color.LIMEGREEN); g.fillRect(p1x, p1y, width, height);
        g.setFill(Color.CRIMSON);   g.fillRect(p2x, p2y, width, height);
        g.setFill(Color.YELLOW);
        for (Bullet b : bullets) g.fillRect(b.x, b.y, 4, 8);
    }

    private double clamp(double x, double min, double max) {
        return Math.max(min, Math.min(x, max));
    }

    // ---- synced rematch / exit ----
    public void remoteRestart() {
        gameOverBox.setVisible(false);
        gameOver = false;
        p1hp = p2hp = 5;
        p1score = p2score = 0;
        timeLeft = matchDuration;
        bullets.clear();
        startLoop();
    }
    public void remoteExit() {
        if (loop != null) loop.stop();
        gameOver = true;
        MainApp.setRoot("/org/example/invaders/rocketblasters/Menu.fxml");
    }

    @FXML private void onRestart() {
        if (link != null) link.send("RESTART");
        remoteRestart();
    }
    @FXML private void onBackToMenu() {
        if (link != null) link.send("EXIT");
        remoteExit();
    }

    private static class Bullet {
        double x, y, vy; int owner;
        Bullet(double x,double y,double vy,int owner){ this.x=x; this.y=y; this.vy=vy; this.owner=owner; }
    }
}
