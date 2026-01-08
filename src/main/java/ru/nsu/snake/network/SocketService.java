package ru.nsu.snake.network;

import ru.nsu.snake.controller.interfaces.Controller;

import java.net.DatagramPacket;
import java.net.DatagramSocket;

public class SocketService implements Runnable {

    private static final int BUFFER_SIZE = 4096;

    private final DatagramSocket socket;
    private final Controller controller;

    public SocketService(DatagramSocket socket, Controller controller) {
        this.socket = socket;
        this.controller = controller;
    }

    @Override
    public void run() {
        while (Thread.currentThread().isAlive()) {
            byte[] buffer = new byte[BUFFER_SIZE];
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

            try {
                socket.receive(packet);
                controller.deliverMessage(packet);
            } catch (Exception e) {
                System.out.println("SocketService error: " + e.getMessage());
            }
        }
    }
}