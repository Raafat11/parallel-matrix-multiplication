package com.parallelmatrix;

public class SequentialMultiplier implements MatrixMultiplier {

    @Override
    public Matrix multiply(Matrix a, Matrix b) {
        MatrixKernel.validateOperands(a, b);
        Matrix result = new Matrix(a.getRows(), b.getColumns());
        MatrixKernel.multiplyRows(a, b, result, 0, a.getRows());
        return result;
    }
}
