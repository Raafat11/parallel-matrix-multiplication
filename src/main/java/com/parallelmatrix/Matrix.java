package com.parallelmatrix;

import java.util.Arrays;

public class Matrix {

    private final int rows;
    private final int columns;
    private final int[][] data;

    public Matrix(int rows, int columns) {
        validateDimensions(rows, columns);
        this.rows = rows;
        this.columns = columns;
        this.data = new int[rows][columns];
    }

    public Matrix(int[][] values) {
        validateValues(values);
        this.rows = values.length;
        this.columns = values[0].length;
        this.data = copyOf(values);
    }

    public int getRows() {
        return rows;
    }

    public int getColumns() {
        return columns;
    }

    public boolean isSquare() {
        return rows == columns;
    }

    public int get(int row, int column) {
        return data[row][column];
    }

    public void set(int row, int column, int value) {
        data[row][column] = value;
    }

    public int[][] toArray() {
        return copyOf(data);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Matrix)) {
            return false;
        }
        Matrix otherMatrix = (Matrix) other;
        return rows == otherMatrix.rows
                && columns == otherMatrix.columns
                && Arrays.deepEquals(data, otherMatrix.data);
    }

    @Override
    public int hashCode() {
        int result = Integer.hashCode(rows);
        result = 31 * result + Integer.hashCode(columns);
        result = 31 * result + Arrays.deepHashCode(data);
        return result;
    }

    @Override
    public String toString() {
        String cellFormat = "%" + widestElementLength() + "d";
        StringBuilder text = new StringBuilder();

        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                text.append(String.format(cellFormat, data[row][column]));
                if (column < columns - 1) {
                    text.append("  ");
                }
            }
            if (row < rows - 1) {
                text.append(System.lineSeparator());
            }
        }
        return text.toString();
    }

    private int widestElementLength() {
        int widest = 1;
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                int length = String.valueOf(data[row][column]).length();
                if (length > widest) {
                    widest = length;
                }
            }
        }
        return widest;
    }

    private static int[][] copyOf(int[][] source) {
        int[][] copy = new int[source.length][];
        for (int row = 0; row < source.length; row++) {
            copy[row] = Arrays.copyOf(source[row], source[row].length);
        }
        return copy;
    }

    private static void validateDimensions(int rows, int columns) {
        if (rows < 1) {
            throw new IllegalArgumentException("Number of rows must be at least 1, but was " + rows + ".");
        }
        if (columns < 1) {
            throw new IllegalArgumentException("Number of columns must be at least 1, but was " + columns + ".");
        }
    }

    private static void validateValues(int[][] values) {
        if (values == null || values.length == 0 || values[0] == null || values[0].length == 0) {
            throw new IllegalArgumentException("Matrix values must contain at least one row and one column.");
        }
        int expectedColumns = values[0].length;
        for (int row = 0; row < values.length; row++) {
            if (values[row] == null || values[row].length != expectedColumns) {
                throw new IllegalArgumentException(
                        "Every row must have " + expectedColumns + " elements, but row " + (row + 1) + " does not.");
            }
        }
    }
}
