# Background (written by human)

The goal of this repo is to show how off heap memory can be used in a practical / fictional data analytic scenario using synthetic data.

Warning:

- The entire code base has been vibe-coded by only using AI prompts and its results weren't verified; 
- The goal here is not performance, but to generate simple code that can be used to educate learners on how to use off heap memory in java, using native JDK capabilities, for simple use cases.

## References

- [JEP 454](https://openjdk.org/jeps/454)
- [The one billion row challenge](https://github.com/gunnarmorling/1brc)

## Results

On a mac-mini M4 / 16 gb / external usb 3.0 storage, the timing to aggregate 1B rows bin file was:

```
--- Timing ---
Scan:  548,230 ms  (parallel, chunked)
Total: 548,390 ms
```

# Java Off-Heap Data Analytics

A CLI-only application that demonstrates **Java 22+ Foreign Function & Memory (FFM) API** for processing large datasets in off-heap memory. It generates synthetic UK temperature data (hierarchy: Country → State → County → City), writes it to a binary file in a heap-safe, chunked way, then in a second run loads that file into off-heap memory and aggregates by **Avg**, **Min**, and **Max** at each level—with **no external dependencies** beyond `java.base`.

- **Generate mode**: Writes rows to a local binary file one chunk at a time using a confined arena per chunk so heap stays bounded (e.g. 512 MB) even for 1 billion rows.
- **Aggregate mode**: **Memory-maps** the file into one off-heap `MemorySegment` (`FileChannel.map` with FFM `Arena`), then exposes it as a **stream of 1 GiB (row-aligned) chunks**. Chunks are processed in **parallel** (Stream API): each chunk is aggregated into a thread-local partial, then all partials are merged into off-heap `LevelStats`. No `ByteBuffer` conversion; the mapped segment is sliced into chunks only.

## Architecture

```mermaid
flowchart LR
  subgraph run1 [Run 1: Generate]
    C1[CLI generate]
    G[DataGenerator]
    F1[Binary file]
    C1 --> G
    G -->|chunk write| F1
  end
  subgraph run2 [Run 2: Aggregate]
    C2[CLI aggregate]
    L[FileLoader]
    A[Aggregator]
    R[ReportPrinter]
    F2[Binary file]
    C2 --> L
    F2 --> L
    L -->|load full segment| A
    A -->|parallel merge| R
  end
```

## Requirements

- **Java 25** (or 22+ for FFM API)

## Build and unit test

```bash
./gradlew build
```

> This will create the required binaries under `build`.

## Run instructions

### 1. Generate (write synthetic data to a binary file)

Data is written in chunks so only one off-heap segment is in memory at a time. Use a bounded heap (e.g. `-Xmx512m`) for large row counts.

```bash
java -jar build/libs/java-off-heap-data-analytics.jar generate --output data.bin --rows 1000000000 --chunk-rows 2000000
```

**Optional arguments:**

| Argument        | Description                          | Default   |
|----------------|--------------------------------------|-----------|
| `--output`     | Output binary file path (required)   | —         |
| `--rows`       | Total number of rows to generate     | 10_000_000|
| `--chunk-rows` | Rows per chunk (~48 MB per 2M rows)  | 2000000 |
| `--seed`       | Random seed for reproducibility      | (random)  |
| `--cities`     | Number of cities in hierarchy        | 5_000     |
| `--counties`   | Number of counties                   | 50        |

**Example (small run):**

```bash
java -jar build/libs/java-off-heap-data-analytics.jar generate --output data.bin --rows 1000000 --chunk-rows 200000 --cities 100 --counties 10
```

### 2. Aggregate (memory-mapped file, 1 GiB chunks, parallel)

**Memory-maps** the file into one off-heap `MemorySegment` (`FileChannel.map` + FFM `Arena`), then processes it as a **stream of 1 GiB (row-aligned) chunks** in parallel. Each chunk is aggregated into a partial and merged into off-heap `LevelStats`. No `ByteBuffer` conversion. Use the same `--cities` and `--counties` as in generate if you changed them.

```bash
java -jar build/libs/java-off-heap-data-analytics.jar aggregate --file data.bin
```

**Required arguments:**

| Argument | Description                                   |
|----------|-----------------------------------------------|
| `--file` | Path to the binary file produced by generate |

**Optional arguments:**

| Argument                   | Description                       | Default |
|----------------------------|-----------------------------------|--------|
| `--cities`                 | Number of cities (match generate) | 5000   |
| `--counties`               | Number of counties (match generate) | 50   |
| `--max-cities-per-county`  | Limit city lines in report (0 = all) | 0    |

**Example (after generating a smaller file):**

```bash
java -jar build/libs/java-off-heap-data-analytics.jar generate --output data.bin --rows 1000000 --cities 100 --counties 10
java -jar build/libs/java-off-heap-data-analytics.jar aggregate --file data.bin --cities 100 --counties 10
```

## Running with a specific heap size

By default you can run with something like `-Xmx512m`. To override (e.g. for very large generates):

```bash
java -Xmx1g -jar build/libs/java-off-heap-data-analytics.jar generate --output data.bin --rows 10000000
```

## Binary file format

Raw row bytes only: each row is 24 bytes (countryId, stateId, countyId, cityId as `int`, temperature as `double`). No file header; pass `--rows`, `--cities`, and `--counties` to aggregate if they differ from defaults.

### Data hierarchy (logical model)

Conceptually, the data looks like this:

```text
UK
└─ State (4 fixed IDs)
   ├─ 0: England
   ├─ 1: Scotland
   ├─ 2: Wales
   └─ 3: Northern Ireland
      └─ County (0 .. numCounties-1)
         └─ City (0 .. numCities-1)
```

Each row is:

```text
countryId (int)  // always 0 = UK
stateId   (int)  // 0..3 as above
countyId  (int)  // 0..numCounties-1
cityId    (int)  // 0..numCities-1
temp      (double)
```

## License

See repository for license information.
