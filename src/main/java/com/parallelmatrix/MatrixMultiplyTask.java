package com.parallelmatrix;

import java.util.concurrent.RecursiveAction;

public class MatrixMultiplyTask extends RecursiveAction {
    private final Matrix a;
    private final Matrix b;
    private final Matrix result;

    private final int startCell;
    private final int endCell;
    private final int threshold;

    MatrixMultiplyTask(
            Matrix a,
            Matrix b,
            Matrix result,
            int startCell,
            int endCell,
            int threshold) {

        this.a = a;
        this.b = b;
        this.result = result;
        this.startCell = startCell;
        this.endCell = endCell;
        this.threshold = threshold;
    }

    @Override
    protected void compute() {

        int numberOfCells = endCell - startCell;

        if (numberOfCells <= threshold) {
            multiplyCells();
            return;
        }

        int middle = startCell + numberOfCells / 2;

        MatrixMultiplyTask leftTask = new MatrixMultiplyTask(
                a, b, result,
                startCell, middle, threshold);

        MatrixMultiplyTask rightTask = new MatrixMultiplyTask(
                a, b, result,
                middle, endCell, threshold);

        invokeAll(leftTask, rightTask);
    }

    private void multiplyCells() {

        int resultColumns = result.getColumns();

        for (int cell = startCell; cell < endCell; cell++) {

            int row = cell / resultColumns;
            int column = cell % resultColumns;

            long sum = 0;

            for (int k = 0; k < a.getColumns(); k++) {

                long product = (long) a.get(row, k) * b.get(k, column);

                sum = Math.addExact(sum, product);
            }

            result.set(row, column, Math.toIntExact(sum));
        }
    }
}