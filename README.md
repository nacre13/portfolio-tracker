# Portfolio Tracker

A command-line tool that reports, for each symbol, the shares remaining, their cost
basis, and total realized profit using FIFO. It can read a CSV file directly or keep
trades in a persistent SQLite ledger.

## Build and run

Requires Java 21 and Maven.

```sh
mvn clean verify
```

Report directly from a CSV file, without storing anything:

```sh
java -jar target/portfolio-tracker.jar examples/trades.csv
```

Import trades into a ledger, then report from it:

```sh
java -jar target/portfolio-tracker.jar import examples/ledger-trades.csv --db portfolio.db
java -jar target/portfolio-tracker.jar report --db portfolio.db
```

`--db <path>` is optional and defaults to `portfolio.db` in the current directory.
`import` creates the database if needed. Git ignores `*.db` files.

## CSV input

```csv
date,symbol,side,quantity,price
2025-01-06,DEMO,BUY,10,100
```

- The header row is required. Dates use `YYYY-MM-DD`, and `side` is `BUY` or `SELL`.
- Without a ledger, rows are processed in file order; they are not sorted by date.
- Symbols are case-insensitive. Fractional quantities are allowed.
- Quoted CSV fields and thousands separators are not supported.

Fees are assumed to be zero. Calculations are exact; money is rounded to two
decimal places only when printed.

An invalid row, or a sale that exceeds the available shares, stops the run with an
error, and no report is printed.

## Ledger imports

Ledger files have an extra first column, `trade_id`, which must stay the same for a
trade every time it is exported:

```csv
trade_id,date,symbol,side,quantity,price
T1,2025-01-06,DEMO,BUY,10,100
```

- Each file is imported in one transaction: either every new trade is stored or none is.
- A trade ID that is already stored with the same details is skipped, so importing a
  file again is safe. `10` and `10.0` count as the same number.
- A trade ID with different details, an invalid row, or trades that would result in
  overselling reject the whole file.
- Trades are replayed by date. Trades on the same day keep the order in which they were
  first imported, so list a day's buys before the sales that depend on them.
