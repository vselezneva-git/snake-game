package ru.nsu.snake;

import ru.nsu.snake.controller.GameContext;
import ru.nsu.snake.controller.MainController;
import ru.nsu.snake.gui.ColorPalette;
import ru.nsu.snake.gui.MenuPanel;

import javax.swing.*;

public class Main {
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            System.out.println("Could not set system look and feel: " + e.getMessage());
        }

        SwingUtilities.invokeLater(() -> {
            GameContext context = new GameContext();
            MainController controller = new MainController(context);

            JFrame frame = new JFrame("Snake Online");
            frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
            frame.getContentPane().setBackground(ColorPalette.BACKGROUND_DARK);

            MenuPanel menuPanel = new MenuPanel(controller);
            menuPanel.setParentFrame(frame);
            controller.setControls(menuPanel);

            frame.add(menuPanel);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setResizable(false);
            frame.setVisible(true);
        });
    }
}