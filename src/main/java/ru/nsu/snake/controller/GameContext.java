package ru.nsu.snake.controller;

import lombok.Getter;
import lombok.Setter;
import me.ippolitov.fit.snakes.SnakesProto;
import ru.nsu.snake.protocol.GameInfo;
import ru.nsu.snake.protocol.PlayerInfo;

import java.io.InputStream;
import java.util.*;

@Getter
@Setter
public class GameContext {

    private final HashMap<String, String> configs = new HashMap<>();
    private final HashMap<Integer, PlayerInfo> playersMap = new HashMap<>();

    private int height;
    private int width;
    private int foodStatic;
    private String gameName;
    private int delay;
    private boolean canJoin;
    private String playerName;

    public GameContext() {
        parseConfig();
    }

    public void parseConfig() {
        try {
            InputStream is = getClass().getClassLoader().getResourceAsStream("config");

            if (is == null) {
                System.out.println("Config file not found, using defaults");
                setDefaults();
                return;
            }

            Scanner scanner = new Scanner(is);
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine().trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts = line.split("=");
                if (parts.length == 2) {
                    configs.put(parts[0].trim(), parts[1].trim());
                }
            }
            scanner.close();
            is.close();

            playersMap.clear();
            height = Integer.parseInt(configs.getOrDefault("height", "30"));
            width = Integer.parseInt(configs.getOrDefault("width", "40"));
            foodStatic = Integer.parseInt(configs.getOrDefault("food_static", "1"));
            gameName = configs.getOrDefault("name", "SnakeGame");
            delay = Integer.parseInt(configs.getOrDefault("delay", "300"));
            canJoin = Boolean.parseBoolean(configs.getOrDefault("can_join", "true"));
            playerName = configs.getOrDefault("player", "Player");

            System.out.println("Config loaded: " + width + "x" + height + ", delay=" + delay);

        } catch (Exception e) {
            System.out.println("Error reading config: " + e.getMessage());
            setDefaults();
        }
    }

    private void setDefaults() {
        playersMap.clear();
        height = 30;
        width = 40;
        foodStatic = 1;
        gameName = "SnakeGame";
        delay = 300;
        canJoin = true;
        playerName = "Player";
        System.out.println("Using default config:  " + width + "x" + height + ", delay=" + delay);
    }

    public void applyConfigs(SnakesProto.GameMessage msg) {
        if (!msg.hasAnnouncement() || !msg.getAnnouncement().getGames(0).hasConfig()) return;
        SnakesProto.GameConfig newConfigs = msg.getAnnouncement().getGames(0).getConfig();

        this.width = newConfigs.getWidth();
        this.height = newConfigs.getHeight();
        this.foodStatic = newConfigs.getFoodStatic();
        this.delay = newConfigs.getStateDelayMs();

        this.canJoin = msg.getAnnouncement().getGames(0).getCanJoin();
        this.gameName = msg.getAnnouncement().getGames(0).getGameName();
    }

    public void addNewPlayer(PlayerInfo playerInfo) {
        playersMap.put(playerInfo.getId(), playerInfo);
    }

    public void updatePlayerAddress(int id, String ip, int port) {
        PlayerInfo player = playersMap.get(id);
        if (player != null && port > 0) {
            player.setIp(ip);
            player.setPort(port);
        }
    }

    public SnakesProto.GamePlayers wrapPlayers() {
        ArrayList<SnakesProto.GamePlayer> playersTmp = new ArrayList<>();
        for (Map.Entry<Integer, PlayerInfo> playerEntry : playersMap.entrySet()) {
            PlayerInfo player = playerEntry.getValue();
            if (player.getRole() == SnakesProto.NodeRole.VIEWER) continue;

            SnakesProto.GamePlayer.Builder builder = SnakesProto.GamePlayer.newBuilder()
                    .setName(player.getName())
                    .setId(playerEntry.getKey())
                    .setRole(player.getRole())
                    .setType(player.getType())
                    .setScore(player.getScore());

            if (player.hasIpInfo()) {
                builder.setPort(player.getPort()).setIpAddress(player.getIp());
            }
            playersTmp.add(builder.build());
        }
        return SnakesProto.GamePlayers.newBuilder().addAllPlayers(playersTmp).build();
    }

    public PlayerInfo findRole(SnakesProto.NodeRole role) {
        for (Map.Entry<Integer, PlayerInfo> player : playersMap.entrySet()) {
            if (player.getValue().getRole() == role) return player.getValue();
        }
        return null;
    }

    public PlayerInfo findFirstNormal() {
        for (Map.Entry<Integer, PlayerInfo> player : playersMap.entrySet()) {
            PlayerInfo p = player.getValue();
            if (p.getRole() == SnakesProto.NodeRole.NORMAL && p.hasIpInfo()) {
                return p;
            }
        }
        return null;
    }

    public void getFromGameInfo(GameInfo info) {
        SnakesProto.GameConfig data = info.getGameSpecs().getConfig();

        this.width = data.getWidth();
        this.height = data.getHeight();
        this.foodStatic = data.getFoodStatic();
        this.delay = data.getStateDelayMs();

    }

    public void updateFromState(SnakesProto.GameState state, int myId) {
        for (SnakesProto.GamePlayer player : state.getPlayers().getPlayersList()) {
            PlayerInfo existing = playersMap.get(player.getId());

            if (existing != null) {
                existing.setRole(player.getRole());
                existing.setScore(player.getScore());
                if (player.hasIpAddress() && player.hasPort() && player.getPort() > 0) {
                    existing.setIp(player.getIpAddress());
                    existing.setPort(player.getPort());
                }
            } else if (player.getId() != myId) {
                PlayerInfo newPlayer;
                if (player.hasIpAddress() && player.hasPort() && player.getPort() > 0) {
                    newPlayer = new PlayerInfo(
                            player.getName(), player.getId(),
                            player.getIpAddress(), player.getPort(),
                            player.getRole(), player.getType(), player.getScore()
                    );
                } else {
                    newPlayer = new PlayerInfo(
                            player.getName(), player.getId(),
                            player.getRole(), player.getType(), player.getScore()
                    );
                }
                playersMap.put(player.getId(), newPlayer);
            }
        }
    }

    public void getFromGameState(SnakesProto.GameState state) {
        Map<Integer, PlayerInfo> oldPlayers = new HashMap<>(playersMap);
        playersMap.clear();

        for (SnakesProto.GamePlayer player : state.getPlayers().getPlayersList()) {
            PlayerInfo oldInfo = oldPlayers.get(player.getId());
            PlayerInfo info;

            if (oldInfo != null && oldInfo.hasIpInfo()) {
                info = new PlayerInfo(
                        player.getName(), player.getId(),
                        oldInfo.getIp(), oldInfo.getPort(),
                        player.getRole(), player.getType(), player.getScore()
                );
            } else if (player.hasIpAddress() && player.hasPort() && player.getPort() > 0) {
                info = new PlayerInfo(
                        player.getName(), player.getId(),
                        player.getIpAddress(), player.getPort(),
                        player.getRole(), player.getType(), player.getScore()
                );
            } else {
                info = new PlayerInfo(
                        player.getName(), player.getId(),
                        player.getRole(), player.getType(), player.getScore()
                );
            }
            playersMap.put(player.getId(), info);
        }
    }

    public void changeRole(int id, SnakesProto.NodeRole role) {
        PlayerInfo player = playersMap.get(id);
        if (player != null) {
            player.setRole(role);
        }
    }

    public void removePlayer(int id) {
        playersMap.remove(id);
    }
}