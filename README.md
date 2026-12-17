# Portfolio Tracker

A command-line tool that reads trades from a CSV file and reports, for each symbol,
the shares remaining, their cost basis, and total realized profit using FIFO.

## Build and run

Requires Java 21 and Maven.

```sh
mvn clean verify
java -jar target/portfolio-tracker.jar examples/trades.csv
```

## Input

```csv
date,symbol,side,quantity,price
2025-01-06,DEMO,BUY,10,100
```

- The header row is required. Dates use `YYYY-MM-DD`, and `side` is `BUY` or `SELL`.
- Rows are processed in file order; they are not sorted by date.
- Symbols are case-insensitive. Fractional quantities are allowed.
- Quoted CSV fields and thousands separators are not supported.

Fees are assumed to be zero. Calculations are exact; money is rounded to two
decimal places only when printed.

An invalid row, or a sale that exceeds the available shares, stops the run with an
error naming the line, and no report is printed.
