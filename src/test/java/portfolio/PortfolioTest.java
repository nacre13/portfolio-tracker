package portfolio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PortfolioTest {
    @TempDir
    Path tempDir;

    @Test
    void calculatesExampleUsingFifo() throws IOException {
        Map<String, Position> positions = Portfolio.load(Path.of("examples/trades.csv"));

        assertEquals(Set.of("DEMO"), positions.keySet());
        Position demo = positions.get("DEMO");
        assertAmount("3", demo.shares());
        assertAmount("360.00", demo.costBasis());
        assertAmount("560.00", demo.realizedProfit());
    }

    @Test
    void rejectsSaleExceedingAvailableShares() {
        assertError("Line 3: cannot sell 11 shares of DEMO: only 10 available",
                "2025-01-06,DEMO,BUY,10,100\n2025-01-07,DEMO,SELL,11,150\n");
    }

    @Test
    void rejectsInvalidRow() {
        assertError("Line 2: invalid quantity 'ten' (expected a non-negative number such as 10 or 2.5)",
                "2025-01-06,DEMO,BUY,ten,100\n");
    }

    private void assertError(String expected, String rows) {
        Path csv = tempDir.resolve("trades.csv");
        TradeException error = assertThrows(TradeException.class, () -> {
            Files.writeString(csv, "date,symbol,side,quantity,price\n" + rows);
            Portfolio.load(csv);
        });
        assertEquals(expected, error.getMessage());
    }

    private static void assertAmount(String expected, BigDecimal actual) {
        // compareTo ignores scale, so 360 and 360.00 are equal.
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "expected " + expected + " but was " + actual);
    }
}
