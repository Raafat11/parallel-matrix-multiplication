package com.parallelmatrix;

import java.util.Random;

/**
 * Self-contained test suite (no JUnit needed): run with
 * {@code java -cp out com.parallelmatrix.MatrixTest}. Exit code is 0 only if every test passes.
 *
 * How correctness is verified (this answers "How did you verify correctness?"):
 *  1. KNOWN ANSWERS   - small products computed by hand, so a bug shared by both
 *                       implementations cannot hide.
 *  2. ORACLE          - a tiny independent triple loop on plain int[][] arrays, written inside
 *                       this test and not sharing any code with the project.
 *  3. SEQ == PAR      - sequential and parallel results are compared with Matrix.equals.
 *                       Matrices hold int, so the comparison is EXACT (no tolerance is needed;
 *                       a tolerance would only be required for floating-point values).
 *  4. MANY CONFIGS    - hundreds of random shapes x several thread counts x several thresholds
 *                       (including threshold 1 = maximum splitting and threshold > rows = 1 task).
 *  5. RACE CHECK      - the same big multiplication is repeated many times; any race condition
 *                       would show up as an occasional wrong cell.
 *  6. ERROR HANDLING  - invalid dimensions, null, overflow and bad constructor arguments.
 */
public class MatrixTest {

    private static final long SEED = 12345L;

    private static int passedTests = 0;
    private static int failedTests = 0;

