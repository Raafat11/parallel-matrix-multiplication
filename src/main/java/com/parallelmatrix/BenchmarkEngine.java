package com.parallelmatrix;

/** Measures one configuration: warm-up, repeated runs, median times and a correctness check. */
final class BenchmarkEngine {

    /** One row of the dashboard. */
    record Result(String size, int threads, int threshold,
                  double sequentialMs, double parallelMs, boolean matches) {

        double speedup() {
            return sequentialMs / parallelMs;
        }

        double efficiency() {
            return speedup() / threads;
        }
    }

    /** Sequential reference result and median time for one pair of matrices. */
    record Baseline(Matrix expected, double medianMs) {
    }

    private final int warmups;
    private final int repeats;

    BenchmarkEngine(int warmups, int repeats) {
        this.warmups = warmups;
        this.repeats = repeats;
    }

    Baseline measureSequential(Matrix a, Matrix b) {
        MatrixMultiplier sequential = new SequentialMultiplier();
        Matrix expected = sequential.multiply(a, b);
        for (int i = 1; i < warmups; i++) {
            sequential.multiply(a, b);
        }
        long[] times = new long[repeats];
        for (int i = 0; i < repeats; i++) {
            long start = System.nanoTime();
            sequential.multiply(a, b);
            times[i] = System.nanoTime() - start;
        }
        return new Baseline(expected, BenchmarkRunner.median(times) / 1_000_000.0);
    }

    Result measureParallel(String size, Matrix a, Matrix b, Baseline baseline,
                           int threads, int threshold) {
        long[] times = new long[repeats];
        boolean matches = true;
        try (ParallelMultiplier parallel = new ParallelMultiplier(threads, threshold)) {
            for (int i = 0; i < warmups; i++) {
                parallel.multiply(a, b);
            }
            for (int i = 0; i < repeats; i++) {
                long start = System.nanoTime();
                Matrix result = parallel.multiply(a, b);
                times[i] = System.nanoTime() - start;
                matches &= baseline.expected().equals(result);
            }
        }
        double parallelMs = BenchmarkRunner.median(times) / 1_000_000.0;
        return new Result(size, threads, threshold, baseline.medianMs(), parallelMs, matches);
    }
}
