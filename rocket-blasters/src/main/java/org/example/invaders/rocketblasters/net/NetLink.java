package org.example.invaders.rocketblasters.net;

import javafx.application.Platform;
import org.example.invaders.rocketblasters.H2HGameController;

import java.io.*;
import java.net.Socket;

public class NetLink implements Runnable {
    private final Socket sock;
    private final BufferedReader in;
    private final BufferedWriter out;
    private final H2HGameController controller;
    private final int playerId;
    private volatile boolean running = true;

    public NetLink(Socket sock, H2HGameController controller, int playerId) throws IOException {
        this.sock = sock;
        this.controller = controller;
        this.playerId = playerId;
        this.in  = new BufferedReader(new InputStreamReader(sock.getInputStream()));
        this.out = new BufferedWriter(new OutputStreamWriter(sock.getOutputStream()));
    }

    public void send(String msg) {
        try { out.write(msg + "\n"); out.flush(); }
        catch (IOException ignored) {}
    }

    @Override
    public void run() {
        try {
            String line;
            while (running && (line = in.readLine()) != null) {
                String[] p = line.split(":");
                switch (p[0]) {
                    case "MOVE" -> {
                        int id = Integer.parseInt(p[1]);
                        int dir = Integer.parseInt(p[2]);
                        Platform.runLater(() -> controller.onRemoteMove(id, dir));
                    }
                    case "SHOT" -> {
                        int id = Integer.parseInt(p[1]);
                        double bx = Double.parseDouble(p[2]);
                        double by = Double.parseDouble(p[3]);
                        Platform.runLater(() -> controller.onRemoteShot(id, bx, by));
                    }
                    case "HIT" -> {
                        int targetId = Integer.parseInt(p[1]);
                        Platform.runLater(() -> controller.onRemoteHit(targetId));
                    }
                    case "RESTART" -> Platform.runLater(controller::remoteRestart);
                    case "EXIT"    -> Platform.runLater(controller::remoteExit);
                }
            }
        } catch (IOException ignored) {}
    }

    public void close() {
        running = false;
        try { sock.close(); } catch (IOException ignored) {}
    }

    public int getPlayerId() { return playerId; }
}
