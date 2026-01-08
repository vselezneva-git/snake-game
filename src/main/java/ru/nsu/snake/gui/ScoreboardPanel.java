package ru.nsu.snake.gui;

import lombok.Setter;
import me.ippolitov.fit.snakes.SnakesProto;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class ScoreboardPanel extends JPanel {

    private final JPanel playersContainer;

    @Setter
    private int currentPlayerId;

    public ScoreboardPanel() {
        setLayout(new BorderLayout());
        setBackground(ColorPalette.PANEL_BACKGROUND);
        setBorder(new EmptyBorder(10, 10, 10, 10));
        setPreferredSize(new Dimension(220, 300));

        JLabel title = new JLabel("Таблица лидеров");
        title.setFont(new Font("Arial", Font.BOLD, 16));
        title.setForeground(ColorPalette.TEXT_PRIMARY);
        title.setBorder(new EmptyBorder(0, 0, 10, 0));
        title.setHorizontalAlignment(SwingConstants.CENTER);
        add(title, BorderLayout.NORTH);

        playersContainer = new JPanel();
        playersContainer.setLayout(new BoxLayout(playersContainer, BoxLayout.Y_AXIS));
        playersContainer.setBackground(ColorPalette.PANEL_BACKGROUND);

        JScrollPane scrollPane = new JScrollPane(playersContainer);
        scrollPane.setBorder(null);
        scrollPane.getViewport().setBackground(ColorPalette.PANEL_BACKGROUND);
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(scrollPane, BorderLayout.CENTER);
    }

    public void updatePlayers(List<SnakesProto.GamePlayer> playerList) {
        playersContainer.removeAll();

        List<SnakesProto.GamePlayer> sorted = new ArrayList<>(playerList);
        sorted.sort(Comparator.comparingInt(SnakesProto.GamePlayer::getScore).reversed());

        int rank = 1;
        for (SnakesProto.GamePlayer player : sorted) {
            if (player.getRole() == SnakesProto.NodeRole.VIEWER) continue;

            JPanel playerRow = createPlayerRow(player, rank);
            playersContainer.add(playerRow);
            playersContainer.add(Box.createVerticalStrut(5));
            rank++;
        }

        playersContainer.revalidate();
        playersContainer.repaint();
    }

    private JPanel createPlayerRow(SnakesProto.GamePlayer player, int rank) {
        JPanel row = new JPanel(new BorderLayout());
        row.setBackground(ColorPalette.BACKGROUND_LIGHT);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColorPalette.BORDER_COLOR, 1),
                new EmptyBorder(8, 10, 8, 10)
        ));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 55));

        JPanel leftPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        leftPanel.setBackground(ColorPalette.BACKGROUND_LIGHT);

        JLabel rankLabel = new JLabel(String.valueOf(rank));
        rankLabel.setFont(new Font("Arial", Font.BOLD, 14));
        rankLabel.setForeground(ColorPalette.TEXT_SECONDARY);
        leftPanel.add(rankLabel);

        JPanel colorDot = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2d = (Graphics2D) g;
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2d.setColor(ColorPalette.getSnakeColor(player.getId()));
                g2d.fillOval(2, 2, 12, 12);
            }
        };
        colorDot.setPreferredSize(new Dimension(16, 16));
        colorDot.setBackground(ColorPalette.BACKGROUND_LIGHT);
        leftPanel.add(colorDot);

        row.add(leftPanel, BorderLayout.WEST);

        JPanel centerPanel = new JPanel();
        centerPanel.setLayout(new BoxLayout(centerPanel, BoxLayout.Y_AXIS));
        centerPanel.setBackground(ColorPalette.BACKGROUND_LIGHT);

        String nameText = player.getName();
        if (player.getId() == currentPlayerId) {
            nameText += " (вы)";
        }

        JLabel nameLabel = new JLabel(nameText);
        nameLabel.setFont(new Font("Arial", Font.BOLD, 12));
        nameLabel.setForeground(ColorPalette.TEXT_PRIMARY);
        centerPanel.add(nameLabel);

        JLabel roleLabel = new JLabel(getRoleText(player.getRole()));
        roleLabel.setFont(new Font("Arial", Font.PLAIN, 10));
        roleLabel.setForeground(getRoleColor(player.getRole()));
        centerPanel.add(roleLabel);

        row.add(centerPanel, BorderLayout.CENTER);

        JLabel scoreLabel = new JLabel(String.valueOf(player.getScore()));
        scoreLabel.setFont(new Font("Arial", Font.BOLD, 18));
        scoreLabel.setForeground(ColorPalette.ACCENT_COLOR);
        row.add(scoreLabel, BorderLayout.EAST);

        return row;
    }

    private String getRoleText(SnakesProto.NodeRole role) {
        return switch (role) {
            case MASTER -> "Master";
            case DEPUTY -> "Deputy";
            case NORMAL -> "Normal";
            default -> "";
        };
    }

    private Color getRoleColor(SnakesProto.NodeRole role) {
        return switch (role) {
            case MASTER -> new Color(255, 215, 0);
            case DEPUTY -> new Color(192, 192, 192);
            default -> ColorPalette.TEXT_SECONDARY;
        };
    }
}