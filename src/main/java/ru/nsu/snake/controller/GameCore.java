package ru.nsu.snake.controller;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ListMultimap;
import lombok.Setter;
import me.ippolitov.fit.snakes.SnakesProto;
import ru.nsu.snake.controller.interfaces.StateApplicator;
import ru.nsu.snake.controller.interfaces.StateConstructor;
import ru.nsu.snake.protocol.PlayerInfo;

import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class GameCore implements StateConstructor {

    private final GameContext context;
    private final StateApplicator controller;
    private final Thread stateTimer;

    private HashMap<Integer, SnakesProto.GameState.Snake> snakesMap = new HashMap<>();
    private ArrayList<SnakesProto.GameState.Coord> foods = new ArrayList<>();

    @Setter
    private int stateCounter = 0;

    private final ConcurrentHashMap<Integer, SteerInfo> steerMap = new ConcurrentHashMap<>();

    private final SnakesProto.Direction[] forbiddenMoves = new SnakesProto.Direction[]{
            SnakesProto.Direction.DOWN,
            SnakesProto.Direction.UP,
            SnakesProto.Direction.RIGHT,
            SnakesProto.Direction.LEFT
    };

    private static class SteerInfo {
        SnakesProto.Direction direction;
        long msgSeq;

        SteerInfo(SnakesProto.Direction direction, long msgSeq) {
            this.direction = direction;
            this.msgSeq = msgSeq;
        }
    }

    public GameCore(GameContext context, StateApplicator controller) {
        this.context = context;
        this.controller = controller;
        stateTimer = new Thread(new StateTimer(this, context.getDelay()));
    }

    public void startCore() {
        generateFood();
        stateTimer.start();
    }

    public void stopCore() {
        stateTimer.interrupt();
    }

    public SnakesProto.GameState generateState() {
        SnakesProto.GameState.Builder builder = SnakesProto.GameState.newBuilder();
        builder.setStateOrder(stateCounter);
        builder.addAllFoods(foods).addAllSnakes(snakesMap.values()).setPlayers(context.wrapPlayers());
        stateCounter++;
        return builder.build();
    }

    public boolean canJoin(SnakesProto.GameMessage.JoinMsg msg) {
        if (msg.getRequestedRole() == SnakesProto.NodeRole.VIEWER) return true;
        return findFreeSquare5x5() != null && context.isCanJoin();
    }

    public void addPlayer(PlayerInfo info) {
        context.addNewPlayer(info);
        if (info.getRole() != SnakesProto.NodeRole.VIEWER) {
            System.out.printf("New player:  %s, id: %d%n", info.getName(), info.getId());
            if (!initSnake(info)) {
                System.out.println("Failed to place snake for player " + info.getId());
            }
        }
    }

    private int alive = 0;

    private void generateFood() {
        countAlive();
        int requiredFood = context.getFoodStatic() + alive;

        Set<Point> occupiedCells = getOccupiedCells();
        int totalCells = context.getWidth() * context.getHeight();
        int freeCells = totalCells - occupiedCells.size();

        int foodToAdd = Math.min(requiredFood - foods.size(), freeCells);

        for (int i = 0; i < foodToAdd; i++) {
            SnakesProto.GameState.Coord food = findFreeCell(occupiedCells);
            if (food != null) {
                foods.add(food);
                occupiedCells.add(new Point(food.getX(), food.getY()));
            } else {
                break;
            }
        }
    }

    private Set<Point> getOccupiedCells() {
        Set<Point> occupied = new HashSet<>();

        for (SnakesProto.GameState.Snake snake : snakesMap.values()) {
            int x = 0, y = 0;
            for (SnakesProto.GameState.Coord point : snake.getPointsList()) {
                x += point.getX();
                y += point.getY();
                x = normalizeX(x);
                y = normalizeY(y);
                occupied.add(new Point(x, y));
            }
        }

        for (SnakesProto.GameState.Coord food : foods) {
            occupied.add(new Point(food.getX(), food.getY()));
        }

        return occupied;
    }

    private SnakesProto.GameState.Coord findFreeCell(Set<Point> occupied) {
        int attempts = 0;
        int maxAttempts = context.getWidth() * context.getHeight();

        while (attempts < maxAttempts) {
            int x = ThreadLocalRandom.current().nextInt(0, context.getWidth());
            int y = ThreadLocalRandom.current().nextInt(0, context.getHeight());
            Point p = new Point(x, y);

            if (!occupied.contains(p)) {
                return SnakesProto.GameState.Coord.newBuilder().setX(x).setY(y).build();
            }
            attempts++;
        }
        return null;
    }

    private final ListMultimap<Integer, Integer> headCollideMap = ArrayListMultimap.create();
    private final Map<Point, Integer> bodyTilesMap = new HashMap<>();
    private final HashSet<Integer> toKill = new HashSet<>();
    private final HashMap<Integer, Integer> collisionBonus = new HashMap<>();

    private void checkCollision() {
        collisionBonus.clear();
        toKill.clear();

        for (int tile : headCollideMap.keySet()) {
            List<Integer> list = headCollideMap.get(tile);
            if (list.size() > 1) {
                toKill.addAll(list);
            }
        }

        for (SnakesProto.GameState.Snake snake : snakesMap.values()) {
            if (snake.getPointsCount() == 0) continue;

            SnakesProto.GameState.Coord head = snake.getPoints(0);
            int hx = head.getX();
            int hy = head.getY();
            Point headPoint = new Point(hx, hy);

            Integer bodyOwner = bodyTilesMap.get(headPoint);
            if (bodyOwner != null) {
                toKill.add(snake.getPlayerId());
                if (!bodyOwner.equals(snake.getPlayerId())) {
                    collisionBonus.merge(bodyOwner, 1, Integer::sum);
                }
            }
        }

        for (Map.Entry<Integer, Integer> bonus : collisionBonus.entrySet()) {
            PlayerInfo player = context.getPlayersMap().get(bonus.getKey());
            if (player != null && !toKill.contains(bonus.getKey())) {
                for (int i = 0; i < bonus.getValue(); i++) {
                    player.incScore();
                }
            }
        }

        countAlive();
    }

    private boolean checkAppleConsume(int headX, int headY, int playerId) {
        SnakesProto.GameState.Coord foodToRemove = null;

        for (SnakesProto.GameState.Coord food : foods) {
            if (headX == food.getX() && headY == food.getY()) {
                PlayerInfo p = context.getPlayersMap().get(playerId);
                if (p != null) p.incScore();
                foodToRemove = food;
                break;
            }
        }

        if (foodToRemove != null) {
            foods.remove(foodToRemove);
            return true;
        }

        return false;
    }

    private void killSnake(int playerId) {
        System.out.println("Snake died, player id: " + playerId);

        SnakesProto.GameState.Snake dead = snakesMap.get(playerId);
        if (dead == null) return;

        snakesMap.remove(playerId);

        Random random = new Random();
        int x = 0, y = 0;

        for (SnakesProto.GameState.Coord point : dead.getPointsList()) {
            x += point.getX();
            y += point.getY();
            x = normalizeX(x);
            y = normalizeY(y);

            if (random.nextBoolean()) {
                foods.add(SnakesProto.GameState.Coord.newBuilder().setX(x).setY(y).build());
            }
        }

        System.out.println("Player " + playerId + " lost their snake but stays in game");
    }

    public void makeZombie(int playerId) {
        SnakesProto.GameState.Snake snake = snakesMap.get(playerId);
        if (snake != null) {
            SnakesProto.GameState.Snake zombieSnake = snake.toBuilder()
                    .setState(SnakesProto.GameState.Snake.SnakeState.ZOMBIE)
                    .build();
            snakesMap.put(playerId, zombieSnake);
            System.out.println("Snake " + playerId + " is now ZOMBIE");
        }
    }

    private void killAllDeadSnakes() {
        if (toKill.isEmpty()) return;
        for (int id : toKill) {
            killSnake(id);
        }
        toKill.clear();
    }

    public void moveSnakes() {
        ArrayList<SnakesProto.GameState.Snake> snakesTmp = new ArrayList<>(snakesMap.values());
        snakesMap.clear();
        headCollideMap.clear();
        bodyTilesMap.clear();

        for (SnakesProto.GameState.Snake snake : snakesTmp) {
            List<SnakesProto.GameState.Coord> parts = snake.getPointsList();
            if (parts.isEmpty()) continue;

            List<SnakesProto.GameState.Coord> partsNew = new ArrayList<>();

            SnakesProto.GameState.Coord head = parts.get(0);
            int x = head.getX();
            int y = head.getY();

            SnakesProto.Direction direction;
            SnakesProto.Direction prevDirection = snake.getHeadDirection();

            if (snake.getState() == SnakesProto.GameState.Snake.SnakeState.ZOMBIE) {
                direction = prevDirection;
            } else {
                SteerInfo steerInfo = steerMap.get(snake.getPlayerId());
                if (steerInfo != null) {
                    if (forbiddenMoves[prevDirection.getNumber() - 1] != steerInfo.direction) {
                        direction = steerInfo.direction;
                    } else {
                        direction = prevDirection;
                    }
                } else {
                    direction = prevDirection;
                }
            }

            int newX = x, newY = y;
            switch (direction) {
                case UP -> newY = normalizeY(y - 1);
                case DOWN -> newY = normalizeY(y + 1);
                case LEFT -> newX = normalizeX(x - 1);
                case RIGHT -> newX = normalizeX(x + 1);
            }

            partsNew.add(SnakesProto.GameState.Coord.newBuilder().setX(newX).setY(newY).build());

            partsNew.add(SnakesProto.GameState.Coord.newBuilder()
                    .setX(x - newX).setY(y - newY).build());

            headCollideMap.put(Objects.hash(newX, newY), snake.getPlayerId());

            int tx = x, ty = y;
            bodyTilesMap.put(new Point(tx, ty), snake.getPlayerId());

            for (int i = 1; i < parts.size() - 1; i++) {
                SnakesProto.GameState.Coord part = parts.get(i);
                partsNew.add(part);
                tx += part.getX();
                ty += part.getY();
                tx = normalizeX(tx);
                ty = normalizeY(ty);
                bodyTilesMap.put(new Point(tx, ty), snake.getPlayerId());
            }

            SnakesProto.GameState.Coord tail = parts.get(parts.size() - 1);

            boolean ateFood = checkAppleConsume(newX, newY, snake.getPlayerId());
            if (ateFood) {
                partsNew.add(tail);
                tx += tail.getX();
                ty += tail.getY();
                tx = normalizeX(tx);
                ty = normalizeY(ty);
                bodyTilesMap.put(new Point(tx, ty), snake.getPlayerId());
            }

            SnakesProto.GameState.Snake newSnake = snake.toBuilder()
                    .setHeadDirection(direction)
                    .clearPoints()
                    .addAllPoints(partsNew)
                    .build();

            snakesMap.put(snake.getPlayerId(), newSnake);
        }

        steerMap.clear();
    }

    private int normalizeX(int x) {
        if (x < 0) return x + context.getWidth();
        if (x >= context.getWidth()) return x % context.getWidth();
        return x;
    }

    private int normalizeY(int y) {
        if (y < 0) return y + context.getHeight();
        if (y >= context.getHeight()) return y % context.getHeight();
        return y;
    }

    private void move() {
        moveSnakes();
        checkCollision();
        killAllDeadSnakes();
        generateFood();
    }

    private Point findFreeSquare5x5() {
        Set<Point> occupied = getOccupiedCells();

        for (int startX = 0; startX < context.getWidth(); startX++) {
            for (int startY = 0; startY < context.getHeight(); startY++) {
                boolean found = true;

                for (int dx = 0; dx < 5 && found; dx++) {
                    for (int dy = 0; dy < 5 && found; dy++) {
                        int x = normalizeX(startX + dx);
                        int y = normalizeY(startY + dy);
                        if (occupied.contains(new Point(x, y))) {
                            found = false;
                        }
                    }
                }

                if (found) {
                    int centerX = normalizeX(startX + 2);
                    int centerY = normalizeY(startY + 2);
                    return new Point(centerX, centerY);
                }
            }
        }
        return null;
    }

    private boolean initSnake(PlayerInfo info) {
        Point center = findFreeSquare5x5();
        if (center == null) {
            context.setCanJoin(false);
            return false;
        }

        int[] dx = {0, 0, -1, 1};
        int[] dy = {-1, 1, 0, 0};
        SnakesProto.Direction[] directions = {
                SnakesProto.Direction.DOWN, SnakesProto.Direction.UP,
                SnakesProto.Direction.RIGHT, SnakesProto.Direction.LEFT
        };

        int dirIndex = ThreadLocalRandom.current().nextInt(4);
        int tailX = normalizeX(center.x + dx[dirIndex]);
        int tailY = normalizeY(center.y + dy[dirIndex]);

        SnakesProto.GameState.Coord head = SnakesProto.GameState.Coord.newBuilder()
                .setX(center.x).setY(center.y).build();

        SnakesProto.GameState.Coord tailOffset = SnakesProto.GameState.Coord.newBuilder()
                .setX(dx[dirIndex]).setY(dy[dirIndex]).build();

        SnakesProto.GameState.Snake snake = SnakesProto.GameState.Snake.newBuilder()
                .setHeadDirection(directions[dirIndex])
                .setState(SnakesProto.GameState.Snake.SnakeState.ALIVE)
                .setPlayerId(info.getId())
                .addPoints(head)
                .addPoints(tailOffset)
                .build();

        snakesMap.put(snake.getPlayerId(), snake);

        foods.removeIf(food ->
                (food.getX() == center.x && food.getY() == center.y) ||
                        (food.getX() == tailX && food.getY() == tailY)
        );

        return true;
    }

    private void countAlive() {
        int count = 0;
        for (SnakesProto.GameState.Snake snake : snakesMap.values()) {
            if (snake.getState() == SnakesProto.GameState.Snake.SnakeState.ALIVE) {
                count++;
            }
        }
        alive = count;
    }

    @Override
    public void releaseFreshState() {
        move();
        controller.getState(generateState());
    }

    public void applySteer(SnakesProto.GameMessage m) {
        int playerId = m.getSenderId();
        long msgSeq = m.getMsgSeq();
        SnakesProto.Direction newDirection = m.getSteer().getDirection();

        SnakesProto.GameState.Snake snake = snakesMap.get(playerId);
        if (snake == null || snake.getState() == SnakesProto.GameState.Snake.SnakeState.ZOMBIE) {
            return;
        }

        SteerInfo current = steerMap.get(playerId);
        if (current == null || msgSeq > current.msgSeq) {
            SnakesProto.Direction currentDirection = snake.getHeadDirection();
            if (forbiddenMoves[currentDirection.getNumber() - 1] != newDirection) {
                steerMap.put(playerId, new SteerInfo(newDirection, msgSeq));
            }
        }
    }

    public void getListsFromState(SnakesProto.GameState state) {
        snakesMap.clear();
        foods.clear();

        foods = new ArrayList<>(state.getFoodsList());

        for (SnakesProto.GameState.Snake snake : state.getSnakesList()) {
            snakesMap.put(snake.getPlayerId(), snake);
        }

        countAlive();
    }

    public boolean hasSnake(int playerId) {
        return snakesMap.containsKey(playerId);
    }
}