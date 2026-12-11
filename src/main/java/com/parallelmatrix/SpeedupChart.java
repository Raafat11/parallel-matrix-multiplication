package com.parallelmatrix;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JPanel;

/** Line chart of speedup against thread count, one line per matrix size. */
class SpeedupChart extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final int MARGIN = 45;
    private static final Color[] COLORS = {
        new Color(31, 119, 180), new Color(255, 127, 14), new Color(44, 160, 44),
        new Color(214, 39, 40), new Color(148, 103, 189), new Color(140, 86, 75)
    };

    private final transient List<BenchmarkEngine.Result> results = new ArrayList<>();

    SpeedupChart() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(900, 280));
    }

    void add(BenchmarkEngine.Result result) {
        results.add(result);
        repaint();
    }

    void clear() {
        results.clear();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int width = getWidth() - 2 * MARGIN - 130;
        int height = getHeight() - 2 * MARGIN;
        int maxThreads = 1;
        double maxSpeedup = 1;
        Map<String, List<BenchmarkEngine.Result>> lines = new LinkedHashMap<>();
        for (BenchmarkEngine.Result r : results) {
            maxThreads = Math.max(maxThreads, r.threads());
            maxSpeedup = Math.max(maxSpeedup, r.speedup());
            lines.computeIfAbsent(r.size(), key -> new ArrayList<>()).add(r);
        }
        double top = Math.ceil(maxSpeedup);
        int bottom = MARGIN + height;

        g.setColor(Color.BLACK);
        g.drawString("Speedup vs threads", MARGIN, MARGIN - 20);
        g.drawLine(MARGIN, MARGIN, MARGIN, bottom);
        g.drawLine(MARGIN, bottom, MARGIN + width, bottom);
        for (int i = 0; i <= 4; i++) {
            int y = bottom - height * i / 4;
            g.drawString(String.format("%.1f", top * i / 4), 10, y + 4);
        }

        int index = 0;
        for (Map.Entry<String, List<BenchmarkEngine.Result>> line : lines.entrySet()) {
            g.setColor(COLORS[index % COLORS.length]);
            g.setStroke(new BasicStroke(2f));
            int previousX = -1;
            int previousY = -1;
            for (BenchmarkEngine.Result r : line.getValue()) {
                int x = MARGIN + width * r.threads() / maxThreads;
                int y = bottom - (int) (height * r.speedup() / top);
                g.fillOval(x - 4, y - 4, 8, 8);
                if (previousX >= 0) {
                    g.drawLine(previousX, previousY, x, y);
                }
                previousX = x;
                previousY = y;
                g.drawString(String.valueOf(r.threads()), x - 3, bottom + 16);
            }
            g.drawString(line.getKey(), MARGIN + width + 20, MARGIN + 18 * index);
            index++;
        }
        g.dispose();
    }
}
