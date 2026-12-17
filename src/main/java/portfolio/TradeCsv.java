package portfolio;

import java.io.BufferedReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Reads and validates trade CSV files. */
class TradeCsv {
    /** One data row; tradeId is null for files without a trade_id column. */
    record Row(int lineNumber, String tradeId, Trade trade) {}

    private static final String HEADER = "date,symbol,side,quantity,price";
    private static final String LEDGER_HEADER = "trade_id," + HEADER;
    private static final Pattern NUMBER = Pattern.compile("\\d+(\\.\\d+)?|\\.\\d+");

    private TradeCsv() {}

    static List<Row> read(Path csv) throws IOException {
        return read(csv, HEADER);
    }

    static List<Row> readWithTradeIds(Path csv) throws IOException {
        return read(csv, LEDGER_HEADER);
    }

    private static List<Row> read(Path csv, String expectedHeader) throws IOException {
        List<Row> rows = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(csv)) {
            String header = reader.readLine();
            // Spreadsheet exports often start with a byte order mark.
            if (header == null || !header.replace("\uFEFF", "").strip().equalsIgnoreCase(expectedHeader)) {
                throw TradeException.atLine(1, "expected header " + expectedHeader);
            }
            int lineNumber = 1;
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) {
                    continue;
                }
                try {
                    rows.add(parse(lineNumber, line, expectedHeader.equals(LEDGER_HEADER)));
                } catch (TradeException e) {
                    throw TradeException.atLine(lineNumber, e.getMessage());
                }
            }
        }
        return rows;
    }

    private static Row parse(int lineNumber, String line, boolean hasTradeId) {
        String[] fields = line.split(",", -1);
        int first = hasTradeId ? 1 : 0;
        if (fields.length != first + 5) {
            throw new TradeException("expected " + (first + 5) + " columns but found " + fields.length);
        }
        String tradeId = hasTradeId ? fields[0].strip() : null;
        if (hasTradeId && tradeId.isEmpty()) {
            throw new TradeException("trade_id is missing");
        }
        String symbol = fields[first + 1].strip().toUpperCase(Locale.ROOT);
        if (symbol.isEmpty()) {
            throw new TradeException("symbol is missing");
        }
        BigDecimal quantity = parseNumber("quantity", fields[first + 3].strip());
        if (quantity.signum() == 0) {
            throw new TradeException("quantity must be greater than zero");
        }
        return new Row(lineNumber, tradeId, new Trade(
                parseDate(fields[first].strip()), symbol, parseSide(fields[first + 2].strip()),
                quantity, parseNumber("price", fields[first + 4].strip())));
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
