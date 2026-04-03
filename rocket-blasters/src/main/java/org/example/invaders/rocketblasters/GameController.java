package org.example.invaders.rocketblasters;

import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.paint.Color;
import org.example.invaders.rocketblasters.model.*;
import org.example.invaders.rocketblasters.util.HighScore;
import org.example.invaders.rocketblasters.util.Sound;

import java.util.*;

public class GameController {

    @FXML private Canvas canvas;
    @FXML private Label scoreLabel;
    @FXML private Label livesLabel;
    @FXML private Label bestLabel;
    @FXML private Button restartBtn;

    private GraphicsContext g;
    private double W, H;

    private Player player;
    private final List<Bullet> bullets = new ArrayList<>();
    private final List<Bullet> enemyBullets = new ArrayList<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Shield> shields = new ArrayList<>();

    private final Random rng = new Random();

    private int score = 0, lives = 3, best = 0;
    private boolean running = true;

    // swarm & shooting
    private double swarmSpeed = 60, swarmDir = 1;
    private final double dropStep = 20;
    private double enemyShootRate = 0.70, enemyShootAccumulator = 0.0;

    // input
    private boolean left, right, shooting;

    private AnimationTimer loop;

    // sprites
    private Image bg, playerImg, enemyImg, bulletImg, enemyBulletImg, shieldImg;

    // ---------- Endless waves ----------
    private int wave = 1;
    private int cols = 9, rows = 4;          // initial formation
    private final double baseSwarmSpeed = 60; // starting swarm speed
    private final double baseShootRate  = 0.70; // starting enemy fire rate

    @FXML
    public void initialize() {
        g = canvas.getGraphicsContext2D();
        W = canvas.getWidth(); H = canvas.getHeight();

        // load assets
        bg            = load("/org/example/invaders/rocketblasters/assets/background.png");
        playerImg     = load("/org/example/invaders/rocketblasters/assets/player.png");
        enemyImg      = load("/org/example/invaders/rocketblasters/assets/enemy1.png");
        bulletImg     = load("/org/example/invaders/rocketblasters/assets/bullet.png");
        enemyBulletImg= load("/org/example/invaders/rocketblasters/assets/enemy_bullet.png");
        shieldImg     = load("/org/example/invaders/rocketblasters/assets/shield.png");

        Sound.preload(
                "/org/example/invaders/rocketblasters/assets/sfx/shoot.wav",
                "/org/example/invaders/rocketblasters/assets/sfx/hit.wav",
                "/org/example/invaders/rocketblasters/assets/sfx/win.wav",
                "/org/example/invaders/rocketblasters/assets/sfx/lose.wav"
        );

        best = HighScore.loadBest();
        bindKeys();

        // Ensure Spacebar goes to the game, not the Restart button
        Platform.runLater(() -> {
            canvas.requestFocus();
            if (restartBtn != null) restartBtn.setFocusTraversable(false);
        });

        setupWorld(true); // fresh game → wave 1
        start();
    }

    private void setupWorld(boolean newGame) {
        if (newGame) {
            score = 0;
            lives = 3;
            wave  = 1;

            shields.clear();
            // build shields once at game start
            double baseY = H - 150;
            for (int i = 0; i < 3; i++) {
                double sx = 140 + i * 220;
                shields.add(new Shield(sx, baseY, 40, 28, 4));
                shields.add(new Shield(sx + 44, baseY, 40, 28, 4));
                shields.add(new Shield(sx + 22, baseY - 22, 40, 28, 4));
            }
        }

        running = true;
        bullets.clear();
        enemyBullets.clear();
        enemies.clear();

        // player
        double pw = 48, ph = 28;
        player = new Player(W/2 - pw/2, H - 70, pw, ph, 260);

        // spawn current wave
        spawnEnemiesForWave();
        refreshHUD();
    }

