package ru.nsu.snake.protocol;

import lombok.Getter;
import lombok.Setter;
import me.ippolitov.fit.snakes.SnakesProto;

import java.net.InetAddress;

@Getter
@Setter
public class GameInfo {

    private InetAddress addr;
    private int port;
    private SnakesProto.GameAnnouncement gameSpecs;
    private int aliveCounter;

    public GameInfo(InetAddress addr, int port, SnakesProto.GameAnnouncement gameSpecs) {
        this.addr = addr;
        this.port = port;
        this.gameSpecs = gameSpecs;

        aliveCounter = 0;
        for (SnakesProto.GamePlayer p : gameSpecs.getPlayers().getPlayersList()) {
            if (p.getRole() != SnakesProto.NodeRole.VIEWER) aliveCounter++;
        }
    }

    @Override
    public int hashCode() {
        return gameSpecs.getGameName().hashCode() + addr.hashCode() + port;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null || obj.getClass() != GameInfo.class) return false;
        GameInfo other = (GameInfo) obj;
        return this.addr.equals(other.addr) &&
                this.port == other.port &&
                this.gameSpecs.getGameName().equals(other.gameSpecs.getGameName());
    }

    @Override
    public String toString() {
        return String.format("%s | %dx%d | %d players",
                gameSpecs.getGameName(),
                gameSpecs.getConfig().getWidth(),
                gameSpecs.getConfig().getHeight(),
                aliveCounter
        );
    }
}