package portfolio;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** FIFO positions by symbol, built by applying trades in order. */
class Portfolio {
    private final Map<String, Position> positions = new TreeMap<>();

    void apply(Trade trade) {
        positions.computeIfAbsent(trade.symbol(), s -> new Position()).apply(trade);
    }

    /** Returns the current positions, sorted by symbol. */
    Map<String, Position> positions() {
        return Collections.unmodifiableMap(positions);
    }

    /** Applies the trades in a CSV file in file order and returns the resulting positions. */
    static Map<String, Position> load(Path csv) throws IOException {
        Portfolio portfolio = new Portfolio();
        for (TradeCsv.Row row : TradeCsv.read(csv)) {
            try {
                portfolio.apply(row.trade());
            } catch (TradeException e) {
                throw TradeException.atLine(row.lineNumber(), e.getMessage());
            }
        }
        return portfolio.positions();
    }
}
