
package com.parallelmatrix;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class BenchmarkRunner {

    private static final BenchmarkConfig CONFIG = new BenchmarkConfig();

    public static void main(String[] args) {

        Path outputPath = args.length > 0
                ? Paths.get(args[0])
                : Paths.get("benchmark_results.csv");

        MatrixMultiplier sequential = new SequentialMultiplier();

        RandomMatrixGenerator generator =
                new RandomMatrixGenerator(-5, 5, 20261202L);

        int availableProcessors =
                Runtime.getRuntime().availableProcessors();

        int[] threadCounts = buildThreadCounts(availableProcessors);

        System.out.println("========== BENCHMARK STARTED ==========");
        System.out.println("Available processors: " + availableProcessors);
        System.out.println("Thread counts: " + Arrays.toString(threadCounts));
        System.out.println("Warm-up runs: " + CONFIG.warmupRuns);
        System.out.println("Measured runs: " + CONFIG.measuredRuns);
        System.out.println("Output file: " + outputPath.toAbsolutePath());
        System.out.println();

        try (CsvWriter csvWriter = new CsvWriter(outputPath)) {

            csvWriter.writeHeader();

            BenchmarkData thresholdData = null;

            // Main benchmark: square matrices
            for (int size : CONFIG.matrixSizes) {

                System.out.println("Testing square matrices: "
                        + size + " x " + size);

                BenchmarkData data = prepareBenchmarkData(
                        sequential,
                        generator,
                        size,
                        size,
                        size
                );

                for (int threads : threadCounts) {

                    runConfiguration(
                            csvWriter,
                            data,
                            threads,
                            CONFIG.defaultThreshold,
                            "MAIN",
                            availableProcessors
                    );
                }

                if (size == CONFIG.thresholdTestSize) {
                    thresholdData = data;
                }

                System.out.println("Finished: " + size + " x " + size);
                System.out.println();
            }

            // Threshold experiment: same matrix size and same thread count
            if (thresholdData != null) {

                int selectedThreads =
                        threadCounts[threadCounts.length - 1];

                System.out.println("========== THRESHOLD EXPERIMENT ==========");
                System.out.println("Matrix size: "
                        + CONFIG.thresholdTestSize + " x "
                        + CONFIG.thresholdTestSize);
                System.out.println("Threads: " + selectedThreads);

                for (int threshold : CONFIG.thresholds) {

                    runConfiguration(
                            csvWriter,
                            thresholdData,
                            selectedThreads,
                            threshold,
                            "THRESHOLD",
                            availableProcessors
                    );
                }

                System.out.println("Threshold experiment finished.");
                System.out.println();
            }

            // Non-square matrix experiment
            System.out.println("========== NON-SQUARE EXPERIMENT ==========");

            BenchmarkData nonSquareData = prepareBenchmarkData(
                    sequential,
                    generator,
                    CONFIG.nonSquareRows,
                    CONFIG.nonSquareInner,
                    CONFIG.nonSquareColumns
            );

            for (int threads : threadCounts) {

                runConfiguration(
                        csvWriter,
                        nonSquareData,
                        threads,
                        CONFIG.defaultThreshold,
                        "NON_SQUARE",
                        availableProcessors
                );
            }

            System.out.println("Non-square experiment finished.");
            System.out.println();

        } catch (IOException e) {

            System.out.println("Error writing CSV file: " + e.getMessage());
            return;
        }

        System.out.println("========== BENCHMARK COMPLETED ==========");
        System.out.println("CSV file created successfully:");
        System.out.println(outputPath.toAbsolutePath());
    }

    // Prepare matrices and measure the sequential baseline once.
    private static BenchmarkData prepareBenchmarkData(
            MatrixMultiplier sequential,
            RandomMatrixGenerator generator,
            int rowsA,
            int columnsA,
            int columnsB) {

        Matrix a = generator.generateRandomMatrix(rowsA, columnsA);
        Matrix b = generator.generateRandomMatrix(columnsA, columnsB);

        // The first sequential run is also used as the reference result.
        Matrix expectedResult = sequential.multiply(a, b);

        // Complete the remaining sequential warm-up runs.
        for (int i = 1; i < CONFIG.warmupRuns; i++) {

            Matrix result = sequential.multiply(a, b);

            verifyResult(expectedResult, result, "Sequential warm-up");
        }

        // Measure the sequential algorithm only once per matrix.
        long[] sequentialTimes = new long[CONFIG.measuredRuns];

        for (int i = 0; i < CONFIG.measuredRuns; i++) {

            long startTime = System.nanoTime();

            Matrix result = sequential.multiply(a, b);

            long endTime = System.nanoTime();

            sequentialTimes[i] = endTime - startTime;

            verifyResult(expectedResult, result, "Sequential measurement");
        }

        return new BenchmarkData(
                a,
                b,
                expectedResult,
                sequentialTimes
        );
    }

    // Run one parallel configuration.
    private static void runConfiguration(
            CsvWriter csvWriter,
            BenchmarkData data,
            int threads,
            int threshold,
            String experiment,
             int availableProcessors) throws IOException  {

        System.out.println(
                experiment
                        + " | Threads: " + threads
                        + " | Threshold: " + threshold
                        + " | Matrix: "
                        + data.a.getRows() + "x" + data.a.getColumns()
                        + " * "
                        + data.b.getRows() + "x" + data.b.getColumns()
        );

        long[] parallelTimes = new long[CONFIG.measuredRuns];

        try (ParallelMultiplier parallel =
                     new ParallelMultiplier(threads, threshold)) {

            // Warm-up runs are not included in the measurements.
            for (int i = 0; i < CONFIG.warmupRuns; i++) {

                Matrix result = parallel.multiply(data.a, data.b);

                verifyResult(
                        data.expectedResult,
                        result,
                        "Parallel warm-up"
                );
            }

            // Actual parallel measurements.
            for (int i = 0; i < CONFIG.measuredRuns; i++) {

                long startTime = System.nanoTime();

                Matrix result = parallel.multiply(data.a, data.b);

                long endTime = System.nanoTime();

                parallelTimes[i] = endTime - startTime;

                // Correctness checking is outside the timed section.
                verifyResult(
                        data.expectedResult,
                        result,
                        "Parallel measurement"
                );

                double sequentialMs =
                        nanosecondsToMilliseconds(data.sequentialTimes[i]);

                double parallelMs =
                        nanosecondsToMilliseconds(parallelTimes[i]);

                double speedup =
                        (double) data.sequentialTimes[i] / parallelTimes[i];

                double efficiency = speedup / threads;

                csvWriter.writeRun(
                        experiment,
                        data,
                        threads,
                        threshold,
                        availableProcessors,
                        i + 1,
                        sequentialMs,
                        parallelMs,
                        speedup,
                        efficiency
                );
            }
        }

        // Calculate summary statistics after all measured runs.
        double sequentialMedian =
                nanosecondsToMilliseconds(median(data.sequentialTimes));

        double parallelMedian =
                nanosecondsToMilliseconds(median(parallelTimes));

        double speedup = sequentialMedian / parallelMedian;

        double efficiency = speedup / threads;

       double sequentialStdDev =
        standardDeviation(data.sequentialTimes) / 1_000_000.0;

double parallelStdDev =
        standardDeviation(parallelTimes) / 1_000_000.0;

        csvWriter.writeSummary(
                experiment,
                data,
                threads,
                threshold,
                availableProcessors,
                sequentialMedian,
                parallelMedian,
                speedup,
                efficiency,
                sequentialStdDev,
                parallelStdDev
        );

        System.out.printf(
                Locale.US,
                "Median Sequential: %.3f ms | Median Parallel: %.3f ms"
                        + " | Speedup: %.3f | Efficiency: %.3f%n",
                sequentialMedian,
                parallelMedian,
                speedup,
                efficiency
        );
    }

    // Build suitable thread counts based on the available processors.
    private static int[] buildThreadCounts(int availableProcessors) {

        int maximumThreads = Math.min(availableProcessors, 8);

        List<Integer> counts = new ArrayList<>();

        for (int threads = 1;
             threads <= maximumThreads;
             threads *= 2) {

            counts.add(threads);
        }

        // Include the actual maximum if it is not a power of two.
        if (counts.get(counts.size() - 1) != maximumThreads) {
            counts.add(maximumThreads);
        }

        int[] result = new int[counts.size()];

        for (int i = 0; i < counts.size(); i++) {
            result[i] = counts.get(i);
        }

        return result;
    }

    // Compare the result with the expected matrix.
    private static void verifyResult(
            Matrix expected,
            Matrix actual,
            String operation) {

        if (!expected.equals(actual)) {

            throw new IllegalStateException(
                    operation + " produced an incorrect result."
            );
        }
    }

    // Return the median of the measured values.
    private static long median(long[] values) {

        long[] sortedValues = values.clone();

        Arrays.sort(sortedValues);

        int middle = sortedValues.length / 2;

        if (sortedValues.length % 2 == 0) {

            return (sortedValues[middle - 1] / 2)
                    + (sortedValues[middle] / 2)
                    + ((sortedValues[middle - 1] % 2
                    + sortedValues[middle] % 2) / 2);
        }

        return sortedValues[middle];
    }

    // Calculate population standard deviation.
    private static double standardDeviation(long[] values) {

        double mean = 0;

        for (long value : values) {
            mean += value;
        }

        mean /= values.length;

        double squaredDifferences = 0;

        for (long value : values) {

            double difference = value - mean;

            squaredDifferences += difference * difference;
        }

        double variance = squaredDifferences / values.length;

        return Math.sqrt(variance);
    }

    private static double nanosecondsToMilliseconds(long nanoseconds) {
        return nanoseconds / 1_000_000.0;
    }

    // Stores the matrices and the shared sequential baseline.
    private static class BenchmarkData {

        private final Matrix a;
        private final Matrix b;
        private final Matrix expectedResult;
        private final long[] sequentialTimes;

        private BenchmarkData(
                Matrix a,
                Matrix b,
                Matrix expectedResult,
                long[] sequentialTimes) {

            this.a = a;
            this.b = b;
            this.expectedResult = expectedResult;
            this.sequentialTimes = sequentialTimes;
        }
    }

    // Centralized benchmark settings.
    private static class BenchmarkConfig {

        private final int[] matrixSizes = {128, 256, 512, 1024};

        private final int[] thresholds = {1, 4, 16, 64, 256, 512};

        private final int defaultThreshold = 16;

        private final int warmupRuns = 3;

        private final int measuredRuns = 7;

        private final int thresholdTestSize = 512;

        // A: 256 x 128
        // B: 128 x 192
        private final int nonSquareRows = 256;

        private final int nonSquareInner = 128;

        private final int nonSquareColumns = 192;
    }

    // Handles CSV file creation and writing.
    private static class CsvWriter implements AutoCloseable {

        private final BufferedWriter writer;

        private CsvWriter(Path outputPath) throws IOException {

            Path absolutePath = outputPath.toAbsolutePath();

            Path parent = absolutePath.getParent();

            if (parent != null) {
                Files.createDirectories(parent);
            }

            writer = Files.newBufferedWriter(
                    absolutePath,
                    StandardCharsets.UTF_8
            );
        }

        private void writeHeader() throws IOException {

            writer.write(
                    "Experiment,RecordType,"
                            + "MatrixARows,MatrixACols,"
                            + "MatrixBRows,MatrixBCols,"
                            + "Threads,Threshold,AvailableProcessors,"
                            + "RunNumber,SequentialTimeMs,ParallelTimeMs,"
                            + "Speedup,Efficiency,"
                            + "SequentialStdDevMs,ParallelStdDevMs"
            );

            writer.newLine();
        }

        private void writeRun(
                String experiment,
                BenchmarkData data,
                int threads,
                int threshold,
                int availableProcessors,
                int runNumber,
                double sequentialMs,
                double parallelMs,
                double speedup,
                double efficiency) throws IOException {

            writer.write(String.format(
                    Locale.US,
                    "%s,RUN,%d,%d,%d,%d,%d,%d,%d,%d,"
                            + "%.6f,%.6f,%.6f,%.6f,,",
                    experiment,
                    data.a.getRows(),
                    data.a.getColumns(),
                    data.b.getRows(),
                    data.b.getColumns(),
                    threads,
                    threshold,
                    availableProcessors,
                    runNumber,
                    sequentialMs,
                    parallelMs,
                    speedup,
                    efficiency
            ));

            writer.newLine();
            writer.flush();
        }

        private void writeSummary(
                String experiment,
                BenchmarkData data,
                int threads,
                int threshold,
                int availableProcessors,
                double sequentialMedian,
                double parallelMedian,
                double speedup,
                double efficiency,
                double sequentialStdDev,
                double parallelStdDev) throws IOException {

            writer.write(String.format(
                    Locale.US,
                    "%s,SUMMARY,%d,%d,%d,%d,%d,%d,%d,0,"
                            + "%.6f,%.6f,%.6f,%.6f,%.6f,%.6f",
                    experiment,
                    data.a.getRows(),
                    data.a.getColumns(),
                    data.b.getRows(),
                    data.b.getColumns(),
                    threads,
                    threshold,
                    availableProcessors,
                    sequentialMedian,
                    parallelMedian,
                    speedup,
                    efficiency,
                    sequentialStdDev,
                    parallelStdDev
            ));

            writer.newLine();
            writer.flush();
        }

        @Override
        public void close() throws IOException {
            writer.close();
        }
    }
}
