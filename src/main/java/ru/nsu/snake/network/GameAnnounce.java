package ru.nsu.snake.network;

import lombok.Setter;
import me.ippolitov.fit.snakes.SnakesProto;

import java.net.*;

public class GameAnnounce implements Runnable {

    @Setter
    private SnakesProto.GameMessage announcement;

    private final DatagramSocket socket;
    private final InetAddress groupAddress;

    private static final String MULTICAST_GROUP = "239.192.0.4";
    private static final int MULTICAST_PORT = 9192;

    public GameAnnounce(SnakesProto.GameMessage announcement, DatagramSocket socket) {
        this.announcement = announcement;
        this.socket = socket;

        try {
            this.groupAddress = InetAddress.getByName(MULTICAST_GROUP);
        } catch (Exception e) {
            throw new RuntimeException("Failed to create GameAnnounce:  " + e.getMessage(), e);
        }
    }

    @Override
    public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    byte[] data = announcement.toByteArray();
                    DatagramPacket packet = new DatagramPacket(data, data.length, groupAddress, MULTICAST_PORT);
                    socket.send(packet);

                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    System.out.println("GameAnnounce error: " + e.getMessage());
                }
            }
        } catch (Exception e) {
            System.out.println("GameAnnounce fatal error: " + e.getMessage());
        }
    }
}