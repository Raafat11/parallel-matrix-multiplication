package com.parallelmatrix;

/** Validation and row computation shared by the sequential and parallel multipliers. */
final class MatrixKernel {

    private MatrixKernel() {
    }

    static void validateOperands(Matrix a, Matrix b) {
        if (a == null || b == null) {
            throw new IllegalArgumentException("Matrices cannot be null.");
        }
        if (a.getColumns() != b.getRows()) {
            throw new IllegalArgumentException(
                    "Matrix dimensions are incompatible for multiplication.");
        }
    }

    /** Computes rows [startRow, endRow) of a * b into result. */
    static void multiplyRows(Matrix a, Matrix b, Matrix result, int startRow, int endRow) {
        for (int row = startRow; row < endRow; row++) {
            for (int column = 0; column < b.getColumns(); column++) {
                long sum = 0;
                for (int k = 0; k < a.getColumns(); k++) {
                    long product = (long) a.get(row, k) * b.get(k, column);
                    sum = Math.addExact(sum, product);
                }
                result.set(row, column, Math.toIntExact(sum));
            }
        }
    }
}
