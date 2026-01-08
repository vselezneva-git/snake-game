package ru.nsu.snake.gui;

import ru.nsu.snake.controller.MainController;
import ru.nsu.snake.gui.interfaces.ControlsView;
import ru.nsu.snake.protocol.GameInfo;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashSet;

public class MenuPanel extends JPanel implements ControlsView {

    private final MainController controller;
    private JList<GameInfo> gamesList;
    private JCheckBox viewerCheckbox;
    private DefaultListModel<GameInfo> gamesModel;
    private JFrame parentFrame;

    private static final Color BG_DARK = new Color(25, 25, 30);
    private static final Color BG_LIGHTER = new Color(35, 35, 42);
    private static final Color BORDER_COLOR = new Color(55, 55, 65);
    private static final Color TEXT_WHITE = new Color(240, 240, 240);
    private static final Color TEXT_GRAY = new Color(150, 150, 160);
    private static final Color ACCENT_GREEN = new Color(46, 204, 113);
    private static final Color ACCENT_BLUE = new Color(70, 130, 180);

    public MenuPanel(MainController controller) {
        this.controller = controller;

        setLayout(new BorderLayout(10, 10));
        setBackground(BG_DARK);
        setBorder(new EmptyBorder(15, 15, 15, 15));
        setPreferredSize(new Dimension(350, 400));

        add(createHeaderPanel(), BorderLayout.NORTH);
        add(createGamesPanel(), BorderLayout.CENTER);
        add(createButtonsPanel(), BorderLayout.SOUTH);
    }

    public void setParentFrame(JFrame frame) {
        this.parentFrame = frame;
    }

    public void closeMenu() {
        if (parentFrame != null) {
            parentFrame.dispose();
        }
    }

    private JPanel createHeaderPanel() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(BG_DARK);
        header.setBorder(new EmptyBorder(0, 0, 15, 0));

        JLabel title = new JLabel("Snake Game");
        title.setFont(new Font("Arial", Font.BOLD, 28));
        title.setForeground(TEXT_WHITE);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(title, BorderLayout.CENTER);

        return header;
    }

    private JPanel createGamesPanel() {
        JPanel gamesPanel = new JPanel(new BorderLayout(5, 5));
        gamesPanel.setBackground(BG_DARK);

        JLabel label = new JLabel("Доступные игры:");
        label.setFont(new Font("Arial", Font.BOLD, 14));
        label.setForeground(TEXT_WHITE);
        gamesPanel.add(label, BorderLayout.NORTH);

        gamesModel = new DefaultListModel<>();
        gamesList = new JList<>(gamesModel);
        gamesList.setBackground(BG_LIGHTER);
        gamesList.setForeground(TEXT_WHITE);
        gamesList.setSelectionBackground(ACCENT_BLUE);
        gamesList.setSelectionForeground(Color.WHITE);
        gamesList.setFont(new Font("Arial", Font.PLAIN, 13));
        gamesList.setFixedCellHeight(40);
        gamesList.setCellRenderer(new GameListRenderer());

        gamesList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    GameInfo selected = gamesList.getSelectedValue();
                    if (selected != null) {
                        connectToGame(selected);
                    }
                }
            }
        });

        JScrollPane scrollPane = new JScrollPane(gamesList);
        scrollPane.setBorder(BorderFactory.createLineBorder(BORDER_COLOR));
        scrollPane.getViewport().setBackground(BG_LIGHTER);
        gamesPanel.add(scrollPane, BorderLayout.CENTER);

        return gamesPanel;
    }

    private JPanel createButtonsPanel() {
        JPanel buttonsPanel = new JPanel();
        buttonsPanel.setLayout(new BoxLayout(buttonsPanel, BoxLayout.Y_AXIS));
        buttonsPanel.setBackground(BG_DARK);

        viewerCheckbox = new JCheckBox("Подключиться как наблюдатель");
        viewerCheckbox.setBackground(BG_DARK);
        viewerCheckbox.setForeground(TEXT_GRAY);
        viewerCheckbox.setFont(new Font("Arial", Font.PLAIN, 12));
        viewerCheckbox.setAlignmentX(Component.CENTER_ALIGNMENT);
        buttonsPanel.add(viewerCheckbox);
        buttonsPanel.add(Box.createVerticalStrut(10));

        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        buttonRow.setBackground(BG_DARK);

        JButton newGameBtn = createStyledButton("Новая игра", ACCENT_GREEN);
        newGameBtn.addActionListener(e -> {
            controller.startGame();
            closeMenu();
        });
        buttonRow.add(newGameBtn);

        JButton joinBtn = createStyledButton("Присоединиться", ACCENT_BLUE);
        joinBtn.addActionListener(e -> {
            GameInfo selected = gamesList.getSelectedValue();
            if (selected != null) {
                connectToGame(selected);
            } else {
                JOptionPane.showMessageDialog(this,
                        "Выберите игру из списка",
                        "Внимание",
                        JOptionPane.WARNING_MESSAGE);
            }
        });
        buttonRow.add(joinBtn);

        buttonsPanel.add(buttonRow);

        buttonsPanel.add(Box.createVerticalStrut(15));
        JLabel controlsHint = new JLabel("Управление: W A S D или стрелки");
        controlsHint.setFont(new Font("Arial", Font.PLAIN, 11));
        controlsHint.setForeground(TEXT_GRAY);
        controlsHint.setAlignmentX(Component.CENTER_ALIGNMENT);
        buttonsPanel.add(controlsHint);

        return buttonsPanel;
    }

    private void connectToGame(GameInfo game) {
        controller.connect(game, viewerCheckbox.isSelected());
        closeMenu();
    }

    private JButton createStyledButton(String text, Color color) {
        JButton button = new JButton(text);
        button.setFont(new Font("Arial", Font.BOLD, 12));
        button.setForeground(Color.WHITE);
        button.setBackground(color);
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setPreferredSize(new Dimension(120, 35));
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));

        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                button.setBackground(color.brighter());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                button.setBackground(color);
            }
        });

        return button;
    }

    @Override
    public void updateGames(HashSet<GameInfo> games) {
        SwingUtilities.invokeLater(() -> {
            gamesModel.clear();
            for (GameInfo game : games) {
                gamesModel.addElement(game);
            }
        });
    }

    private class GameListRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value,
                                                      int index, boolean isSelected, boolean cellHasFocus) {
            JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);

            if (value instanceof GameInfo game) {
                label.setText(String.format("<html><b>%s</b><br><font size='2'>%dx%d</font></html>",
                        game.getGameSpecs().getGameName(),
                        game.getGameSpecs().getConfig().getWidth(),
                        game.getGameSpecs().getConfig().getHeight()));
            }

            label.setBorder(new EmptyBorder(5, 10, 5, 10));

            if (!isSelected) {
                label.setBackground(BG_LIGHTER);
                label.setForeground(TEXT_WHITE);
            }

            return label;
        }
    }
}