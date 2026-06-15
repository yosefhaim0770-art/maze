import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MazeApp extends JFrame {
    private static final String CONFIG_URL = "https://backend-qcf9.onrender.com/fm1/get-render-config";
    private static final String MAZE_IMAGE_URL = "https://backend-qcf9.onrender.com/fm1/get-maze-image";

    private JTextField widthField;
    private JTextField heightField;
    private JLabel configDisplayLabel;
    private JButton refreshButton;
    private JButton getMazeButton;
    private JButton checkSolutionButton;

    private MazePanel mazePanel;

    private String wallCellColorHex = "#222222";
    private String pathColorHex = "#00AA00";
    private boolean drawGrid = true;
    private String gridColorHex = "#CCCCCC";
    private int animationDelayMs = 80;

    private boolean[][] mazeMatrix;
    private int mazeWidth = 30;
    private int mazeHeight = 30;

    private List<Point> solutionPath = null;
    private Set<Point> animatedPathCells = new HashSet<>();
    private javax.swing.Timer animationTimer;

    public MazeApp() {
        setTitle("Visual Maze Generator");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(800, 700);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        JPanel topPanel = new JPanel();
        topPanel.setLayout(new BoxLayout(topPanel, BoxLayout.Y_AXIS));
        topPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel configStatusPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        configDisplayLabel = new JLabel("Loading configurations from server...");
        refreshButton = new JButton("Refresh Config");
        configStatusPanel.add(configDisplayLabel);
        configStatusPanel.add(refreshButton);

        JPanel inputPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        inputPanel.add(new JLabel("Width (5-100):"));
        widthField = new JTextField("30", 5);
        inputPanel.add(widthField);
        inputPanel.add(new JLabel("Height (5-100):"));
        heightField = new JTextField("30", 5);
        inputPanel.add(heightField);

        getMazeButton = new JButton("GET MAZE");
        checkSolutionButton = new JButton("Check Solution");
        checkSolutionButton.setEnabled(false);

        inputPanel.add(getMazeButton);
        inputPanel.add(checkSolutionButton);

        topPanel.add(configStatusPanel);
        topPanel.add(inputPanel);
        add(topPanel, BorderLayout.NORTH);

        mazePanel = new MazePanel(this);
        add(mazePanel, BorderLayout.CENTER);

        refreshButton.addActionListener(e -> fetchRenderConfig());
        getMazeButton.addActionListener(e -> handleGetMaze());
        checkSolutionButton.addActionListener(e -> handleCheckSolution());

        fetchRenderConfig();
    }

    private void fetchRenderConfig() {
        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() throws Exception {
                URL url = new URL(CONFIG_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");

                BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = in.readLine()) != null) {
                    response.append(line);
                }
                in.close();
                return response.toString();
            }

            @Override
            protected void done() {
                try {
                    String json = get();
                    wallCellColorHex = parseJsonValue(json, "wallCellColor");
                    pathColorHex = parseJsonValue(json, "pathColor");
                    drawGrid = Boolean.parseBoolean(parseJsonValue(json, "drawGrid"));
                    gridColorHex = parseJsonValue(json, "gridColor");
                    animationDelayMs = Integer.parseInt(parseJsonValue(json, "animationDelayMs"));

                    configDisplayLabel.setText(String.format(
                            "<html><b>Configs Loaded:</b> Walls: %s | Path: %s | Grid: %b | Delay: %dms</html>",
                            wallCellColorHex, pathColorHex, drawGrid, animationDelayMs
                    ));
                    mazePanel.repaint();
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(MazeApp.this,
                            "Failed to fetch config from server. Using defaults.",
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    private void handleGetMaze() {
        if (animationTimer != null && animationTimer.isRunning()) {
            animationTimer.stop();
        }
        solutionPath = null;
        animatedPathCells.clear();
        checkSolutionButton.setEnabled(false);
        refreshButton.setEnabled(true);
        getMazeButton.setEnabled(true);

        mazeWidth = parseDimension(widthField.getText());
        mazeHeight = parseDimension(heightField.getText());

        widthField.setText(String.valueOf(mazeWidth));
        heightField.setText(String.valueOf(mazeHeight));

        SwingWorker<BufferedImage, Void> worker = new SwingWorker<>() {
            @Override
            protected BufferedImage doInBackground() throws Exception {
                String urlWithParams = String.format("%s?width=%d&height=%d", MAZE_IMAGE_URL, mazeWidth, mazeHeight);
                URL url = new URL(urlWithParams);
                return ImageIO.read(url);
            }

            @Override
            protected void done() {
                try {
                    BufferedImage mazeImage = get();
                    if (mazeImage != null) {
                        mazeMatrix = new boolean[mazeWidth][mazeHeight];

                        for (int x = 0; x < mazeWidth; x++) {
                            for (int y = 0; y < mazeHeight; y++) {
                                int pixelX = (x * 16) + 8;
                                int pixelY = (y * 16) + 8;

                                if (pixelX < mazeImage.getWidth() && pixelY < mazeImage.getHeight()) {
                                    int rgb = mazeImage.getRGB(pixelX, pixelY);
                                    int rgbWithoutAlpha = rgb & 0x00FFFFFF;
                                    mazeMatrix[x][y] = (rgbWithoutAlpha != 0x00FFFFFF);
                                } else {
                                    mazeMatrix[x][y] = true;
                                }
                            }
                        }

                        checkSolutionButton.setEnabled(true);
                        mazePanel.repaint();
                    }
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(MazeApp.this,
                            "Failed to load maze image from server.",
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    private void handleCheckSolution() {
        if (mazeMatrix == null) return;

        if (animationTimer != null && animationTimer.isRunning()) {
            animationTimer.stop();
        }
        animatedPathCells.clear();

        solutionPath = findBFSPath();

        if (solutionPath == null) {
            JOptionPane.showMessageDialog(this, "No solution found for this maze!", "Result", JOptionPane.WARNING_MESSAGE);
            mazePanel.repaint();
            return;
        }

        refreshButton.setEnabled(false);
        getMazeButton.setEnabled(false);
        checkSolutionButton.setEnabled(false);

        Iterator<Point> pathIterator = solutionPath.iterator();
        animationTimer = new javax.swing.Timer(animationDelayMs, e -> {
            if (pathIterator.hasNext()) {
                animatedPathCells.add(pathIterator.next());
                mazePanel.repaint();
            } else {
                ((javax.swing.Timer) e.getSource()).stop();
                refreshButton.setEnabled(true);
                getMazeButton.setEnabled(true);
                checkSolutionButton.setEnabled(true);
            }
        });
        animationTimer.start();
    }

    private List<Point> findBFSPath() {
        int w = mazeWidth;
        int h = mazeHeight;

        if (mazeMatrix[0][0] || mazeMatrix[w - 1][h - 1]) return null;

        Queue<Node> queue = new LinkedList<>();
        boolean[][] visited = new boolean[w][h];

        queue.add(new Node(0, 0, null));
        visited[0][0] = true;

        int[] dx = {1, -1, 0, 0};
        int[] dy = {0, 0, 1, -1};
        Node targetNode = null;

        while (!queue.isEmpty()) {
            Node curr = queue.poll();

            if (curr.x == w - 1 && curr.y == h - 1) {
                targetNode = curr;
                break;
            }

            for (int i = 0; i < 4; i++) {
                int nx = curr.x + dx[i];
                int ny = curr.y + dy[i];

                if (nx >= 0 && nx < w && ny >= 0 && ny < h) {
                    if (!mazeMatrix[nx][ny] && !visited[nx][ny]) {
                        visited[nx][ny] = true;
                        queue.add(new Node(nx, ny, curr));
                    }
                }
            }
        }

        if (targetNode == null) return null;

        List<Point> path = new ArrayList<>();
        Node curr = targetNode;
        while (curr != null) {
            path.add(0, new Point(curr.x, curr.y));
            curr = curr.parent;
        }
        return path;
    }

    private int parseDimension(String text) {
        try {
            int val = Integer.parseInt(text.trim());
            if (val >= 5 && val <= 100) {
                return val;
            }
        } catch (NumberFormatException e) {
        }
        return 30;
    }

    private String parseJsonValue(String json, String key) {
        Pattern pattern = Pattern.compile("\"" + key + "\"\\s*:\\s*\"?([^,\"}]+)\"?");
        Matcher matcher = pattern.matcher(json);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return "";
    }

    public boolean[][] getMazeMatrix() { return mazeMatrix; }
    public int getMazeWidth() { return mazeWidth; }
    public int getMazeHeight() { return mazeHeight; }
    public String getWallCellColorHex() { return wallCellColorHex; }
    public String getPathColorHex() { return pathColorHex; }
    public String getGridColorHex() { return gridColorHex; }
    public boolean isDrawGrid() { return drawGrid; }
    public Set<Point> getAnimatedPathCells() { return animatedPathCells; }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new MazeApp().setVisible(true);
        });
    }
}