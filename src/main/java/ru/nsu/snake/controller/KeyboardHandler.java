package ru.nsu.snake.controller;

import me.ippolitov.fit.snakes.SnakesProto;
import ru.nsu.snake.controller.interfaces.Controller;

import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;

public class KeyboardHandler extends KeyAdapter {

    private final Controller controller;

    public KeyboardHandler(Controller controller) {
        this.controller = controller;
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int key = e.getKeyCode();

        switch (key) {
            case KeyEvent.VK_LEFT, KeyEvent.VK_A -> controller.applySteerMsg(SnakesProto.Direction.LEFT);
            case KeyEvent.VK_RIGHT, KeyEvent.VK_D -> controller.applySteerMsg(SnakesProto.Direction.RIGHT);
            case KeyEvent.VK_UP, KeyEvent.VK_W -> controller.applySteerMsg(SnakesProto.Direction.UP);
            case KeyEvent.VK_DOWN, KeyEvent.VK_S -> controller.applySteerMsg(SnakesProto.Direction.DOWN);
            default -> { /* do nothing */ }
        }
    }
}