    public static void main(String[] args) {
        System.out.println("========== MATRIX TESTS ==========");

        MatrixMultiplier sequential = new SequentialMultiplier();

        try (ParallelMultiplier parallel = new ParallelMultiplier(4, 2)) {
            knownAnswerTests(sequential, parallel);
            specialMatrixTests(sequential, parallel);
            largeAndOddShapeTests(sequential);
            thresholdEdgeCaseTests(sequential);
            randomizedTests(sequential);
            raceConditionTest(sequential);
            errorHandlingTests(sequential, parallel);
            matrixClassTests();
            generatorTests();
        }

        System.out.println();
        System.out.println("========== TEST SUMMARY ==========");
        System.out.println("Passed: " + passedTests);
        System.out.println("Failed: " + failedTests);
        System.out.println(failedTests == 0 ? "RESULT: ALL TESTS PASSED" : "RESULT: SOME TESTS FAILED");
        System.exit(failedTests == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------ 1. known answers

    private static void knownAnswerTests(MatrixMultiplier sequential, MatrixMultiplier parallel) {
        section("Known answers (computed by hand)");

        testKnownAnswer("Square 2x2", sequential, parallel,
                new int[][]{{1, 2}, {3, 4}},
                new int[][]{{5, 6}, {7, 8}},
                new int[][]{{19, 22}, {43, 50}});

        testKnownAnswer("Non-square 2x3 * 3x2", sequential, parallel,
                new int[][]{{1, 2, 3}, {4, 5, 6}},
                new int[][]{{7, 8}, {9, 10}, {11, 12}},
                new int[][]{{58, 64}, {139, 154}});

        testKnownAnswer("Row x column (1xN * Nx1) gives 1x1", sequential, parallel,
                new int[][]{{1, 2, 3, 4}},
                new int[][]{{5}, {6}, {7}, {8}},
                new int[][]{{70}});

        testKnownAnswer("Column x row (Nx1 * 1xN) gives NxN", sequential, parallel,
                new int[][]{{1}, {2}, {3}},
                new int[][]{{4, 5, 6, 7}},
                new int[][]{{4, 5, 6, 7}, {8, 10, 12, 14}, {12, 15, 18, 21}});

        testKnownAnswer("Negative numbers", sequential, parallel,
                new int[][]{{-1, 2}, {3, -4}},
                new int[][]{{-5, 6}, {7, -8}},
                new int[][]{{19, -22}, {-43, 50}});

        testKnownAnswer("Single element 1x1", sequential, parallel,
                new int[][]{{6}}, new int[][]{{7}}, new int[][]{{42}});
    }

    private static void testKnownAnswer(String name, MatrixMultiplier sequential, MatrixMultiplier parallel,
                                        int[][] a, int[][] b, int[][] expected) {
        run(name, () -> {
            Matrix expectedMatrix = new Matrix(expected);
            Matrix matrixA = new Matrix(a);
            Matrix matrixB = new Matrix(b);
            assertEquals(expectedMatrix, sequential.multiply(matrixA, matrixB), "Sequential result");
            assertEquals(expectedMatrix, parallel.multiply(matrixA, matrixB), "Parallel result");
        });
    }

    // ------------------------------------------------------------------ identity and zero

    private static void specialMatrixTests(MatrixMultiplier sequential, MatrixMultiplier parallel) {
        section("Identity and zero matrices");

        Matrix sample = new Matrix(new int[][]{
                {2, 4, 6, 8},
                {1, 3, 5, 7},
                {9, 8, 7, 6},
                {5, 4, 3, 2}
        });
        Matrix identity = RandomMatrixGenerator.generateIdentityMatrix(4);

        run("A * I = A", () -> {
            assertEquals(sample, sequential.multiply(sample, identity), "Sequential A*I");
            assertEquals(sample, parallel.multiply(sample, identity), "Parallel A*I");
        });
        run("I * A = A", () -> {
            assertEquals(sample, sequential.multiply(identity, sample), "Sequential I*A");
            assertEquals(sample, parallel.multiply(identity, sample), "Parallel I*A");
        });

        run("Big identity (50x50) keeps a random 50x50 matrix unchanged", () -> {
            Matrix random = new RandomMatrixGenerator(-9, 9, SEED).generateRandomMatrix(50, 50);
            Matrix bigIdentity = RandomMatrixGenerator.generateIdentityMatrix(50);
            assertEquals(random, parallel.multiply(random, bigIdentity), "Parallel R*I");
            assertEquals(random, parallel.multiply(bigIdentity, random), "Parallel I*R");
        });

        run("Zero matrix on either side gives a zero matrix of the right size", () -> {
            Matrix zero = RandomMatrixGenerator.generateZeroMatrix(3, 2);
            Matrix other = new Matrix(new int[][]{{1, 2, 3}, {4, 5, 6}});
            Matrix expectedLeft = RandomMatrixGenerator.generateZeroMatrix(3, 3);
            Matrix expectedRight = RandomMatrixGenerator.generateZeroMatrix(2, 2);

            assertEquals(expectedLeft, sequential.multiply(zero, other), "Sequential 0*A");
            assertEquals(expectedLeft, parallel.multiply(zero, other), "Parallel 0*A");
            assertEquals(expectedRight, sequential.multiply(other, zero), "Sequential A*0");
            assertEquals(expectedRight, parallel.multiply(other, zero), "Parallel A*0");
        });
    }

    // ------------------------------------------------------------------ large / odd shapes

    private static void largeAndOddShapeTests(MatrixMultiplier sequential) {
        section("Large and odd shapes");
        RandomMatrixGenerator generator = new RandomMatrixGenerator(-5, 5, SEED);

        int[][] shapes = {
                {200, 150, 180},   // large non-square
                {101, 7, 13},      // odd row count: halving is uneven
                {1, 300, 1},       // one long dot product
                {300, 1, 300},     // outer product
                {97, 97, 97},      // prime-sized square
                {512, 64, 32},     // tall
        };
        try (ParallelMultiplier parallel = new ParallelMultiplier(4, 8)) {
            for (int[] shape : shapes) {
                String name = shape[0] + "x" + shape[1] + " * " + shape[1] + "x" + shape[2];
                run(name, () -> {
                    Matrix a = generator.generateRandomMatrix(shape[0], shape[1]);
                    Matrix b = generator.generateRandomMatrix(shape[1], shape[2]);
                    assertMatchesOracleAndEachOther(a, b, sequential, parallel);
                });
            }
        }
    }

    // ------------------------------------------------------------------ threshold edge cases

    private static void thresholdEdgeCaseTests(MatrixMultiplier sequential) {
        section("Threshold and thread-count edge cases (30x20 * 20x25)");
        RandomMatrixGenerator generator = new RandomMatrixGenerator(-5, 5, SEED);
        Matrix a = generator.generateRandomMatrix(30, 20);
        Matrix b = generator.generateRandomMatrix(20, 25);

        int[][] configurations = {
                // {threads, threshold}
                {1, 1},      // one worker, maximum splitting
                {4, 1},      // maximum splitting: one task per row
                {4, 29},     // threshold just below the row count: exactly one split
                {4, 30},     // threshold equal to the row count: a single task
                {4, 1000},   // threshold far above the row count: a single task
                {8, 3},      // more threads than cores / than tasks
        };
        for (int[] configuration : configurations) {
            String name = "threads=" + configuration[0] + ", threshold=" + configuration[1];
            run(name, () -> {
                try (ParallelMultiplier parallel = new ParallelMultiplier(configuration[0], configuration[1])) {
                    assertMatchesOracleAndEachOther(a, b, sequential, parallel);
                }
            });
        }

        run("Single-row matrix (1xN) with threshold 1", () -> {
            Matrix row = generator.generateRandomMatrix(1, 40);
            Matrix column = generator.generateRandomMatrix(40, 6);
            try (ParallelMultiplier parallel = new ParallelMultiplier(4, 1)) {
                assertMatchesOracleAndEachOther(row, column, sequential, parallel);
            }
        });
    }

    // ------------------------------------------------------------------ randomized tests

    private static void randomizedTests(MatrixMultiplier sequential) {
        section("Randomized tests (random shapes, several thread counts and thresholds)");

        int[][] configurations = {
                // {threads, threshold}
                {1, 1}, {2, 1}, {2, 4}, {4, 2}, {4, 7}, {3, 5}, {8, 1},
        };
        int shapesPerConfiguration = 40;

        for (int[] configuration : configurations) {
            String name = shapesPerConfiguration + " random shapes, threads=" + configuration[0]
                    + ", threshold=" + configuration[1];
            run(name, () -> {
                Random shapeRandom = new Random(SEED + configuration[0] * 31L + configuration[1]);
                RandomMatrixGenerator generator = new RandomMatrixGenerator(-20, 20, shapeRandom.nextLong());

                try (ParallelMultiplier parallel = new ParallelMultiplier(configuration[0], configuration[1])) {
                    for (int i = 0; i < shapesPerConfiguration; i++) {
                        int rowsA = 1 + shapeRandom.nextInt(40);
                        int columnsA = 1 + shapeRandom.nextInt(40);
                        int columnsB = 1 + shapeRandom.nextInt(40);
                        Matrix a = generator.generateRandomMatrix(rowsA, columnsA);
                        Matrix b = generator.generateRandomMatrix(columnsA, columnsB);
                        assertMatchesOracleAndEachOther(a, b, sequential, parallel);
                    }
                }
            });
        }
    }

    // ------------------------------------------------------------------ race condition check

    private static void raceConditionTest(MatrixMultiplier sequential) {
        section("Race-condition check");

        run("Same 256x256 product repeated 30 times (threshold 1, 8 threads) is always identical", () -> {
            RandomMatrixGenerator generator = new RandomMatrixGenerator(-5, 5, SEED);
            Matrix a = generator.generateRandomMatrix(256, 256);
            Matrix b = generator.generateRandomMatrix(256, 256);
            Matrix expected = sequential.multiply(a, b);

            try (ParallelMultiplier parallel = new ParallelMultiplier(8, 1)) {
                for (int repetition = 1; repetition <= 30; repetition++) {
                    assertEquals(expected, parallel.multiply(a, b), "Repetition " + repetition);
                }
            }
        });

        run("One ParallelMultiplier reused for different matrix shapes", () -> {
            RandomMatrixGenerator generator = new RandomMatrixGenerator(-5, 5, SEED);
            try (ParallelMultiplier parallel = new ParallelMultiplier(4, 2)) {
                for (int size = 1; size <= 25; size++) {
                    Matrix a = generator.generateRandomMatrix(size, size + 1);
                    Matrix b = generator.generateRandomMatrix(size + 1, size + 2);
                    assertMatchesOracleAndEachOther(a, b, sequential, parallel);
                }
            }
        });
    }

    // ------------------------------------------------------------------ errors

    private static void errorHandlingTests(MatrixMultiplier sequential, MatrixMultiplier parallel) {
        section("Error handling");

        Matrix twoByThree = new Matrix(2, 3);
        Matrix twoByTwo = new Matrix(2, 2);

        run("Sequential rejects incompatible dimensions (A.cols != B.rows)", () ->
                expectThrows(IllegalArgumentException.class, () -> sequential.multiply(twoByThree, twoByTwo)));
        run("Parallel rejects incompatible dimensions (A.cols != B.rows)", () ->
                expectThrows(IllegalArgumentException.class, () -> parallel.multiply(twoByThree, twoByTwo)));

        run("Sequential rejects null A", () ->
                expectThrows(IllegalArgumentException.class, () -> sequential.multiply(null, new Matrix(1, 1))));
        run("Sequential rejects null B", () ->
                expectThrows(IllegalArgumentException.class, () -> sequential.multiply(new Matrix(1, 1), null)));
        run("Parallel rejects null A", () ->
                expectThrows(IllegalArgumentException.class, () -> parallel.multiply(null, new Matrix(1, 1))));
        run("Parallel rejects null B", () ->
                expectThrows(IllegalArgumentException.class, () -> parallel.multiply(new Matrix(1, 1), null)));

        Matrix hugeRow = new Matrix(new int[][]{{Integer.MAX_VALUE, Integer.MAX_VALUE}});
        Matrix twos = new Matrix(new int[][]{{2}, {2}});
        run("Sequential detects int overflow instead of returning a wrong number", () ->
                expectThrows(ArithmeticException.class, () -> sequential.multiply(hugeRow, twos)));
        run("Parallel detects int overflow instead of returning a wrong number", () ->
                expectThrows(ArithmeticException.class, () -> parallel.multiply(hugeRow, twos)));

        run("ParallelMultiplier rejects parallelism <= 0", () ->
                expectThrows(IllegalArgumentException.class, () -> new ParallelMultiplier(0, 1)));
        run("ParallelMultiplier rejects threshold <= 0", () ->
                expectThrows(IllegalArgumentException.class, () -> new ParallelMultiplier(1, 0)));
    }

    // ------------------------------------------------------------------ Matrix and generator

    private static void matrixClassTests() {
        section("Matrix class");

        run("Matrix rejects 0 rows or 0 columns", () -> {
            expectThrows(IllegalArgumentException.class, () -> new Matrix(0, 3));
            expectThrows(IllegalArgumentException.class, () -> new Matrix(3, 0));
        });
        run("Matrix rejects null, empty and jagged arrays", () -> {
            expectThrows(IllegalArgumentException.class, () -> new Matrix((int[][]) null));
            expectThrows(IllegalArgumentException.class, () -> new Matrix(new int[0][0]));
            expectThrows(IllegalArgumentException.class, () -> new Matrix(new int[][]{{1, 2}, {3}}));
        });
        run("Matrix copies its input (later changes to the array do not leak in)", () -> {
            int[][] values = {{1, 2}, {3, 4}};
            Matrix matrix = new Matrix(values);
            values[0][0] = 99;
            assertTrue(matrix.get(0, 0) == 1, "Matrix must not share the caller's array");
            int[][] copy = matrix.toArray();
            copy[1][1] = 99;
            assertTrue(matrix.get(1, 1) == 4, "toArray() must return a copy");
        });
        run("Matrix dimensions, isSquare and equals", () -> {
            Matrix square = new Matrix(3, 3);
            Matrix wide = new Matrix(2, 5);
            assertTrue(square.isSquare() && !wide.isSquare(), "isSquare");
            assertTrue(wide.getRows() == 2 && wide.getColumns() == 5, "dimensions");
            assertTrue(!new Matrix(2, 3).equals(new Matrix(3, 2)), "different shapes must not be equal");
        });
    }

    private static void generatorTests() {
        section("RandomMatrixGenerator");

        run("Same seed gives the same matrix", () -> {
            Matrix first = new RandomMatrixGenerator(-5, 5, 7L).generateRandomMatrix(10, 10);
            Matrix second = new RandomMatrixGenerator(-5, 5, 7L).generateRandomMatrix(10, 10);
            assertEquals(first, second, "Seeded matrices");
        });
        run("Generated values stay inside [min, max]", () -> {
            Matrix matrix = new RandomMatrixGenerator(-3, 4, 1L).generateRandomMatrix(40, 40);
            for (int row = 0; row < 40; row++) {
                for (int column = 0; column < 40; column++) {
                    int value = matrix.get(row, column);
                    assertTrue(value >= -3 && value <= 4, "value " + value + " out of range");
                }
            }
        });
        run("Identity has ones on the diagonal and zeros elsewhere", () -> {
            Matrix identity = RandomMatrixGenerator.generateIdentityMatrix(5);
            for (int row = 0; row < 5; row++) {
                for (int column = 0; column < 5; column++) {
                    assertTrue(identity.get(row, column) == (row == column ? 1 : 0), "identity cell");
                }
            }
        });
        run("Generator rejects min > max", () ->
                expectThrows(IllegalArgumentException.class, () -> new RandomMatrixGenerator(5, -5)));
    }

    // ------------------------------------------------------------------ independent oracle

    /** Plain triple loop on int[][]; deliberately shares no code with the project. */
    private static Matrix oracleMultiply(Matrix a, Matrix b) {
        int[][] left = a.toArray();
        int[][] right = b.toArray();
        int[][] product = new int[left.length][right[0].length];
        for (int i = 0; i < left.length; i++) {
            for (int j = 0; j < right[0].length; j++) {
                long sum = 0;
                for (int k = 0; k < right.length; k++) {
                    sum += (long) left[i][k] * right[k][j];
                }
                product[i][j] = (int) sum;
            }
        }
        return new Matrix(product);
    }

    private static void assertMatchesOracleAndEachOther(Matrix a, Matrix b,
                                                         MatrixMultiplier sequential,
                                                         MatrixMultiplier parallel) {
        Matrix oracle = oracleMultiply(a, b);
        Matrix sequentialResult = sequential.multiply(a, b);
        Matrix parallelResult = parallel.multiply(a, b);

        assertEquals(oracle, sequentialResult, "Sequential vs independent oracle");
        assertEquals(sequentialResult, parallelResult, "Parallel vs Sequential");
    }

    // ------------------------------------------------------------------ tiny test framework

    private static void section(String title) {
        System.out.println();
        System.out.println("--- " + title + " ---");
    }

    private static void run(String testName, Runnable body) {
        try {
            body.run();
            passedTests++;
            System.out.println("[PASS] " + testName);
        } catch (Throwable problem) {
            failedTests++;
            System.out.println("[FAIL] " + testName + " - " + problem);
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertEquals(Matrix expected, Matrix actual, String what) {
        if (!expected.equals(actual)) {
            throw new AssertionError(what + " differs: expected " + expected.getRows() + "x"
                    + expected.getColumns() + " matrix\n" + expected + "\nbut got "
                    + actual.getRows() + "x" + actual.getColumns() + " matrix\n" + actual);
        }
    }

    private static void expectThrows(Class<? extends Throwable> expectedType, Runnable action) {
        try {
            action.run();
        } catch (Throwable thrown) {
            if (expectedType.isInstance(thrown)) {
                return;
            }
            throw new AssertionError("Expected " + expectedType.getSimpleName() + " but got " + thrown);
        }
        throw new AssertionError("Expected " + expectedType.getSimpleName() + " but nothing was thrown.");
    }
}