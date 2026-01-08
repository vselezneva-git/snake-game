package ru.nsu.snake.gui;

import me.ippolitov.fit.snakes.SnakesProto;

import javax.swing.*;
import java.awt.*;
import java.util.List;

public class GamePanel extends JPanel {

    private static final int CELL_SIZE = 18;
    private static final int CELL_GAP = 1;
    private static final int PADDING = 10;
    private static final String LOADING_MSG = "Ожидание состояния игры...";

    private final int fieldWidth;
    private final int fieldHeight;

    private List<SnakesProto.GameState.Snake> snakes;
    private List<SnakesProto.GameState.Coord> foods;

    public GamePanel(int width, int height) {
        this.fieldWidth = width;
        this.fieldHeight = height;

        int panelWidth = width * CELL_SIZE + PADDING * 2;
        int panelHeight = height * CELL_SIZE + PADDING * 2;

        this.setPreferredSize(new Dimension(panelWidth, panelHeight));
        this.setBackground(ColorPalette.BACKGROUND_DARK);
        this.setFocusable(true);
        this.requestFocus();
        this.requestFocusInWindow();
    }

    public void applyState(SnakesProto.GameState state) {
        snakes = state.getSnakesList();
        foods = state.getFoodsList();
        this.repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        if (snakes == null || foods == null) {
            paintLoadingScreen(g2d);
            return;
        }

        paintField(g2d);
        paintFood(g2d);
        paintSnakes(g2d);
    }

    private void paintLoadingScreen(Graphics2D g2d) {
        g2d.setColor(ColorPalette.TEXT_SECONDARY);
        g2d.setFont(new Font("Arial", Font.BOLD, 16));
        FontMetrics fm = g2d.getFontMetrics();
        int strWidth = fm.stringWidth(LOADING_MSG);
        int x = (getWidth() - strWidth) / 2;
        int y = getHeight() / 2;
        g2d.drawString(LOADING_MSG, x, y);
    }

    private void paintField(Graphics2D g2d) {
        g2d.setColor(ColorPalette.GRID_COLOR);
        for (int i = 0; i <= fieldWidth; i++) {
            int x = PADDING + i * CELL_SIZE;
            g2d.drawLine(x, PADDING, x, PADDING + fieldHeight * CELL_SIZE);
        }
        for (int j = 0; j <= fieldHeight; j++) {
            int y = PADDING + j * CELL_SIZE;
            g2d.drawLine(PADDING, y, PADDING + fieldWidth * CELL_SIZE, y);
        }
    }

    private void paintFood(Graphics2D g2d) {
        g2d.setColor(ColorPalette.FOOD_COLOR);

        for (SnakesProto.GameState.Coord food : foods) {
            int x = PADDING + food.getX() * CELL_SIZE + CELL_SIZE / 2;
            int y = PADDING + food.getY() * CELL_SIZE + CELL_SIZE / 2;
            int size = 8;
            g2d.fillOval(x - size / 2, y - size / 2, size, size);
        }
    }

    private void paintSnakes(Graphics2D g2d) {
        for (SnakesProto.GameState.Snake snake : snakes) {
            int playerId = snake.getPlayerId();
            boolean isZombie = snake.getState() == SnakesProto.GameState.Snake.SnakeState.ZOMBIE;

            Color snakeColor = ColorPalette.getSnakeColor(playerId);

            if (isZombie) {
                snakeColor = makeTransparent(snakeColor, 100);
            }

            int x = 0;
            int y = 0;
            boolean isHead = true;

            for (SnakesProto.GameState.Coord point : snake.getPointsList()) {
                x += point.getX();
                y += point.getY();

                if (x < 0) x += fieldWidth;
                if (x >= fieldWidth) x %= fieldWidth;
                if (y < 0) y += fieldHeight;
                if (y >= fieldHeight) y %= fieldHeight;

                int px = PADDING + x * CELL_SIZE + CELL_GAP;
                int py = PADDING + y * CELL_SIZE + CELL_GAP;
                int size = CELL_SIZE - CELL_GAP * 2;

                if (isHead) {
                    Color headColor = isZombie ? snakeColor : snakeColor.brighter().brighter();
                    g2d.setColor(headColor);
                    g2d.fillRect(px, py, size, size);
                    isHead = false;
                } else {
                    g2d.setColor(snakeColor);
                    g2d.fillRect(px + 1, py + 1, size - 2, size - 2);
                }
            }
        }
    }

    private Color makeTransparent(Color color, int alpha) {
        return new Color(
                color.getRed(),
                color.getGreen(),
                color.getBlue(),
                alpha
        );
    }
}