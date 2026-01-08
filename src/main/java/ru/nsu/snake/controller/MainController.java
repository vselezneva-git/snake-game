package ru.nsu.snake.controller;

import lombok.Setter;
import me.ippolitov.fit.snakes.SnakesProto;
import ru.nsu.snake.controller.interfaces.Controller;
import ru.nsu.snake.controller.interfaces.StateApplicator;
import ru.nsu.snake.gui.MainWindow;
import ru.nsu.snake.gui.interfaces.BoardView;
import ru.nsu.snake.gui.interfaces.ControlsView;
import ru.nsu.snake.network.NetworkMain;
import ru.nsu.snake.protocol.GameInfo;
import ru.nsu.snake.protocol.MessageBuilder;
import ru.nsu.snake.protocol.PlayerInfo;

import javax.swing.*;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.HashSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainController implements Controller, StateApplicator {

    private final GameContext context;
    private final NetworkMain networkMain;
    private final MessageBuilder messageBuilder;
    private volatile GameCore gameCore;
    private final KeyboardHandler keyboardHandler;

    private final ExecutorService messageExecutor = Executors.newSingleThreadExecutor();

    @Setter
    private ControlsView controls;
    private volatile BoardView board;

    private volatile int id;

    private volatile InetAddress masterAddress;
    private volatile int masterPort;
    private volatile int masterId;

    private final HashSet<GameInfo> games = new HashSet<>();

    private volatile SnakesProto.NodeRole currentRole;

    private volatile long lastAnnMsgId = 0;

    private Thread checkThread;
    private MessageRecvTimer timer;
    private volatile boolean checkThreadStarted = false;
    private volatile boolean isGameOn = false;
    private volatile int lastState = 0;
    private volatile boolean idReceived = false;
    private volatile SnakesProto.GameMessage lastStateMessage;

    public MainController(GameContext context) {
        this.context = context;
        this.networkMain = new NetworkMain(this);
        this.messageBuilder = new MessageBuilder(this.context);
        this.keyboardHandler = new KeyboardHandler(this);

        id = (int) (System.currentTimeMillis() % 1000000);
        System.out.println("Current client id: " + id);

        timer = new MessageRecvTimer(this, networkMain, context);
        checkThread = new Thread(timer, "MessageRecvTimer");
    }

    public KeyboardHandler getKeyboardHandler() {
        return keyboardHandler;
    }

    public void stopGame() {
        System.out.println("Stopping game...");

        if (currentRole == null) {
            shutdown();
            return;
        }

        if (currentRole == SnakesProto.NodeRole.MASTER) {
            PlayerInfo dep = context.findRole(SnakesProto.NodeRole.DEPUTY);
            if (dep != null && dep.hasIpInfo()) {
                System.out.println("Transferring MASTER to DEPUTY: " + dep.getId());
                networkMain.sendMessage(
                        messageBuilder.buildRoleChange(SnakesProto.NodeRole.VIEWER, id,
                                SnakesProto.NodeRole.MASTER, dep.getId()),
                        dep.getInetAddress(), dep.getPort()
                );
            }
            networkMain.stopAnnounce();
            if (gameCore != null) {
                gameCore.makeZombie(id);
                gameCore.stopCore();
            }
        } else {
            if (masterAddress != null && masterPort > 0) {
                networkMain.sendMessage(messageBuilder.buildRoleChange(
                        SnakesProto.NodeRole.VIEWER, id, SnakesProto.NodeRole.MASTER, masterId
                ), masterAddress, masterPort);
            }
        }

        currentRole = SnakesProto.NodeRole.VIEWER;
        timer.setCurrentRole(currentRole);
        isGameOn = false;
        shutdown();
    }

    private void shutdown() {
        messageExecutor.shutdown();
        System.exit(0);
    }

    @Override
    public void deliverMessage(DatagramPacket packet) {
        messageExecutor.submit(() -> processMessage(packet));
    }

    private void processMessage(DatagramPacket packet) {
        int len = packet.getLength();
        byte[] data = Arrays.copyOfRange(packet.getData(), 0, len);

        try {
            SnakesProto.GameMessage message = SnakesProto.GameMessage.parseFrom(data);

            if (message.getMsgSeq() == lastAnnMsgId) return;

            switch (message.getTypeCase()) {
                case ANNOUNCEMENT -> handleAnnouncement(message, packet);
                case JOIN -> handleJoin(message, packet);
                case ERROR -> handleError(message);
                case ACK -> handleAck(message, packet);
                case STATE -> handleState(message, packet);
                case PING -> handlePing(message, packet);
                case STEER -> handleSteer(message, packet);
                case ROLE_CHANGE -> handleRoleChange(message, packet);
                case DISCOVER -> {
                    if (currentRole == SnakesProto.NodeRole.MASTER) {
                        networkMain.sendMessage(messageBuilder.buildAnnounce(),
                                packet.getAddress(), packet.getPort());
                    }
                }
                default -> {
                }
            }
        } catch (Exception e) {
            System.err.println("Error processing message: " + e.getMessage());
        }
    }

    private void handleAnnouncement(SnakesProto.GameMessage message, DatagramPacket packet) {
        GameInfo newGame = new GameInfo(packet.getAddress(), packet.getPort(),
                message.getAnnouncement().getGames(0));

        synchronized (games) {
            games.removeIf(g -> g.getAddr().equals(newGame.getAddr()) && g.getPort() == newGame.getPort());
            games.add(newGame);
        }

        if (controls != null) {
            SwingUtilities.invokeLater(() -> controls.updateGames(new HashSet<>(games)));
        }
    }

    private void handleJoin(SnakesProto.GameMessage message, DatagramPacket packet) {
        if (currentRole != SnakesProto.NodeRole.MASTER) {
            return;
        }

        System.out.println("JOIN REQUEST from " + packet.getAddress().getHostAddress() +
                ":" + packet.getPort());

        if (gameCore == null || !gameCore.canJoin(message.getJoin())) {
            networkMain.sendMessage(
                    messageBuilder.buildError("Cannot join:  no space"),
                    packet.getAddress(), packet.getPort()
            );
            return;
        }

        int newId = (int) (System.currentTimeMillis() % 1000000);
        SnakesProto.NodeRole role = rolePicker(message.getJoin().getRequestedRole());

        PlayerInfo playerInfo = new PlayerInfo(
                message.getJoin().getPlayerName(), newId,
                packet.getAddress().getHostAddress(), packet.getPort(),
                role, message.getJoin().getPlayerType(), 0
        );

        gameCore.addPlayer(playerInfo);

        networkMain.sendMessage(
                messageBuilder.buildAck(id, newId, message.getMsgSeq()),
                packet.getAddress(), packet.getPort()
        );

        if (role == SnakesProto.NodeRole.DEPUTY) {
            networkMain.sendMessage(messageBuilder.buildRoleChange(
                    SnakesProto.NodeRole.MASTER, id, role, newId
            ), packet.getAddress(), packet.getPort());
        }

        timer.updateLastMessageTime(newId);

        System.out.println("Player joined: " + playerInfo);
    }

    private void handleError(SnakesProto.GameMessage message) {
        System.out.println("ERROR: " + message.getError().getErrorMessage());
    }

    private void handleAck(SnakesProto.GameMessage message, DatagramPacket packet) {
        int senderId = message.getSenderId();

        timer.updateLastMessageTime(senderId);

        if (currentRole != SnakesProto.NodeRole.MASTER && !idReceived) {
            idReceived = true;
            this.id = message.getReceiverId();
            this.masterId = senderId;

            System.out.println("Got my ID:  " + this.id + ", Master: " + this.masterId);

            timer.setCurId(this.id);
            timer.setMasterId(this.masterId);
            timer.updateLastMessageTime(this.masterId);

            if (board != null) {
                board.setId(id);
            }
        }
    }

    private void handleState(SnakesProto.GameMessage message, DatagramPacket packet) {
        int stateOrder = message.getState().getState().getStateOrder();

        if (stateOrder <= lastState && lastStateMessage != null) {
            return;
        }

        lastStateMessage = message;
        lastState = stateOrder;

        masterAddress = packet.getAddress();
        masterPort = packet.getPort();

        timer.updateLastMessageTime(masterId);

        context.updateFromState(message.getState().getState(), id);

        if (board != null) {
            SnakesProto.GameState state = message.getState().getState();
            SwingUtilities.invokeLater(() -> board.applyState(state));
        }
    }

    private void handlePing(SnakesProto.GameMessage message, DatagramPacket packet) {
        int senderId = message.getSenderId();

        timer.updateLastMessageTime(senderId);

        networkMain.sendMessage(
                messageBuilder.buildAck(id, senderId, message.getMsgSeq()),
                packet.getAddress(), packet.getPort()
        );

        context.updatePlayerAddress(senderId,
                packet.getAddress().getHostAddress(), packet.getPort());
    }

    private void handleSteer(SnakesProto.GameMessage message, DatagramPacket packet) {
        int senderId = message.getSenderId();

        timer.updateLastMessageTime(senderId);

        if (gameCore != null && currentRole == SnakesProto.NodeRole.MASTER) {
            gameCore.applySteer(message);
        }

        networkMain.sendMessage(
                messageBuilder.buildAck(id, senderId, message.getMsgSeq()),
                packet.getAddress(), packet.getPort()
        );

        context.updatePlayerAddress(senderId,
                packet.getAddress().getHostAddress(), packet.getPort());
    }

    private void handleRoleChange(SnakesProto.GameMessage message, DatagramPacket packet) {
        SnakesProto.GameMessage.RoleChangeMsg m = message.getRoleChange();
        int senderId = message.getSenderId();

        System.out.println("ROLE_CHANGE:  sender=" + m.getSenderRole() +
                ", receiver=" + m.getReceiverRole());

        timer.updateLastMessageTime(senderId);

        networkMain.sendMessage(
                messageBuilder.buildAck(id, senderId, message.getMsgSeq()),
                packet.getAddress(), packet.getPort()
        );

        context.updatePlayerAddress(senderId,
                packet.getAddress().getHostAddress(), packet.getPort());

        switch (m.getSenderRole()) {
            case MASTER -> {
                masterAddress = packet.getAddress();
                masterPort = packet.getPort();
                masterId = senderId;
                timer.setMasterInfo(masterAddress, masterPort);
                timer.setMasterId(masterId);

                if (m.getReceiverRole() == SnakesProto.NodeRole.DEPUTY) {
                    currentRole = SnakesProto.NodeRole.DEPUTY;
                    timer.setCurrentRole(currentRole);
                    System.out.println("I'm now DEPUTY");
                } else if (m.getReceiverRole() == SnakesProto.NodeRole.VIEWER) {
                    currentRole = SnakesProto.NodeRole.VIEWER;
                    timer.setCurrentRole(currentRole);
                    System.out.println("I'm now VIEWER");
                }
            }
            case VIEWER -> {
                if (currentRole == SnakesProto.NodeRole.MASTER && gameCore != null) {
                    gameCore.makeZombie(senderId);

                    PlayerInfo sender = context.getPlayersMap().get(senderId);
                    if (sender != null) {
                        SnakesProto.NodeRole oldRole = sender.getRole();
                        sender.setRole(SnakesProto.NodeRole.VIEWER);

                        if (oldRole == SnakesProto.NodeRole.DEPUTY) {
                            assignNewDeputy();
                        }
                    }
                    timer.removePlayer(senderId);
                }

                if (m.getReceiverRole() == SnakesProto.NodeRole.MASTER &&
                        currentRole == SnakesProto.NodeRole.DEPUTY) {
                    becomeMaster();
                }
            }
            case DEPUTY -> {
                masterAddress = packet.getAddress();
                masterPort = packet.getPort();
                masterId = senderId;
                timer.setMasterInfo(masterAddress, masterPort);
                timer.setMasterId(masterId);
                System.out.println("New MASTER (former DEPUTY): " + masterId);
            }
            default -> {
            }
        }
    }

    @Override
    public void getState(SnakesProto.GameState state) {
        if (currentRole != SnakesProto.NodeRole.MASTER) return;

        SnakesProto.GameMessage stateMsg = messageBuilder.buildStateMsg(state);

        for (PlayerInfo player : context.getPlayersMap().values()) {
            if (player.getId() == id) continue;
            if (!player.hasIpInfo()) continue;

            networkMain.sendMessage(stateMsg, player.getInetAddress(), player.getPort());
        }

        if (board != null) {
            SwingUtilities.invokeLater(() -> board.applyState(state));
        }
    }

    public void startGame() {
        System.out.println("STARTING NEW GAME");

        if (isGameOn) return;

        isGameOn = true;
        currentRole = SnakesProto.NodeRole.MASTER;
        timer.setCurrentRole(currentRole);
        timer.setCurId(id);
        timer.setMasterId(id);

        PlayerInfo masterPlayer = new PlayerInfo(
                context.getPlayerName(), id, SnakesProto.NodeRole.MASTER,
                SnakesProto.PlayerType.HUMAN, 0);

        gameCore = new GameCore(context, this);
        context.addNewPlayer(masterPlayer);
        gameCore.addPlayer(masterPlayer);
        gameCore.startCore();

        SnakesProto.GameMessage ann = messageBuilder.buildAnnounce();
        lastAnnMsgId = ann.getMsgSeq();
        networkMain.startAnnounce(ann);

        SwingUtilities.invokeLater(() -> {
            board = new MainWindow(ann.getAnnouncement().getGames(0).getConfig(),
                    keyboardHandler, id, this::stopGame);
        });

        idReceived = true;

        if (!checkThreadStarted) {
            checkThread.start();
            checkThreadStarted = true;
        }

        System.out.println("GAME STARTED");
    }

    public SnakesProto.NodeRole rolePicker(SnakesProto.NodeRole requestedRole) {
        if (requestedRole == SnakesProto.NodeRole.VIEWER) {
            return SnakesProto.NodeRole.VIEWER;
        }
        if (context.findRole(SnakesProto.NodeRole.DEPUTY) == null) {
            return SnakesProto.NodeRole.DEPUTY;
        }
        return SnakesProto.NodeRole.NORMAL;
    }

    public void connect(GameInfo info, boolean isViewer) {
        if (info == null) return;

        System.out.println("CONNECTING TO " + info.getGameSpecs().getGameName());

        idReceived = false;
        lastState = 0;
        lastStateMessage = null;

        currentRole = isViewer ? SnakesProto.NodeRole.VIEWER : SnakesProto.NodeRole.NORMAL;
        timer.setCurrentRole(currentRole);
        timer.setCurId(id);

        masterAddress = info.getAddr();
        masterPort = info.getPort();
        timer.setMasterInfo(masterAddress, masterPort);

        context.getFromGameInfo(info);

        SwingUtilities.invokeLater(() -> {
            board = new MainWindow(info.getGameSpecs().getConfig(), keyboardHandler, id, this::stopGame);
        });

        networkMain.sendMessage(messageBuilder.buildJoinMsg(info, isViewer),
                info.getAddr(), info.getPort());

        if (!checkThreadStarted) {
            checkThread.start();
            checkThreadStarted = true;
        }

        isGameOn = true;
    }

    @Override
    public void applySteerMsg(SnakesProto.Direction d) {
        SnakesProto.GameMessage m = SnakesProto.GameMessage.newBuilder()
                .setMsgSeq(System.currentTimeMillis())
                .setSteer(SnakesProto.GameMessage.SteerMsg.newBuilder().setDirection(d).build())
                .setSenderId(id)
                .build();

        if (currentRole == SnakesProto.NodeRole.MASTER) {
            if (gameCore != null) {
                gameCore.applySteer(m);
            }
        } else if (masterAddress != null && masterPort > 0) {
            networkMain.sendMessage(m, masterAddress, masterPort);
        }
    }

    public void becomeMaster() {
        System.out.println("BECOMING MASTER");

        currentRole = SnakesProto.NodeRole.MASTER;
        timer.setCurrentRole(currentRole);

        if (lastStateMessage == null) {
            System.out.println("ERROR: No state to become master");
            return;
        }

        SnakesProto.GameState state = lastStateMessage.getState().getState();
        int stateOrder = state.getStateOrder();

        context.getFromGameState(state);
        context.changeRole(masterId, SnakesProto.NodeRole.VIEWER);
        context.changeRole(id, SnakesProto.NodeRole.MASTER);

        timer.removePlayer(masterId);

        gameCore = new GameCore(context, this);
        gameCore.getListsFromState(state);
        gameCore.setStateCounter(stateOrder + 1);

        SnakesProto.GameMessage ann = messageBuilder.buildAnnounce();
        lastAnnMsgId = ann.getMsgSeq();
        networkMain.startAnnounce(ann);

        gameCore.startCore();

        assignNewDeputy();

        for (PlayerInfo player : context.getPlayersMap().values()) {
            if (player.getId() == id || !player.hasIpInfo()) continue;
            if (player.getRole() == SnakesProto.NodeRole.VIEWER) continue;

            networkMain.sendMessage(messageBuilder.buildRoleChange(
                    SnakesProto.NodeRole.MASTER, id, player.getRole(), player.getId()
            ), player.getInetAddress(), player.getPort());

            timer.updateLastMessageTime(player.getId());
        }

        System.out.println("NOW I'M MASTER");
    }

    private void assignNewDeputy() {
        PlayerInfo newDeputy = context.findFirstNormal();

        if (newDeputy != null) {
            newDeputy.setRole(SnakesProto.NodeRole.DEPUTY);
            System.out.println("New DEPUTY: " + newDeputy.getName() + " (id=" + newDeputy.getId() + ")");

            if (newDeputy.hasIpInfo()) {
                networkMain.sendMessage(
                        messageBuilder.buildRoleChange(SnakesProto.NodeRole.MASTER, id,
                                SnakesProto.NodeRole.DEPUTY, newDeputy.getId()),
                        newDeputy.getInetAddress(), newDeputy.getPort()
                );
            }
        }
    }

    @Override
    public void proceedDeath(int deadId) {
        System.out.println("PLAYER DEATH:  " + deadId);

        PlayerInfo deadPlayer = context.getPlayersMap().get(deadId);
        if (deadPlayer == null) return;

        if (currentRole == SnakesProto.NodeRole.MASTER) {
            SnakesProto.NodeRole deadRole = deadPlayer.getRole();

            if (gameCore != null) {
                gameCore.makeZombie(deadId);
            }
            deadPlayer.setRole(SnakesProto.NodeRole.VIEWER);

            if (deadRole == SnakesProto.NodeRole.DEPUTY) {
                assignNewDeputy();
            }

            context.removePlayer(deadId);
            timer.removePlayer(deadId);

        } else {
            if (deadId == masterId) {
                System.out.println("MASTER timed out!");

                if (currentRole == SnakesProto.NodeRole.DEPUTY) {
                    becomeMaster();
                } else if (currentRole == SnakesProto.NodeRole.NORMAL) {
                    PlayerInfo deputy = context.findRole(SnakesProto.NodeRole.DEPUTY);
                    if (deputy != null && deputy.hasIpInfo()) {
                        masterAddress = deputy.getInetAddress();
                        masterPort = deputy.getPort();
                        masterId = deputy.getId();
                        timer.setMasterInfo(masterAddress, masterPort);
                        timer.setMasterId(masterId);
                        timer.updateLastMessageTime(masterId);
                        System.out.println("Switching to DEPUTY:  " + masterId);
                    }
                }
            }

            context.removePlayer(deadId);
            timer.removePlayer(deadId);
        }
    }
}