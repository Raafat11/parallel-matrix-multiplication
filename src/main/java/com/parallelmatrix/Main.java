package com.parallelmatrix;

import java.util.Locale;
import java.util.Scanner;

/** Interactive console demo: runs both multipliers on the same input and compares them. */
public class Main {

    private static final int DEFAULT_THRESHOLD = 16;
    private static final int MAX_PRINTED_DIMENSION = 10;
    private static final int MAX_THREADS = 64;

    public static void main(String[] args) {
        System.out.println("Parallel Matrix Multiplication Project");
        try (Scanner scanner = new Scanner(System.in)) {
            run(new MatrixInput(scanner));
        } catch (ArithmeticException error) {
            System.out.println("Overflow: a result value does not fit in an int.");
        } catch (IllegalStateException error) {
            System.out.println(error.getMessage());
        }
    }

    private static void run(MatrixInput input) {
        while (true) {
            System.out.println();
            System.out.println("1) Enter matrices manually");
            System.out.println("2) Generate random matrices");
            System.out.println("0) Exit");
            int choice = input.readIntInRange("Choice: ", 0, 2);

            if (choice == 0) {
                return;
            }
            if (choice == 1) {
                multiplyManual(input);
            } else {
                multiplyRandom(input);
            }
        }
    }

    private static void multiplyManual(MatrixInput input) {
        Matrix a = input.readMatrix("Matrix A");
        Matrix b = input.readMatrix("Matrix B");
        if (a.getColumns() != b.getRows()) {
            System.out.println("Cannot multiply: A has " + a.getColumns()
                    + " columns but B has " + b.getRows() + " rows.");
            return;
        }
        compare(input, a, b);
    }

    private static void multiplyRandom(MatrixInput input) {
        int max = MatrixInput.MAX_DIMENSION;
        int rows = input.readIntInRange("Rows of A: ", 1, max);
        int inner = input.readIntInRange("Columns of A (= rows of B): ", 1, max);
        int columns = input.readIntInRange("Columns of B: ", 1, max);

        RandomMatrixGenerator generator = new RandomMatrixGenerator();
        compare(input,
                generator.generateRandomMatrix(rows, inner),
                generator.generateRandomMatrix(inner, columns));
    }

    private static void compare(MatrixInput input, Matrix a, Matrix b) {
        int threads = input.readIntInRange("Threads (1-" + MAX_THREADS + "): ", 1, MAX_THREADS);

        long start = System.nanoTime();
        Matrix sequential = new SequentialMultiplier().multiply(a, b);
        long sequentialNanos = System.nanoTime() - start;

        Matrix parallel;
        long parallelNanos;
        try (ParallelMultiplier multiplier = new ParallelMultiplier(threads, DEFAULT_THRESHOLD)) {
            start = System.nanoTime();
            parallel = multiplier.multiply(a, b);
            parallelNanos = System.nanoTime() - start;
        }

        if (sequential.getRows() <= MAX_PRINTED_DIMENSION
                && sequential.getColumns() <= MAX_PRINTED_DIMENSION) {
            System.out.println("Result:");
            System.out.println(sequential);
        }
        System.out.printf(Locale.US, "Sequential: %.3f ms | Parallel: %.3f ms%n",
                sequentialNanos / 1_000_000.0, parallelNanos / 1_000_000.0);
        System.out.println("(Single run without warm-up; use BenchmarkRunner for real measurements.)");
        System.out.println("Results identical: " + (sequential.equals(parallel) ? "YES" : "NO"));
    }
}
