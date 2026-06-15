import javax.swing.*;
import java.awt.*;

public class MazePanel extends JPanel {
    private final MazeApp app;

    public MazePanel(MazeApp app) {
        this.app = app;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        boolean[][] matrix = app.getMazeMatrix();
        if (matrix == null) {
            g.setColor(Color.GRAY);
            g.drawString("Enter dimensions and press GET MAZE to start", 20, 30);
            return;
        }

        int w = app.getMazeWidth();
        int h = app.getMazeHeight();
        int panelWidth = getWidth();
        int panelHeight = getHeight();

        int cellSize = Math.min(panelWidth / w, panelHeight / h);
        if (cellSize < 2) cellSize = 2;

        int offsetX = (panelWidth - (cellSize * w)) / 2;
        int offsetY = (panelHeight - (cellSize * h)) / 2;

        Color wallColor = Color.decode(app.getWallCellColorHex());
        Color pathColor = Color.decode(app.getPathColorHex());
        Color gridColor = Color.decode(app.getGridColorHex());

        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                int posX = offsetX + (x * cellSize);
                int posY = offsetY + (y * cellSize);

                if (matrix[x][y]) {
                    g.setColor(wallColor);
                    g.fillRect(posX, posY, cellSize, cellSize);
                } else {
                    if (app.getAnimatedPathCells().contains(new Point(x, y))) {
                        g.setColor(pathColor);
                    } else {
                        g.setColor(Color.WHITE);
                    }
                    g.fillRect(posX, posY, cellSize, cellSize);
                }

                if (app.isDrawGrid()) {
                    g.setColor(gridColor);
                    g.drawRect(posX, posY, cellSize, cellSize);
                }
            }
        }
    }
}