<div align="center">

# DataPulse

### Parallel dataset processing and statistical analysis

An interactive Java desktop application for exploring statistical analysis,
multithreading, synchronization, and distributed worker processes.

[![Java 17+](https://img.shields.io/badge/Java-17%2B-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/)
[![JavaFX 21](https://img.shields.io/badge/JavaFX-21-2E7D32?logo=java&logoColor=white)](https://openjfx.io/)
[![Maven](https://img.shields.io/badge/build-Maven-C71A36?logo=apachemaven&logoColor=white)](https://maven.apache.org/)
[![Course project](https://img.shields.io/badge/project-Parallel%20%26%20Distributed%20Computing-526D82)](https://github.com/MuhammadAsad29)

[Features](#features) · [Getting started](#getting-started) · [How it works](#how-it-works) · [Project structure](#project-structure) · [Author](#author)

</div>

---

## Overview

DataPulse makes it easy to compare sequential and parallel data processing. Import a dataset or generate synthetic data, choose numerical columns, and explore statistical results alongside thread activity and measured run times.

The project is built as a course demonstration of parallel and distributed computing concepts. It uses no database; imported data is processed in memory.

## Features

| Area | What you can do |
| --- | --- |
| Dashboard | View available logical processors and CPU-related information |
| Dataset import | Load CSV, Excel `.xlsx` or `.xls`; preview data and select numerical columns |
| Statistical analysis | Calculate count, excluded values, sum, mean, median, minimum, maximum, range, variance, and standard deviation |
| Sequential vs. parallel | Compare sequential processing with column-wise and row-wise worker modes |
| Worker monitor | Observe worker names, activity, thread states, and liveness |
| Thread priorities | Demonstrate Java thread priorities as scheduling hints |
| Distributed memory | Send data to worker JVMs over localhost sockets and merge their partial results |
| Arrays and thread demos | Explore parallel array operations and concurrent task output |
| Synthetic datasets | Generate data for experiments with 1,000 to 10,000,000 rows |

Empty and non-numeric cells are excluded from calculations and counted in the results. A column is offered as numerical when at least 80% of its non-empty cells contain valid numbers. The original imported data is not modified.

## Technology

- Java 17+ language target
- JavaFX 21.0.2
- Apache Maven
- Apache POI for Excel files
- Apache Commons CSV for CSV files
- Java executors and localhost TCP sockets for parallel and distributed processing

## Getting started

### Prerequisites

- JDK 17 or newer (`java -version` and `javac -version`)
- Apache Maven 3.8 or newer (`mvn -v`)
- Internet access for Maven to download dependencies on the first build

### Clone the repository

After the repository is published on GitHub:

```powershell
git clone https://github.com/MuhammadAsad29/DataPulse.git
cd DataPulse
```

### Build and launch the desktop app

Open a terminal in the project directory (the directory containing `pom.xml`) and run:

```powershell
mvn clean compile
mvn javafx:run
```

The JavaFX Maven plugin configures the JavaFX runtime for the application. No manual JavaFX module-path setup is needed.

### Run the console self-test

```powershell
mvn -q exec:java "-Dexec.mainClass=com.datapulse.utils.SelfTest"
```

The self-test compares sequential, column-wise, row-wise, and distributed results. It starts local worker processes on ports `5001` and `5002`, then stops the workers when finished. Successful comparisons print `matches sequential: true`; the final line should be `ALL CHECKS PASSED`.

### Try the sample dataset

Open the **Dataset Import** tab and choose [`sample-data/sample.csv`](sample-data/sample.csv). It includes missing and non-numeric cells to demonstrate preview, numerical-column detection, and excluded-value reporting.

CSV files should have a header row. Excel imports read the first sheet and evaluate formulas.

## How it works

### Processing modes

- **Sequential:** processes selected columns on one thread.
- **Column-wise:** assigns each selected column to a worker task.
- **Row-wise:** splits each selected column into row ranges and computes partial results concurrently.
- **Distributed:** sends partitions over TCP sockets to worker JVMs on `127.0.0.1:5001` and `127.0.0.1:5002`; the master merges their partial results.

### Statistics and synchronization

All modes share the same statistics kernel. Running statistics use Welford's method, and partial statistics are combined with Chan's merge formula. Sorted partial values are merged to calculate the exact median.

Parallel workers read shared column data without modifying it. Result collection, progress tracking, and worker monitoring use synchronization to protect shared state.

Timings are measured when you run the application; results depend on your machine, dataset size, and worker count. Small datasets may run faster sequentially because parallel work has overhead.

## Distributed command-line demo

The command-line master can load a CSV or Excel file, select a zero-based column index, and start missing workers automatically. For example, to process column `1` from the sample CSV:

```powershell
mvn -q exec:java "-Dexec.mainClass=com.datapulse.distributed.MasterCli" "-Dexec.args=sample-data/sample.csv 1"
```

Without arguments, `MasterCli` uses a synthetic one-million-value column. The master shuts down the workers when it finishes.

## Build a Windows app image

With a full JDK that includes `jpackage`, build the application and its dependency JARs, then create an app image:

```powershell
mvn clean package
jpackage --type app-image --name DataPulse --input target\libs --main-jar datapulse-1.0.0.jar --main-class com.datapulse.Launcher --dest dist
```

The application image is created under `dist\DataPulse` and includes a Java runtime. Creating a Windows installer instead of an app image requires WiX Toolset. A plain project JAR is not standalone: it requires Java and the dependency JARs.

## Project structure

```text
src/main/java/com/datapulse/
|-- Main.java                 JavaFX application entry point
|-- Launcher.java             Plain entry point for packaging
|-- model/                    Dataset and statistics models
|-- service/                  Dataset loading and statistics kernel
|-- parallel/                 Sequential, threaded, monitor, and demo modules
|-- distributed/              Worker protocol, server, and master
|-- ui/                       JavaFX tabs and shared UI state
`-- utils/                    Result comparison and console self-test

src/main/resources/css/       Application styles
sample-data/                  Example dataset
pom.xml                       Maven configuration
```

## Author

Created by [Muhammad Asad](https://github.com/MuhammadAsad29).

## License

DataPulse is available under the [MIT License](LICENSE), which permits reuse, modification, and redistribution subject to its notice and warranty terms.

---

<div align="center">

Built to make parallel and distributed computing concepts visible, measurable, and hands-on.

</div>
