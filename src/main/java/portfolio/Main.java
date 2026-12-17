package portfolio;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Map;

public class Main {
    private static final String ROW = "%-10s %15s %15s %17s%n";

    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("Usage: java -jar portfolio-tracker.jar <trades.csv>");
            System.exit(2);
        }
        try {
            print(Portfolio.load(Path.of(args[0])));
        } catch (TradeException e) {
            fail(e.getMessage());
        } catch (NoSuchFileException e) {
            fail("file not found: " + args[0]);
        } catch (IOException e) {
            fail("cannot read " + args[0] + " (" + e + ")");
        }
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
