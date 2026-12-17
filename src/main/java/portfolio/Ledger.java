package portfolio;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** A persistent trade ledger stored in a SQLite database. */
class Ledger {
    record ImportResult(int imported, int skipped) {}

    private record StoredTrade(String tradeId, Trade trade) {}

    // Quantities and prices are TEXT because SQLite has no exact decimal type.
    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS trades (
                insertion_order INTEGER PRIMARY KEY,
                trade_id TEXT NOT NULL UNIQUE,
                date TEXT NOT NULL,
                symbol TEXT NOT NULL,
                side TEXT NOT NULL,
                quantity TEXT NOT NULL,
                price TEXT NOT NULL
            )""";

    private final Path database;

    Ledger(Path database) {
        this.database = database;
    }

    /** Imports every new trade in the file, or none of them if anything is wrong. */
    ImportResult importCsv(Path csv) throws IOException, SQLException {
        List<TradeCsv.Row> rows = TradeCsv.readWithTradeIds(csv);
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);
            try {
                try (Statement statement = connection.createStatement()) {
                    statement.execute(CREATE_TABLE);
                }
                int imported = 0;
                for (TradeCsv.Row row : rows) {
                    if (insertIfNew(connection, row)) {
                        imported++;
                    }
                }
                replay(connection);
                connection.commit();
                return new ImportResult(imported, rows.size() - imported);
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    /** Returns positions from all stored trades, sorted by symbol. */
    Map<String, Position> positions() throws SQLException {
        // Connecting would create a missing file, hiding a mistyped path.
        if (!Files.isRegularFile(database)) {
            throw new TradeException("database not found: " + database + " (import a CSV first)");
        }
        try (Connection connection = connect()) {
            return replay(connection);
        }
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + database.toAbsolutePath());
    }

    /** Returns false if an identical trade is already stored under the same ID. */
    private static boolean insertIfNew(Connection connection, TradeCsv.Row row) throws SQLException {
        Trade trade = row.trade();
        try (PreparedStatement select = connection.prepareStatement(
                "SELECT * FROM trades WHERE trade_id = ?")) {
            select.setString(1, row.tradeId());
            try (ResultSet result = select.executeQuery()) {
                if (result.next()) {
                    Trade stored = readTrade(result);
                    if (stored.equals(trade)) {
                        return false;
                    }
                    throw TradeException.atLine(row.lineNumber(),
                            "trade ID '%s' already exists with different details (existing: %s; new: %s)"
                                    .formatted(row.tradeId(), stored.describe(), trade.describe()));
                }
            }
        }
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO trades (trade_id, date, symbol, side, quantity, price) VALUES (?, ?, ?, ?, ?, ?)")) {
            insert.setString(1, row.tradeId());
            insert.setString(2, trade.date().toString());
            insert.setString(3, trade.symbol());
            insert.setString(4, trade.side().name());
            insert.setString(5, trade.quantity().toPlainString());
            insert.setString(6, trade.price().toPlainString());
            insert.executeUpdate();
        }
        return true;
    }

    /** Applies stored trades by date, then insertion order. */
    private static Map<String, Position> replay(Connection connection) throws SQLException {
        List<StoredTrade> trades = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("SELECT * FROM trades ORDER BY insertion_order")) {
            while (result.next()) {
                trades.add(new StoredTrade(result.getString("trade_id"), readTrade(result)));
            }
        }
        // List.sort is stable, so same-day trades keep their insertion order.
        trades.sort(Comparator.comparing(stored -> stored.trade().date()));

        Portfolio portfolio = new Portfolio();
        for (StoredTrade stored : trades) {
            try {
                portfolio.apply(stored.trade());
            } catch (TradeException e) {
                throw new TradeException("Trade '%s' on %s: %s".formatted(
                        stored.tradeId(), stored.trade().date(), e.getMessage()));
            }
        }
        return portfolio.positions();
    }

    private static Trade readTrade(ResultSet result) throws SQLException {
        return new Trade(
                LocalDate.parse(result.getString("date")),
                result.getString("symbol"),
                Trade.Side.valueOf(result.getString("side")),
                new BigDecimal(result.getString("quantity")),
                new BigDecimal(result.getString("price")));
    }
}
