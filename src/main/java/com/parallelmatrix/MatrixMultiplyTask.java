
package com.parallelmatrix;

import java.util.concurrent.RecursiveAction;

public class MatrixMultiplyTask extends RecursiveAction {

    private final Matrix a;
    private final Matrix b;
    private final Matrix result;

    private final int startRow;
    private final int endRow;
    private final int threshold;

    MatrixMultiplyTask(
            Matrix a,
            Matrix b,
            Matrix result,
            int startRow,
            int endRow,
            int threshold) {

        this.a = a;
        this.b = b;
        this.result = result;
        this.startRow = startRow;
        this.endRow = endRow;
        this.threshold = threshold;
    }

    @Override
    protected void compute() {

        int numberOfRows = endRow - startRow;

        if (numberOfRows <= threshold) {
            multiplyRows();
            return;
        }

        int middle = startRow + numberOfRows / 2;

        MatrixMultiplyTask leftTask = new MatrixMultiplyTask(
                a, b, result,
                startRow, middle, threshold);

        MatrixMultiplyTask rightTask = new MatrixMultiplyTask(
                a, b, result,
                middle, endRow, threshold);

        invokeAll(leftTask, rightTask);
    }

    private void multiplyRows() {

        for (int row = startRow; row < endRow; row++) {

            for (int column = 0;
                 column < result.getColumns();
                 column++) {

                long sum = 0;

                for (int k = 0; k < a.getColumns(); k++) {

                    long product =
                            (long) a.get(row, k) * b.get(k, column);

                    sum = Math.addExact(sum, product);
                }

                result.set(row, column, Math.toIntExact(sum));
            }
        }
    }
}