    private void spawnEnemiesForWave() {
        // scale difficulty by wave number
        rows = Math.min(6, 3 + (wave - 1) / 2);        // 3,4,4,5,5,6…
        cols = Math.min(12, 9 + (wave - 1) % 4);        // 9..12 then wrap a bit
        swarmSpeed    = baseSwarmSpeed + 12 * (wave - 1);
        enemyShootRate= baseShootRate  + 0.08 * (wave - 1);

        double startX = 80, startY = 70, gapX = 60, gapY = 46;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                enemies.add(new Enemy(startX + c*gapX, startY + r*gapY, 40, 26));
            }
        }
        swarmDir = 1;
    }

    private void bindKeys() {
        Platform.runLater(() -> {
            canvas.getScene().setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.A || e.getCode() == KeyCode.LEFT)  left = true;
                if (e.getCode() == KeyCode.D || e.getCode() == KeyCode.RIGHT) right = true;
                if (e.getCode() == KeyCode.SPACE) shooting = true;
                if (e.getCode() == KeyCode.ENTER) onRestart();
                if (e.getCode() == KeyCode.ESCAPE) onBackToMenu();
            });
            canvas.getScene().setOnKeyReleased(e -> {
                if (e.getCode() == KeyCode.A || e.getCode() == KeyCode.LEFT)  left = false;
                if (e.getCode() == KeyCode.D || e.getCode() == KeyCode.RIGHT) right = false;
                if (e.getCode() == KeyCode.SPACE) shooting = false;
            });
        });
    }

    public void start() {
        final long[] last = {System.nanoTime()};
        loop = new AnimationTimer() {
            @Override public void handle(long now) {
                double dt = (now - last[0]) / 1_000_000_000.0;
                last[0] = now;
                update(dt);
                render();
            }
        };
        loop.start();
    }

    private void update(double dt) {
        if (!running) return;

        // Player movement
        double vx = (right ? 1 : 0) - (left ? 1 : 0);
        player.x += vx * player.speed * dt;
        player.x = Math.max(10, Math.min(player.x, W - player.w - 10));

        // Shooting
        player.cooldown -= dt;
        if (shooting && player.cooldown <= 0) {
            bullets.add(new Bullet(player.centerX() - 2, player.y - 10, 4, 12, -420));
            player.cooldown = 0.18;
            Sound.play("/org/example/invaders/rocketblasters/assets/sfx/shoot.wav", 0.35);
        }

        // Move bullets
        bullets.removeIf(b -> (b.y += b.vy * dt) + b.h < 0);

        // Enemies movement & fire
        if (!enemies.isEmpty()) {
            double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
            for (Enemy e : enemies) { minX = Math.min(minX, e.x); maxX = Math.max(maxX, e.x + e.w); }
            boolean hitL = minX <= 10, hitR = maxX >= W - 10;
            if ((hitL && swarmDir < 0) || (hitR && swarmDir > 0)) {
                swarmDir *= -1; swarmSpeed *= 1.06;
                for (Enemy e : enemies) e.y += dropStep;
            }
            for (Enemy e : enemies) e.x += swarmDir * swarmSpeed * dt;

            enemyShootAccumulator += dt * enemyShootRate;
            if (enemyShootAccumulator >= 1.0) {
                enemyShootAccumulator = 0.0;
                int col = rng.nextInt(Math.max(1, cols));
                Enemy shooter = bottomMostInColumn(col);
                if (shooter != null)
                    enemyBullets.add(new Bullet(shooter.centerX() - 3, shooter.y + shooter.h + 4, 6, 14, 190));
            }
        }

        enemyBullets.removeIf(b -> (b.y += b.vy * dt) > H);

        // Player bullets collisions
        for (Iterator<Bullet> itB = bullets.iterator(); itB.hasNext();) {
            Bullet b = itB.next();
            boolean remove = false;

            for (Iterator<Enemy> itE = enemies.iterator(); itE.hasNext();) {
                Enemy e = itE.next();
                if (b.bounds().intersects(e.bounds())) {
                    itE.remove();
                    score += 10; remove = true;
                    Sound.play("/org/example/invaders/rocketblasters/assets/sfx/hit.wav", 0.5);
                    break;
                }
            }
            if (!remove) {
                for (Iterator<Shield> itS = shields.iterator(); itS.hasNext();) {
                    Shield s = itS.next();
                    if (b.bounds().intersects(s.bounds())) {
                        s.hit(); remove = true;
                        if (s.isBroken()) itS.remove();
                        break;
                    }
                }
            }
            if (remove) itB.remove();
        }

        // Enemy bullets collisions
        for (Iterator<Bullet> it = enemyBullets.iterator(); it.hasNext();) {
            Bullet b = it.next();
            if (b.bounds().intersects(player.bounds())) {
                it.remove();
                lives--; Sound.play("/org/example/invaders/rocketblasters/assets/sfx/hit.wav", 0.5);
                if (lives <= 0) { running = false; onGameEnd(false); }
                break;
            }
            boolean remove = false;
            for (Iterator<Shield> itS = shields.iterator(); itS.hasNext();) {
                Shield s = itS.next();
                if (b.bounds().intersects(s.bounds())) {
                    s.hit(); remove = true;
                    if (s.isBroken()) itS.remove();
                    break;
                }
            }
            if (remove) it.remove();
        }

        // Enemy reaches bottom → lose
        for (Enemy e : enemies) {
            if (e.y + e.h >= player.y - 8) { running = false; onGameEnd(false); break; }
        }

        // --------- Endless wave advance ----------
        if (running && enemies.isEmpty()) {
            wave++;
            bullets.clear();
            enemyBullets.clear();
            score += 25 + 5 * wave; // small bonus for clearing
            spawnEnemiesForWave();
            Sound.play("/org/example/invaders/rocketblasters/assets/sfx/win.wav", 0.6);
        }

        refreshHUD();
    }

    private void onGameEnd(boolean win) {
        Sound.play(win ? "/org/example/invaders/rocketblasters/assets/sfx/win.wav"
                : "/org/example/invaders/rocketblasters/assets/sfx/lose.wav", 0.7);
        best = HighScore.saveIfBest(score);
    }

    private void render() {
        if (bg != null) g.drawImage(bg, 0, 0, W, H);
        else { g.setFill(Color.web("#0b1220")); g.fillRect(0, 0, W, H); }

        for (Shield s : shields) {
            if (shieldImg != null) {
                g.setGlobalAlpha(Math.max(0.3, s.integrityRatio()));
                g.drawImage(shieldImg, s.x, s.y, s.w, s.h);
                g.setGlobalAlpha(1.0);
            } else {
                g.setFill(Color.LIGHTGREEN); g.fillRect(s.x, s.y, s.w, s.h);
            }
        }
        for (Enemy e : enemies) {
            if (enemyImg != null) g.drawImage(enemyImg, e.x, e.y, e.w, e.h);
            else { g.setFill(Color.CYAN); g.fillRect(e.x, e.y, e.w, e.h); }
        }
        if (playerImg != null) g.drawImage(playerImg, player.x, player.y, player.w, player.h);
        else { g.setFill(Color.LIME); g.fillRect(player.x, player.y, player.w, player.h); }

        for (Bullet b : bullets) {
            if (bulletImg != null) g.drawImage(bulletImg, b.x, b.y, b.w, b.h);
            else { g.setFill(Color.YELLOW); g.fillRect(b.x, b.y, b.w, b.h); }
        }
        for (Bullet b : enemyBullets) {
            if (enemyBulletImg != null) g.drawImage(enemyBulletImg, b.x, b.y, b.w, b.h);
            else { g.setFill(Color.ORANGE); g.fillRect(b.x, b.y, b.w, b.h); }
        }

        if (!running) {
            g.setFill(Color.WHITE);
            g.fillText("GAME OVER  |  Enter: Restart  •  Esc: Menu", W/2.0 - 160, H/2.0);
        }
    }

    private Enemy bottomMostInColumn(int colIndex) {
        double startX = 80 + colIndex * 60;
        double endX   = startX + 59;
        Enemy bestE = null;
        for (Enemy e : enemies) {
            if (e.x >= startX && e.x <= endX) {
                if (bestE == null || e.y > bestE.y) bestE = e;
            }
        }
        return bestE;
    }

    private void refreshHUD() {
        scoreLabel.setText("Score: " + score + "  •  Wave: " + wave);
        livesLabel.setText("Lives: " + lives);
        bestLabel.setText("Best: " + Math.max(best, score));
    }

    private Image load(String path) {
        try { return new Image(Objects.requireNonNull(getClass().getResourceAsStream(path))); }
        catch (Exception e) { return null; }
    }

    @FXML private void onRestart()    { setupWorld(true); }
    @FXML private void onBackToMenu() { MainApp.setRoot("/org/example/invaders/rocketblasters/Menu.fxml"); }
}
