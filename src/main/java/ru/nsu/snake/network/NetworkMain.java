package ru.nsu.snake.network;

import me.ippolitov.fit.snakes.SnakesProto;
import ru.nsu.snake.controller.interfaces.Controller;

import java.net.*;

public class NetworkMain implements MessageSender {

    private DatagramSocket socket;

    private Thread announcer;
    private final Thread multicastListener;
    private final Thread socketListener;

    private final Controller controller;
    private GameAnnounce announce;
    private final MulticastService multicastService;

    public NetworkMain(Controller controller) {
        this.controller = controller;

        multicastService = new MulticastService(this);
        multicastListener = new Thread(multicastService);
        multicastListener.start();

        try {
            NetworkInterface selectedInterface = multicastService.getSelectedInterface();
            if (selectedInterface != null) {
                InetAddress bindAddress = getInterfaceAddress(selectedInterface);
                if (bindAddress != null) {
                    socket = new DatagramSocket(0, bindAddress);
                    System.out.println("UDP socket bound to:  " + bindAddress.getHostAddress() + ":" + socket.getLocalPort());
                } else {
                    socket = new DatagramSocket(0);
                    System.out.println("UDP socket bound to port: " + socket.getLocalPort());
                }
            } else {
                socket = new DatagramSocket(0);
                System.out.println("UDP socket bound to port: " + socket.getLocalPort());
            }
        } catch (SocketException e) {
            throw new RuntimeException(e);
        }

        this.socketListener = new Thread(new SocketService(socket, controller));
        socketListener.start();
    }

    private InetAddress getInterfaceAddress(NetworkInterface ni) {
        var addresses = ni.getInetAddresses();
        while (addresses.hasMoreElements()) {
            InetAddress addr = addresses.nextElement();
            if (addr instanceof Inet4Address) {
                return addr;
            }
        }
        return null;
    }

    public void readMessage(DatagramPacket packet) {
        controller.deliverMessage(packet);
    }

    @Override
    public void sendMessage(SnakesProto.GameMessage msg, InetAddress address, int port) {
        byte[] data = msg.toByteArray();
        try {
            DatagramPacket packet = new DatagramPacket(data, 0, data.length, address, port);
            socket.send(packet);
        } catch (Exception e) {
            System.out.println("SendMessage error to " + address.getHostAddress() + ":" + port + " - " + e.getMessage());
            e.printStackTrace();
        }
    }

    @Override
    public void sendToAll(SnakesProto.GameMessage message) {
    }

    public void startAnnounce(SnakesProto.GameMessage announcement) {
        announce = new GameAnnounce(announcement, socket);
        announcer = new Thread(announce);
        announcer.start();
        System.out.println("Announcing game on port:  " + socket.getLocalPort());
    }

    public void stopAnnounce() {
        if (announcer == null || announcer.isInterrupted()) return;
        announcer.interrupt();
    }

    public void updateAnnounce(SnakesProto.GameMessage announcement) {
        if (announce != null) {
            announce.setAnnouncement(announcement);
        }
    }
}