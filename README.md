# Parallel Matrix Multiplication

A Java implementation of **sequential and parallel matrix
multiplication** using the **Fork/Join Framework**. The project compares
both implementations, validates correctness across square and non-square
matrices, and measures performance under different thread counts and
task-splitting thresholds.

------------------------------------------------------------------------

## Table of Contents

-   [Overview](#overview)
-   [Key Features](#key-features)
-   [Project Structure](#project-structure)
-   [Requirements](#requirements)
-   [Build and Run](#build-and-run)
-   [Testing and Validation](#testing-and-validation)
-   [Benchmarking](#benchmarking)
-   [Parallel Design](#parallel-design)
-   [Benchmark Results](#benchmark-results)
-   [CSV Output](#csv-output)
-   [Implementation Notes](#implementation-notes)

------------------------------------------------------------------------

## Overview

Given two matrices:

-   Matrix **A** with dimensions `m × n`
-   Matrix **B** with dimensions `n × p`

the program computes their product **C = A × B**, where the resulting
matrix has dimensions `m × p`.

Matrix multiplication is valid only when the number of columns in A
equals the number of rows in B:

``` text
A.columns == B.rows
```

This project provides two implementations of the same operation:

1.  **Sequential multiplication** --- performs the standard matrix
    multiplication algorithm on one execution thread.
2.  **Parallel multiplication** --- divides the output matrix into row
    ranges and processes those ranges concurrently using Java's
    Fork/Join Framework.

The two implementations are checked against each other and against
independently calculated expected results in the test suite.

## Key Features

-   Sequential and parallel matrix multiplication.
-   Support for square and non-square matrices.
-   Recursive row-block decomposition using `RecursiveAction`.
-   Configurable Fork/Join parallelism and task threshold.
-   Input and dimension validation.
-   Integer overflow detection during accumulation and result
    conversion.
-   Matrix utilities, including equality checks and defensive copying.
-   Reproducible random matrix generation using a seed.
-   Automated correctness tests without an external testing framework.
-   Benchmark experiments with warm-up runs, repeated measurements,
    medians, and standard deviations.
-   CSV export for further analysis and visualization.

## Project Structure

``` text
parallel-matrix-multiplication/
│
├── src/
│   └── main/
│       └── java/
│           └── com/
│               └── parallelmatrix/
│                   ├── Main.java
│                   ├── Matrix.java
│                   ├── MatrixInput.java
│                   ├── RandomMatrixGenerator.java
│                   ├── MatrixMultiplier.java
│                   ├── MatrixKernel.java
│                   ├── SequentialMultiplier.java
│                   ├── MatrixMultiplyTask.java
│                   ├── ParallelMultiplier.java
│                   ├── MatrixTest.java
│                   ├── BenchmarkRunner.java
│                   ├── BenchmarkDashboard.java
│                   ├── BenchmarkEngine.java
│                   └── SpeedupChart.java
│
├── benchmark_results.csv
├── README.md
└── .gitignore
```

### Main Components

  -----------------------------------------------------------------------
  File                                Responsibility
  ----------------------------------- -----------------------------------
  `Main.java`                         Application entry point.

  `Matrix.java`                       Represents a matrix and provides
                                      dimensions, element access,
                                      conversion, equality, and related
                                      utilities.

  `MatrixInput.java`                  Handles matrix input for the
                                      application.

  `RandomMatrixGenerator.java`        Generates random, zero, and
                                      identity matrices.

  `MatrixMultiplier.java`             Common interface implemented by the
                                      multiplication strategies.

  `SequentialMultiplier.java`         Standard sequential matrix
                                      multiplication implementation.

  `MatrixMultiplyTask.java`           Recursive Fork/Join task that
                                      processes a range of output rows.

  `ParallelMultiplier.java`           Configures and executes parallel
                                      multiplication using a
                                      `ForkJoinPool`.

  `MatrixTest.java`                   Self-contained automated
                                      correctness and validation test
                                      suite.

  `BenchmarkRunner.java`              Runs performance experiments and
                                      exports measurements to CSV.
  -----------------------------------------------------------------------

## Requirements

-   **Java Development Kit (JDK) 17 or later**
-   A terminal or command prompt
-   No external libraries are required.
-   No Maven or Gradle installation is required.

Check your Java installation:

``` powershell
java -version
javac -version
```

## Build and Run

Run the following commands from the project root directory.

### 1. Compile the project

``` powershell
javac -d out src\main\java\com\parallelmatrix\*.java
```

This compiles the Java source files and places the generated `.class`
files in the `out` directory.

### 2. Run the application

``` powershell
java -cp out com.parallelmatrix.Main
```

`Main` opens a console menu: enter matrices by hand or generate random ones,
then it runs both multipliers, prints their times and checks that the results match.

### 3. Run the test suite

``` powershell
java -cp out com.parallelmatrix.MatrixTest
```

The test program prints each test result and a final summary. It exits
with code `0` when all tests pass and a non-zero code when one or more
tests fail.

### 4. Run the benchmark

``` powershell
java -cp out com.parallelmatrix.BenchmarkRunner
```

The benchmark writes its results to:

``` text
benchmark_results.csv
```

**Important:** Running the benchmark with no arguments writes to the
default CSV path and overwrites an existing `benchmark_results.csv`.

A different output path can be supplied as the first argument:

``` powershell
java -cp out com.parallelmatrix.BenchmarkRunner benchmark_run.csv
```

### 5. Run the benchmark dashboard (GUI)

``` powershell
java -cp out com.parallelmatrix.BenchmarkDashboard
```

Choose sizes, threads, threshold and number of runs, then press **Run benchmark**
to see the results table and speedup plot. **Export CSV** saves the table.

## Testing and Validation

The project includes a standalone test suite. It does not require JUnit
or another external testing dependency.

Correctness is checked using several complementary approaches:

### 1. Known-answer tests

Small matrix products with manually calculated expected results are
tested. These include square and non-square matrices, negative values,
and single-element matrices.

### 2. Sequential-versus-parallel comparison

The results produced by `SequentialMultiplier` and `ParallelMultiplier`
are compared using exact matrix equality. Since the project uses integer
matrices, floating-point tolerance is not required.

### 3. Independent oracle

The test suite uses a separate, straightforward multiplication
implementation over `int[][]` arrays to calculate reference results.
This helps detect errors that could otherwise be shared by both project
implementations.

### 4. Special matrices and edge cases

The suite covers:

-   Identity matrices.
-   Zero matrices.
-   `1 × N` and `N × 1` shapes.
-   Odd and non-square dimensions.
-   Tall and wide matrices.
-   Different thread counts and thresholds.
-   Invalid dimensions and null inputs.
-   Invalid constructor arguments.
-   Matrix copying and equality behavior.
-   Integer overflow handling.

### 5. Randomized and repeated tests

The test suite includes 7 randomized configurations, each checking 40
generated matrix shapes, for **280 randomized matrix-product cases**. It
also repeats a parallel multiplication to help detect intermittent
incorrect results and checks reuse of a parallel multiplier across
different matrix shapes.

### Latest Test Run

``` text
Passed: 50
Failed: 0
RESULT: ALL TESTS PASSED
```

The 50 figure is the number of test groups reported by the test runner;
randomized products and repeated operations are performed inside those
groups.

## Benchmarking

`BenchmarkRunner.java` measures sequential and parallel execution times
and writes individual measurements and summary statistics to CSV.

### Benchmark methodology

The current benchmark configuration uses:

-   **Warm-up runs:** 3
-   **Measured runs:** 7
-   **Matrix sizes:** `128 × 128`, `256 × 256`, `512 × 512`, and
    `1024 × 1024`
-   **Default threshold:** 16
-   **Thread counts:** selected dynamically according to the available
    processors, with a maximum of 8 in the current configuration.
-   **Threshold experiment:** `512 × 512` using 8 threads and thresholds
    `1`, `4`, `16`, `64`, `256`, and `512`.
-   **Non-square experiment:** `256 × 128 × 128 × 192`.

Correctness verification is performed outside the timed section. The
benchmark reports median execution times, speedup, efficiency, and
standard deviation.

### Performance metrics

**Speedup**

``` text
Speedup = Sequential Median Time / Parallel Median Time
```

A speedup greater than `1` means the parallel implementation was faster
for that measurement.

**Parallel Efficiency**

``` text
Efficiency = Speedup / Number of Threads
```

Efficiency describes the speedup relative to the number of worker
threads. It can vary with matrix size, task granularity, scheduling
overhead, and system conditions.

**Median**

The median is used as the representative execution time to reduce the
influence of unusually high or low individual measurements.

## Parallel Design

The parallel implementation uses Java's **Fork/Join Framework**.

### Row-block decomposition

Instead of assigning every individual matrix cell to a separate task,
the output matrix is divided into contiguous ranges of rows.

The `MatrixMultiplyTask` recursively divides a row range into smaller
ranges. When the range becomes small enough according to the configured
threshold, the task computes its assigned rows directly.

Conceptually:

``` text
Output Matrix
     |
     v
  Row Range
     |
     v
 Split into smaller row ranges
     |
  +--+--+
  |     |
  v     v
Range 1  Range 2
  |       |
  v       v
Compute  Compute
assigned assigned
rows     rows
```

### Why row-based decomposition?

-   Each task is responsible for a distinct range of output rows.
-   Tasks write to separate output regions, avoiding write-write
    conflicts.
-   The approach supports square and non-square output matrices.
-   Recursive splitting allows the Fork/Join pool to distribute work
    between available workers.

### Threshold and task granularity

The threshold controls when a task stops splitting and starts computing
its assigned rows.

-   A **small threshold** creates more, smaller tasks. This can improve
    work distribution, but excessive task creation adds scheduling
    overhead.
-   A **large threshold** creates fewer, larger tasks. This reduces
    task-management overhead, but may limit available parallelism.
-   The best threshold depends on the matrix dimensions and the machine
    running the benchmark.

The threshold is configurable through the `ParallelMultiplier`
constructor.

## Benchmark Results

The following results were produced on a machine reporting **12
available processors**. The main experiment used a threshold of `16`.

### Main square-matrix experiment

  -----------------------------------------------------------------------
  Matrix Size        Threads     Sequential       Parallel        Speedup
                                Median (ms)    Median (ms) 
  ----------- -------------- -------------- -------------- --------------
  128 × 128                4          1.503          0.789         1.905×

  256 × 256                8         11.176          3.781         2.956×

  512 × 512                8        154.879         38.483         4.025×

  1024 × 1024              4       1781.920        407.258         4.375×
  -----------------------------------------------------------------------

These rows show the best measured configuration among the tested thread
counts for each matrix size. They do not imply that the same thread
count is optimal for every workload or machine.

### Threshold experiment

For a `512 × 512` multiplication using 8 threads:

    Threshold   Parallel Median (ms)      Speedup
  ----------- ---------------------- ------------
            1                 32.564       4.756×
            4                 30.679   **5.048×**
           16                 32.350       4.788×
           64                 34.926       4.435×
          256                 65.185       2.376×
          512                123.253       1.257×

In this experiment, threshold `4` produced the highest measured speedup.
This is an observation for the tested `512 × 512` workload and hardware,
not a universal optimum.

### Non-square experiment

For:

``` text
256 × 128  *  128 × 192
```

    Threads   Sequential Median (ms)   Parallel Median (ms)   Speedup
  --------- ------------------------ ---------------------- ---------
          1                    4.314                  4.613    0.935×
          2                    4.314                  2.543    1.696×
          4                    4.314                  2.564    1.682×
          8                    4.314                  1.433    3.011×

The non-square experiment demonstrates that the implementation supports
compatible rectangular matrices, not only square matrices.

### Interpreting the results

-   Parallel execution is not guaranteed to be faster for every matrix
    size or thread count. For small workloads, parallel scheduling
    overhead can offset the benefit of concurrency.
-   Increasing the thread count does not always improve performance. For
    example, the `1024 × 1024` experiment performed better with 4
    threads than with 8.
-   Benchmark results depend on hardware, JVM behavior, background
    processes, and system load. Re-run the benchmark when evaluating the
    project on another machine.

## CSV Output

The benchmark CSV contains both individual run records (`RUN`) and
aggregated records (`SUMMARY`).

  -----------------------------------------------------------------------
  Column                              Meaning
  ----------------------------------- -----------------------------------
  `Experiment`                        Experiment category: `MAIN`,
                                      `THRESHOLD`, or `NON_SQUARE`.

  `RecordType`                        Individual measurement (`RUN`) or
                                      aggregate (`SUMMARY`).

  `MatrixARows`, `MatrixACols`        Dimensions of matrix A.

  `MatrixBRows`, `MatrixBCols`        Dimensions of matrix B.

  `Threads`                           Number of Fork/Join worker threads
                                      configured for the run.

  `Threshold`                         Row threshold used for task
                                      splitting.

  `AvailableProcessors`               Processor count reported by the
                                      JVM.

  `RunNumber`                         Measurement number; summary records
                                      use `0`.

  `SequentialTimeMs`                  Sequential execution time in
                                      milliseconds.

  `ParallelTimeMs`                    Parallel execution time in
                                      milliseconds.

  `Speedup`                           Sequential time divided by parallel
                                      time.

  `Efficiency`                        Speedup divided by the configured
                                      thread count.

  `SequentialStdDevMs`                Standard deviation of sequential
                                      measurements, populated in summary
                                      records.

  `ParallelStdDevMs`                  Standard deviation of parallel
                                      measurements, populated in summary
                                      records.
  -----------------------------------------------------------------------

The CSV can be opened in spreadsheet software or imported into a
data-analysis and visualization tool.

## Implementation Notes

-   Matrix multiplication requires compatible dimensions:
    `A.columns == B.rows`.
-   The matrix representation uses integer elements.
-   Accumulation uses a wider intermediate type, with checked arithmetic
    and checked conversion to the final integer result.
-   Matrix construction and array conversion use defensive copying to
    prevent accidental sharing of internal matrix data.
-   `ParallelMultiplier` owns a `ForkJoinPool` and supports resource
    cleanup through `AutoCloseable`; use it with try-with-resources when
    appropriate.
-   Benchmark timings are measurements from one environment and should
    not be treated as guaranteed performance on other systems.

------------------------------------------------------------------------

## Project Status

The current repository includes the core matrix implementation,
standalone test suite, benchmark runner, and generated benchmark CSV. A
separate dashboard or presentation may be maintained as part of the
wider team deliverables.
