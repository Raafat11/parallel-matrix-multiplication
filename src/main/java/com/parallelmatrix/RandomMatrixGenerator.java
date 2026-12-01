package com.parallelmatrix;

import java.util.Random;


public class RandomMatrixGenerator {

    public static final int DEFAULT_MIN_VALUE = 1;
    public static final int DEFAULT_MAX_VALUE = 10;

    private final int minValue;
    private final int maxValue;
    private final Random random;

    public RandomMatrixGenerator() {
        this(DEFAULT_MIN_VALUE, DEFAULT_MAX_VALUE);
    }

    public RandomMatrixGenerator(int minValue, int maxValue) {
        this(minValue, maxValue, new Random());
    }

    public RandomMatrixGenerator(int minValue, int maxValue, long seed) {
        this(minValue, maxValue, new Random(seed));
    }

    private RandomMatrixGenerator(int minValue, int maxValue, Random random) {
        validateRange(minValue, maxValue);
        this.minValue = minValue;
        this.maxValue = maxValue;
        this.random = random;
    }

    public int getMinValue() {
        return minValue;
    }

    public int getMaxValue() {
        return maxValue;
    }

    public Matrix generateRandomMatrix(int rows, int columns) {
        Matrix matrix = new Matrix(rows, columns);
        int numberOfPossibleValues = maxValue - minValue + 1;

        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                matrix.set(row, column, minValue + random.nextInt(numberOfPossibleValues));
            }
        }
        return matrix;
    }

    public static Matrix generateIdentityMatrix(int size) {
        Matrix matrix = new Matrix(size, size);
        for (int i = 0; i < size; i++) {
            matrix.set(i, i, 1);
        }
        return matrix;
    }
    
    public static Matrix generateZeroMatrix(int rows, int columns) {
        return new Matrix(rows, columns);
    }

    private static void validateRange(int minValue, int maxValue) {
        if (minValue > maxValue) {
            throw new IllegalArgumentException(
                    "Minimum value (" + minValue + ") must not be greater than maximum value (" + maxValue + ").");
        }
        long numberOfPossibleValues = (long) maxValue - minValue + 1;
        if (numberOfPossibleValues > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("The range between minimum and maximum value is too large.");
        }
    }
}
