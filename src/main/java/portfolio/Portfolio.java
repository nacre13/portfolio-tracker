package portfolio;

import java.io.BufferedReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** Reads trades from a CSV file and applies them in file order. */
class Portfolio {
    private static final String HEADER = "date,symbol,side,quantity,price";
    private static final Pattern NUMBER = Pattern.compile("\\d+(\\.\\d+)?|\\.\\d+");

    private Portfolio() {}

    /** Returns the resulting positions, sorted by symbol. */
    static Map<String, Position> load(Path csv) throws IOException {
        Map<String, Position> positions = new TreeMap<>();
        try (BufferedReader reader = Files.newBufferedReader(csv)) {
            String header = reader.readLine();
            // Spreadsheet exports often start with a byte order mark.
            if (header == null || !header.replace("\uFEFF", "").strip().equalsIgnoreCase(HEADER)) {
                throw new TradeException("Line 1: expected header " + HEADER);
            }
            int lineNumber = 1;
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) {
                    continue;
                }
                try {
                    Trade trade = parse(line);
                    positions.computeIfAbsent(trade.symbol(), s -> new Position()).apply(trade);
                } catch (TradeException e) {
                    throw new TradeException("Line " + lineNumber + ": " + e.getMessage());
                }
            }
        }
        return positions;
    }

    private static Trade parse(String line) {
        String[] fields = line.split(",", -1);
        if (fields.length != 5) {
            throw new TradeException("expected 5 columns but found " + fields.length);
        }
        String symbol = fields[1].strip().toUpperCase(Locale.ROOT);
        if (symbol.isEmpty()) {
            throw new TradeException("symbol is missing");
        }
        BigDecimal quantity = parseNumber("quantity", fields[3].strip());
        if (quantity.signum() == 0) {
            throw new TradeException("quantity must be greater than zero");
        }
        return new Trade(parseDate(fields[0].strip()), symbol, parseSide(fields[2].strip()),
                quantity, parseNumber("price", fields[4].strip()));
    }

    private static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new TradeException("invalid date '" + value + "' (expected YYYY-MM-DD)");
        }
    }

    private static Trade.Side parseSide(String value) {
        return switch (value.toUpperCase(Locale.ROOT)) {
            case "BUY" -> Trade.Side.BUY;
            case "SELL" -> Trade.Side.SELL;
            default -> throw new TradeException("invalid side '" + value + "' (expected BUY or SELL)");
        };
    }

    private static BigDecimal parseNumber(String column, String value) {
        if (!NUMBER.matcher(value).matches()) {
            throw new TradeException("invalid " + column + " '" + value
                    + "' (expected a non-negative number such as 10 or 2.5)");
        }
        return new BigDecimal(value);
    }
}
