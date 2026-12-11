package com.parallelmatrix;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

/** Swing GUI: generates matrices, runs repeated benchmarks and shows a speedup table and plot. */
public class BenchmarkDashboard extends JFrame {

    private static final long serialVersionUID = 1L;
    private static final String[] COLUMNS = {
        "Size", "Threads", "Threshold", "Sequential (ms)", "Parallel (ms)",
        "Speedup", "Efficiency", "Correct"
    };

    private final JTextField sizes = new JTextField("256, 512, 256x128x192");
    private final JTextField threads = new JTextField("1, 2, 4, 8");
    private final JTextField threshold = new JTextField("16");
    private final JTextField warmups = new JTextField("3");
    private final JTextField repeats = new JTextField("5");
    private final JTextField seed = new JTextField("20261202");
    private final JButton run = new JButton("Run benchmark");
    private final JButton export = new JButton("Export CSV");
    private final JLabel status = new JLabel("Ready.");
    private final DefaultTableModel table = new DefaultTableModel(COLUMNS, 0);
    private final SpeedupChart chart = new SpeedupChart();

    /** Matrix dimensions: (rows x inner) times (inner x columns). */
    private record Shape(int rows, int inner, int columns) {

        String label() {
            return rows + "x" + inner + "x" + columns;
        }
    }

    private record Settings(List<Shape> shapes, int[] threads, int threshold,
                            int warmups, int repeats, long seed) {
    }

    public BenchmarkDashboard() {
        super("Parallel Matrix Multiplication - Benchmark Dashboard");

        JPanel form = new JPanel(new GridLayout(0, 4, 8, 6));
        addField(form, "Sizes (N or AxBxC)", sizes);
        addField(form, "Threads", threads);
        addField(form, "Threshold (rows)", threshold);
        addField(form, "Warm-up runs", warmups);
        addField(form, "Measured runs", repeats);
        addField(form, "Random seed", seed);
        form.add(run);
        form.add(export);

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setBorder(BorderFactory.createEmptyBorder(10, 10, 5, 10));
        top.add(form, BorderLayout.CENTER);
        top.add(status, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(new JTable(table)), BorderLayout.CENTER);
        add(chart, BorderLayout.SOUTH);

        export.setEnabled(false);
        run.addActionListener(event -> start());
        export.addActionListener(event -> exportCsv());

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 750);
        setLocationRelativeTo(null);
    }

    private static void addField(JPanel form, String label, JTextField field) {
        form.add(new JLabel(label));
        form.add(field);
    }

    private Settings readSettings() {
        List<Shape> shapes = new ArrayList<>();
        for (String text : sizes.getText().split(",")) {
            String[] parts = text.trim().toLowerCase(Locale.ROOT).split("x");
            if (parts.length != 1 && parts.length != 3) {
                throw new IllegalArgumentException("Size must be N or AxBxC: " + text.trim());
            }
            int rows = number(parts[0], 1, 2048);
            shapes.add(parts.length == 1
                    ? new Shape(rows, rows, rows)
                    : new Shape(rows, number(parts[1], 1, 2048), number(parts[2], 1, 2048)));
        }
        int[] counts = Arrays.stream(threads.getText().split(","))
                .mapToInt(text -> number(text, 1, 64))
                .sorted()
                .distinct()
                .toArray();
        return new Settings(shapes, counts,
                number(threshold.getText(), 1, 100_000),
                number(warmups.getText(), 0, 20),
                number(repeats.getText(), 1, 50),
                Long.parseLong(seed.getText().trim()));
    }

    private static int number(String text, int min, int max) {
        int value = Integer.parseInt(text.trim());
        if (value < min || value > max) {
            throw new IllegalArgumentException(value + " is not between " + min + " and " + max + ".");
        }
        return value;
    }

    private void start() {
        Settings settings;
        try {
            settings = readSettings();
        } catch (IllegalArgumentException error) {
            showError("Invalid input: " + error.getMessage());
            return;
        }
        table.setRowCount(0);
        chart.clear();
        run.setEnabled(false);
        export.setEnabled(false);
        status.setText("Running...");
        createWorker(settings).execute();
    }

    /** Benchmarks run off the event thread so the window stays responsive. */
    private SwingWorker<Void, BenchmarkEngine.Result> createWorker(Settings settings) {
        return new SwingWorker<>() {
            @Override
            protected Void doInBackground() {
                BenchmarkEngine engine = new BenchmarkEngine(settings.warmups(), settings.repeats());
                RandomMatrixGenerator generator = new RandomMatrixGenerator(-5, 5, settings.seed());
                for (Shape shape : settings.shapes()) {
                    Matrix a = generator.generateRandomMatrix(shape.rows(), shape.inner());
                    Matrix b = generator.generateRandomMatrix(shape.inner(), shape.columns());
                    BenchmarkEngine.Baseline baseline = engine.measureSequential(a, b);
                    for (int count : settings.threads()) {
                        publish(engine.measureParallel(
                                shape.label(), a, b, baseline, count, settings.threshold()));
                    }
                }
                return null;
            }

            @Override
            protected void process(List<BenchmarkEngine.Result> results) {
                results.forEach(BenchmarkDashboard.this::show);
            }

            @Override
            protected void done() {
                run.setEnabled(true);
                export.setEnabled(table.getRowCount() > 0);
                try {
                    get();
                    status.setText("Finished: " + table.getRowCount() + " configurations.");
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException error) {
                    status.setText("Failed.");
                    showError(error.getCause().toString());
                }
            }
        };
    }

    private void show(BenchmarkEngine.Result r) {
        table.addRow(new Object[] {
            r.size(), r.threads(), r.threshold(),
            format(r.sequentialMs()), format(r.parallelMs()),
            format(r.speedup()), format(r.efficiency()),
            r.matches() ? "YES" : "NO"
        });
        chart.add(r);
    }

    private static String format(double value) {
        return String.format(Locale.US, "%.3f", value);
    }

    private void exportCsv() {
        JFileChooser chooser = new JFileChooser(".");
        chooser.setSelectedFile(new java.io.File("dashboard_results.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        List<String> lines = new ArrayList<>();
        lines.add(String.join(",", COLUMNS));
        for (int row = 0; row < table.getRowCount(); row++) {
            List<String> cells = new ArrayList<>();
            for (int column = 0; column < table.getColumnCount(); column++) {
                cells.add(String.valueOf(table.getValueAt(row, column)));
            }
            lines.add(String.join(",", cells));
        }
        try {
            Files.write(chooser.getSelectedFile().toPath(), lines, StandardCharsets.UTF_8);
            status.setText("Saved " + chooser.getSelectedFile().getName());
        } catch (IOException error) {
            showError("Could not save the file: " + error.getMessage());
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new BenchmarkDashboard().setVisible(true));
    }
}
