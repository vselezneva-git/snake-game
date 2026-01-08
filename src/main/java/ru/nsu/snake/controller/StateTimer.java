package ru.nsu.snake.controller;

import lombok.AllArgsConstructor;
import ru.nsu.snake.controller.interfaces.StateConstructor;

@AllArgsConstructor
public class StateTimer implements Runnable {

    private StateConstructor stateConstructor;
    private int delay;

    @Override
    public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                Thread.sleep(delay);
                stateConstructor.releaseFreshState();
            }
        } catch (InterruptedException e) {
            System.out.println("StateTimer interrupted:  " + e.getMessage());
        }
    }
}