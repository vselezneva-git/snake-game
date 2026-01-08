package ru.nsu.snake.controller;

import lombok.Setter;
import me.ippolitov.fit.snakes.SnakesProto;
import ru.nsu.snake.controller.interfaces.Controller;
import ru.nsu.snake.network.MessageSender;
import ru.nsu.snake.protocol.PlayerInfo;

import java.net.InetAddress;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class MessageRecvTimer implements Runnable {

    private final Controller controller;
    private final MessageSender sender;
    private final GameContext context;

    private volatile InetAddress masterAddress;
    private volatile int masterPort;

    @Setter
    private volatile int masterId;

    @Setter
    private volatile SnakesProto.NodeRole currentRole;

    private final ConcurrentHashMap<Integer, Long> lastMessageTime = new ConcurrentHashMap<>();

    @Setter
    private volatile int curId;

    public MessageRecvTimer(Controller controller, MessageSender sender, GameContext context) {
        this.controller = controller;
        this.sender = sender;
        this.context = context;
    }

    public void setMasterInfo(InetAddress a, int port) {
        this.masterAddress = a;
        this.masterPort = port;
    }


    public void updateLastMessageTime(int playerId) {
        lastMessageTime.put(playerId, System.currentTimeMillis());
    }


    public void removePlayer(int playerId) {
        lastMessageTime.remove(playerId);
    }

    @Override
    public void run() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                long currentTime = System.currentTimeMillis();
                int delay = context.getDelay();
                long pingInterval = delay / 10;
                long timeoutThreshold = (long) (delay * 0.8);

                sendPings();

                checkTimeouts(currentTime, timeoutThreshold);

                Thread.sleep(pingInterval);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                System.err.println("MessageRecvTimer error:  " + e.getMessage());
            }
        }
    }

    private void sendPings() {
        if (currentRole == null) return;

        SnakesProto.GameMessage pingMsg = SnakesProto.GameMessage.newBuilder()
                .setPing(SnakesProto.GameMessage.PingMsg.newBuilder().build())
                .setSenderId(curId)
                .setMsgSeq(System.currentTimeMillis())
                .build();

        if (currentRole == SnakesProto.NodeRole.MASTER) {
            for (PlayerInfo player : context.getPlayersMap().values()) {
                if (player.getId() != curId && player.hasIpInfo()) {
                    sender.sendMessage(pingMsg, player.getInetAddress(), player.getPort());
                }
            }
        } else {
            if (masterAddress != null && masterPort > 0) {
                sender.sendMessage(pingMsg, masterAddress, masterPort);
            }
        }
    }

    private void checkTimeouts(long currentTime, long timeoutThreshold) {
        for (Map.Entry<Integer, Long> entry : lastMessageTime.entrySet()) {
            int playerId = entry.getKey();
            long lastTime = entry.getValue();

            if (playerId == curId) continue;

            long diff = currentTime - lastTime;
            if (diff > timeoutThreshold) {
                System.out.println("TIMEOUT:  Player " + playerId + " (diff=" + diff + "ms)");
                lastMessageTime.remove(playerId);

                new Thread(() -> controller.proceedDeath(playerId)).start();
            }
        }
    }
}