package ru.nsu.snake.protocol;

import lombok.Getter;
import lombok.Setter;
import me.ippolitov.fit.snakes.SnakesProto;

import java.net.InetAddress;

@Getter
@Setter
public class PlayerInfo {
    private String name;
    private int id;
    private String ip;
    private int port;
    private SnakesProto.NodeRole role;
    private SnakesProto.PlayerType type;
    private int score;

    public PlayerInfo(String name, int id, String ip, int port,
                      SnakesProto.NodeRole role, SnakesProto.PlayerType type, int score) {
        this.name = name;
        this.id = id;
        this.ip = cleanIp(ip);
        this.port = port;
        this.role = role;
        this.type = type;
        this.score = score;
    }

    public PlayerInfo(String name, int id, SnakesProto.NodeRole role,
                      SnakesProto.PlayerType type, int score) {
        this.name = name;
        this.id = id;
        this.role = role;
        this.type = type;
        this.score = score;
        this.ip = null;
        this.port = 0;
    }

    private String cleanIp(String ip) {
        if (ip == null) return null;
        return ip.startsWith("/") ? ip.substring(1) : ip;
    }

    public void setIp(String ip) {
        this.ip = cleanIp(ip);
    }

    public void incScore() {
        score++;
    }

    public boolean hasIpInfo() {
        return ip != null && !ip.isEmpty() && port > 0;
    }

    public InetAddress getInetAddress() {
        if (!hasIpInfo()) return null;
        try {
            return InetAddress.getByName(ip);
        } catch (Exception e) {
            System.out.println("Error getting InetAddress for " + ip + ": " + e.getMessage());
        }
        return null;
    }

    @Override
    public String toString() {
        return id + ": " + name + " [" + role + "] " + (hasIpInfo() ? ip + ":" + port : "local");
    }
}