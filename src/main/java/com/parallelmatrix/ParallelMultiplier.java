
package com.parallelmatrix;

import java.util.concurrent.ForkJoinPool;

public class ParallelMultiplier implements MatrixMultiplier, AutoCloseable {

    private final ForkJoinPool pool;
    private final int threshold;

    public ParallelMultiplier(int parallelism, int threshold) {

        if (parallelism <= 0) {
            throw new IllegalArgumentException("Parallelism must be positive.");
        }

        if (threshold <= 0) {
            throw new IllegalArgumentException("Threshold must be positive.");
        }

        this.pool = new ForkJoinPool(parallelism);
        this.threshold = threshold;
    }

    @Override
    public Matrix multiply(Matrix a, Matrix b) {

        MatrixKernel.validateOperands(a, b);

        Matrix result = new Matrix(a.getRows(), b.getColumns());

        MatrixMultiplyTask task = new MatrixMultiplyTask(
                a,
                b,
                result,
                0,
                result.getRows(),
                threshold
        );

        pool.invoke(task);

        return result;
    }

    @Override
    public void close() {
        pool.shutdown();
    }
}
