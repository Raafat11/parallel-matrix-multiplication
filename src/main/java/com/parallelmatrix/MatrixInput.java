package com.parallelmatrix;

import java.util.NoSuchElementException;
import java.util.Scanner;

public class MatrixInput {

    public static final int MAX_DIMENSION = 1000;

    private final Scanner scanner;

    public MatrixInput(Scanner scanner) {
        if (scanner == null) {
            throw new IllegalArgumentException("Scanner must not be null.");
        }
        this.scanner = scanner;
    }
    
    public Matrix readMatrix(String matrixName) {
        System.out.println("=== " + matrixName + " ===");
        int rows = readIntInRange("Number of rows: ", 1, MAX_DIMENSION);
        int columns = readIntInRange("Number of columns: ", 1, MAX_DIMENSION);

        Matrix matrix = new Matrix(rows, columns);
        System.out.println("Enter each row on its own line, with numbers separated by spaces.");
        for (int row = 0; row < rows; row++) {
            int[] rowValues = readRow(row + 1, columns);
            for (int column = 0; column < columns; column++) {
                matrix.set(row, column, rowValues[column]);
            }
        }

        System.out.println(matrixName + " (" + rows + " x " + columns + "):");
        System.out.println(matrix);
        return matrix;
    }
    
    public int readIntInRange(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            try {
                int value = parseWholeNumber(readLine().trim());
                if (value < min || value > max) {
                    throw new IllegalArgumentException("The number must be between " + min + " and " + max + ".");
                }
                return value;
            } catch (IllegalArgumentException error) {
                System.out.println("Invalid input: " + error.getMessage() + " Please try again.");
            }
        }
    }

    private int[] readRow(int rowNumber, int expectedCount) {
        while (true) {
            System.out.print("Row " + rowNumber + " (" + expectedCount + " numbers): ");
            try {
                return parseRow(readLine(), expectedCount);
            } catch (IllegalArgumentException error) {
                System.out.println("Invalid input: " + error.getMessage() + " Please enter this row again.");
            }
        }
    }

    private int[] parseRow(String line, int expectedCount) {
        String[] parts = line.trim().split("\\s+");
        if (parts.length != expectedCount) {
            throw new IllegalArgumentException(
                    "Expected " + expectedCount + " numbers but found " + parts.length + ".");
        }
        int[] values = new int[expectedCount];
        for (int i = 0; i < expectedCount; i++) {
            values[i] = parseWholeNumber(parts[i]);
        }
        return values;
    }

    private int parseWholeNumber(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("\"" + text + "\" is not a valid whole number.");
        }
    }

    private String readLine() {
        try {
            return scanner.nextLine();
        } catch (NoSuchElementException error) {
            throw new IllegalStateException("The input ended before the matrix was complete.", error);
        }
    }
}
