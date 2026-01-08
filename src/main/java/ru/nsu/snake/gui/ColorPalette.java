package ru.nsu.snake.gui;

import java.awt.*;

public class ColorPalette {

    public static final Color BACKGROUND_DARK = new Color(30, 30, 40);
    public static final Color BACKGROUND_LIGHT = new Color(45, 45, 60);
    public static final Color PANEL_BACKGROUND = new Color(40, 40, 55);
    public static final Color BORDER_COLOR = new Color(70, 70, 90);
    public static final Color TEXT_PRIMARY = new Color(230, 230, 240);
    public static final Color TEXT_SECONDARY = new Color(160, 160, 180);
    public static final Color ACCENT_COLOR = new Color(100, 180, 255);
    public static final Color FOOD_COLOR = new Color(255, 80, 80);
    public static final Color GRID_COLOR = new Color(50, 50, 65);

    public static final Color MASTER_COLOR = new Color(255, 215, 0);
    public static final Color DEPUTY_COLOR = new Color(192, 192, 192);
    public static final Color NORMAL_COLOR = new Color(205, 127, 50);

    private static final Color[] SNAKE_COLORS = {
            new Color(46, 204, 113),
            new Color(52, 152, 219),
            new Color(155, 89, 182),
            new Color(241, 196, 15),
            new Color(230, 126, 34),
            new Color(231, 76, 60),
            new Color(26, 188, 156),
            new Color(236, 240, 241),
            new Color(241, 148, 138),
            new Color(133, 193, 233)
    };

    public static Color getSnakeColor(int playerId) {
        int index = Math.abs(playerId) % SNAKE_COLORS.length;
        return SNAKE_COLORS[index];
    }

}