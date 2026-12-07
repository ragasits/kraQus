# kraQus

kraQus is a Quarkus-based Java application for importing Kraken market trades, generating 30-minute candles, calculating technical indicators, producing learning datasets, running WEKA trade-signal models, and simulating/backtesting trading strategy profit.

## Stack

- Java 21
- Maven Wrapper
- Quarkus 3.38.x
- MongoDB
- PrimeFaces / JSF
- MicroProfile REST Client
- Quarkus Scheduler
- WEKA 3.8.6

## Main Features

- Import trade data from the Kraken public `Trades` REST API.
- Store trades, candles, learning signals, model metadata, and profit simulations in MongoDB.
- Generate 30-minute candle data from imported trades.
- Calculate technical indicators, including:
  - Moving averages
  - RSI
  - MACD
  - Bollinger Bands
  - CCI
  - ATR (14), calculated separately from the trend indicators
- Export candle/indicator data for machine-learning workflows.
- Load local WEKA `.model` files and run predictions.
- Save generated buy/sell/none learning signals.
- Pair buy/sell signals and calculate strategy profit/backtest results.
- Provide PrimeFaces web pages for managing candles, exports, learning signals, models, and profit calculations.
- Support JVM and native Quarkus builds.

## Project Structure

```text
src/main/java/rgt/kraqus/
├── calc/      Candle DTO/service and technical indicator calculations
├── export/    Export services for training and prediction datasets
├── get/       Kraken REST client and trade ingestion
├── learn/     Learned/generated trade signals and buy/sell pairing
├── model/     Model metadata and WEKA model loading/prediction
├── prod/      Scheduled production workflow
├── profit/    Profit/backtest calculation and persistence
├── web/       PrimeFaces backing beans
├── MyCommon.java
├── MyConfig.java
└── MyException.java

src/main/resources/
├── application.properties
└── META-INF/resources/    XHTML pages and static web assets

src/main/docker/           Quarkus JVM/native Dockerfiles
model/                     Local WEKA .model files
dump/ and dump_*.tar.bz2   Local MongoDB dump artifacts
```

## Prerequisites

- Java 21 or later
- MongoDB running locally or reachable from the application
- Internet access for Kraken API ingestion, if importing fresh trade data
- Local WEKA model files under the configured `kraqus.model.dir`, if running model prediction

The project includes the Maven Wrapper, so a global Maven installation is not required.

## Configuration

Main configuration is in:

```text
src/main/resources/application.properties
```

Important properties:

```properties
kraqus.runProduction = true
kraqus.model.dir = /home/rgt/0dev/jakarta.ee/kraQus/model
kraqus.model.name = 202508
cron.expr=0 0/30 * * * ?
quarkus.rest-client.kraken-api.url=https://api.kraken.com/0/public
quarkus.mongodb.connection-string = mongodb://localhost:27017
```

Notes:

- The MongoDB database name is currently hard-coded as `kraqus` in `MyConfig`.
- `MyConfig` initializes collections and indexes for `tradepair`, `candle`, `learn`, `profit`, `model`, and `learnPair`.
- `kraqus.runProduction` controls the scheduled production workflow. Be careful when setting it to `true`, because scheduled ingestion and prediction can run automatically.
- `cron.expr` controls the schedule for `ProdService.startWork()`; the current default runs every 30 minutes.
- `kraqus.model.dir` and `kraqus.model.name` select local WEKA model files such as `model/202508.model`.

## Running in Development Mode

Start MongoDB, then run:

```bash
./mvnw quarkus:dev
```

Useful URLs:

- Application: <http://localhost:8080/>
- Quarkus Dev UI: <http://localhost:8080/q/dev/>

## Packaging and Running

Build the JVM application:

```bash
./mvnw package
```

Run the packaged application:

```bash
java -jar target/quarkus-app/quarkus-run.jar
```

Build a native executable:

```bash
./mvnw package -Dnative
```

## MongoDB Dumps

The repository contains helper scripts for local MongoDB backups:

```bash
./dump.sh
./restore.sh
```

`dump.sh` runs:

```bash
mongodump --db kraqus --gzip
```

`restore.sh` runs:

```bash
mongorestore --db kraqus --gzip --drop ./dump/kraqus
```

> **Warning:** `restore.sh` uses `--drop`, so it deletes existing data in the target database before restoring.

Large dump archives such as `dump_*.tar.bz2` and files under `dump/` should be treated as local data artifacts, not source code.

## WEKA Models

Local model files are stored in the `model/` directory and loaded by `ModelService` using:

```text
${kraqus.model.dir}/${modelName}.model
```

Model metadata is stored in MongoDB in the `model` collection. Prediction output is stored as learning signals in the `learn` collection.

## Verification

Compile/package the project with:

```bash
./mvnw package
```

For a quick compile/package check without running tests:

```bash
./mvnw package -DskipTests
```

Tests are currently minimal/absent under `src/test/java`. Runtime verification may require MongoDB, Kraken API access, scheduler behavior, and local WEKA model files.

## Safety Notes

- Do not commit local secrets such as `.github.token`.
- Avoid committing generated `target/` files, MongoDB dumps, large local model artifacts, or local PDFs.
- Be careful with destructive operations such as MongoDB restore/drop, collection cleanup, index/schema changes, and model deletion.

## License

See [`LICENSE.txt`](LICENSE.txt).
