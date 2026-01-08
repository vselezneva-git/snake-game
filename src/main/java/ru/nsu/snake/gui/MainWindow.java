package ru.nsu.snake.gui;

import lombok.Setter;
import me.ippolitov.fit.snakes.SnakesProto;
import ru.nsu.snake.controller.KeyboardHandler;
import ru.nsu.snake.gui.interfaces.BoardView;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class MainWindow extends JFrame implements BoardView {

    private final GamePanel gamePanel;
    private final ScoreboardPanel scoreboardPanel;
    private final Runnable onExitCallback;

    @Setter
    private int id;

    public MainWindow(SnakesProto.GameConfig config, KeyboardHandler keyboardHandler, int playerId, Runnable onExitCallback) {
        super("Snake Online - Игра");

        this.id = playerId;
        this.onExitCallback = onExitCallback;

        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setResizable(false);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                exitGame();
            }
        });

        JPanel mainContainer = new JPanel(new BorderLayout(10, 10));
        mainContainer.setBackground(ColorPalette.BACKGROUND_DARK);
        mainContainer.setBorder(new EmptyBorder(10, 10, 10, 10));

        gamePanel = new GamePanel(config.getWidth(), config.getHeight());
        gamePanel.addKeyListener(keyboardHandler);

        scoreboardPanel = new ScoreboardPanel();
        scoreboardPanel.setCurrentPlayerId(playerId);

        JPanel rightPanel = new JPanel(new BorderLayout(0, 10));
        rightPanel.setBackground(ColorPalette.BACKGROUND_DARK);

        JPanel headerPanel = createHeaderPanel();
        rightPanel.add(headerPanel, BorderLayout.NORTH);
        rightPanel.add(scoreboardPanel, BorderLayout.CENTER);

        JButton exitButton = createExitButton();
        JPanel exitPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        exitPanel.setBackground(ColorPalette.BACKGROUND_DARK);
        exitPanel.add(exitButton);
        rightPanel.add(exitPanel, BorderLayout.SOUTH);

        mainContainer.add(gamePanel, BorderLayout.CENTER);
        mainContainer.add(rightPanel, BorderLayout.EAST);

        setContentPane(mainContainer);
        pack();

        setLocationRelativeTo(null);
        setVisible(true);
        toFront();

        SwingUtilities.invokeLater(() -> {
            gamePanel.requestFocus();
            gamePanel.requestFocusInWindow();
        });
    }

    private void exitGame() {
        int result = JOptionPane.showConfirmDialog(
                this,
                "Вы уверены, что хотите выйти из игры?",
                "Выход",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );

        if (result == JOptionPane.YES_OPTION) {
            if (onExitCallback != null) {
                onExitCallback.run();
            }
            dispose();
        }
    }

    private JPanel createHeaderPanel() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(ColorPalette.PANEL_BACKGROUND);
        header.setBorder(new EmptyBorder(10, 10, 10, 10));

        JLabel title = new JLabel("Игра");
        title.setFont(new Font("Arial", Font.BOLD, 18));
        title.setForeground(ColorPalette.ACCENT_COLOR);
        header.add(title, BorderLayout.WEST);

        JLabel hint = new JLabel("W A S D / Стрелки");
        hint.setFont(new Font("Arial", Font.PLAIN, 11));
        hint.setForeground(ColorPalette.TEXT_SECONDARY);
        header.add(hint, BorderLayout.EAST);

        return header;
    }

    private JButton createExitButton() {
        JButton button = new JButton("Выйти из игры");
        button.setFont(new Font("Arial", Font.BOLD, 12));
        button.setForeground(Color.WHITE);
        button.setBackground(new Color(231, 76, 60));
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setPreferredSize(new Dimension(150, 35));
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));

        button.addActionListener(e -> exitGame());

        button.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                button.setBackground(new Color(192, 57, 43));
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                button.setBackground(new Color(231, 76, 60));
            }
        });

        return button;
    }

    @Override
    public void applyState(SnakesProto.GameState state) {
        SwingUtilities.invokeLater(() -> {
            scoreboardPanel.setCurrentPlayerId(id);
            scoreboardPanel.updatePlayers(state.getPlayers().getPlayersList());
            gamePanel.applyState(state);
        });
    }

    public void focusOnGame() {
        SwingUtilities.invokeLater(() -> {
            gamePanel.requestFocus();
            gamePanel.requestFocusInWindow();
        });
    }
}