package ru.nsu.snake.gui.interfaces;

import ru.nsu.snake.protocol.GameInfo;

import java.util.HashSet;

public interface ControlsView {
    void updateGames(HashSet<GameInfo> games);
}