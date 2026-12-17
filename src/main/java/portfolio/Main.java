package portfolio;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Map;

public class Main {
    private static final String ROW = "%-10s %15s %15s %17s%n";

    private static final String DEFAULT_DATABASE = "portfolio.db";
    private static final String USAGE = """
            Usage:
              java -jar portfolio-tracker.jar <trades.csv>
              java -jar portfolio-tracker.jar import <csv> [--db <path>]
              java -jar portfolio-tracker.jar report [--db <path>]

            The database path defaults to %s in the current directory.
            """.formatted(DEFAULT_DATABASE);

    public static void main(String[] args) {
        try {
            run(args);
        } catch (TradeException e) {
            fail(e.getMessage());
        } catch (NoSuchFileException e) {
            fail("file not found: " + e.getFile());
        } catch (IOException e) {
            fail("cannot read CSV file (" + e + ")");
        } catch (SQLException e) {
            fail("database error: " + e.getMessage());
        }
    }

    private static void run(String[] args) throws IOException, SQLException {
        String command = args.length == 0 ? "" : args[0];
        switch (command) {
            case "import" -> {
                if (args.length < 2 || args[1].startsWith("--")) {
                    usage();
                }
                Path database = databasePath(args, 2);
                Ledger.ImportResult result = new Ledger(database).importCsv(Path.of(args[1]));
                System.out.printf("Imported %d new trade(s) into %s; skipped %d already stored.%n",
                        result.imported(), database, result.skipped());
            }
            case "report" -> print(new Ledger(databasePath(args, 1)).positions());
            default -> {
                if (args.length != 1 || command.startsWith("--")) {
                    usage();
                }
                print(Portfolio.load(Path.of(command)));
            }
        }
    }

    /** Parses the optional "--db path" that must make up the rest of the arguments. */
    private static Path databasePath(String[] args, int start) {
        if (args.length == start) {
            return Path.of(DEFAULT_DATABASE);
        }
        if (args.length != start + 2 || !args[start].equals("--db")) {
            usage();
        }
        return Path.of(args[start + 1]);
    }

    private static void usage() {
        System.err.print(USAGE);
        System.exit(2);
    }

    private static void print(Map<String, Position> positions) {
        System.out.printf(ROW, "Symbol", "Shares", "Cost basis", "Realized profit");
        positions.forEach((symbol, position) -> System.out.printf(ROW, symbol,
                plain(position.shares()), money(position.costBasis()), money(position.realizedProfit())));
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private static String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static void fail(String message) {
        System.err.println("Error: " + message);
        System.exit(1);
    }
}
