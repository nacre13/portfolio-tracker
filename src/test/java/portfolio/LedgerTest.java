package portfolio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LedgerTest {
    private static final Path EXAMPLE = Path.of("examples/ledger-trades.csv");

    @TempDir
    Path tempDir;

    private Ledger ledger;

    @BeforeEach
    void createLedger() {
        ledger = new Ledger(tempDir.resolve("test.db"));
    }

    @Test
    void importingSameFileTwiceStoresTradesOnce() throws Exception {
        assertEquals(new Ledger.ImportResult(3, 0), ledger.importCsv(EXAMPLE));
        assertEquals(new Ledger.ImportResult(0, 3), ledger.importCsv(EXAMPLE));

        assertPosition("DEMO", "3", "360.00", "560.00");
    }

    @Test
    void conflictingIdRollsBackNewTradesBeforeIt() throws Exception {
        ledger.importCsv(EXAMPLE);
        Path conflicting = csv("""
                T4,2025-01-09,OTHER,BUY,1,50
                T1,2025-01-06,DEMO,BUY,10,101
                """);

        TradeException error = assertThrows(TradeException.class, () -> ledger.importCsv(conflicting));

        assertEquals("Line 3: trade ID 'T1' already exists with different details "
                + "(existing: 2025-01-06 DEMO BUY 10 @ 100; new: 2025-01-06 DEMO BUY 10 @ 101)",
                error.getMessage());
        assertEquals(Set.of("DEMO"), ledger.positions().keySet());
        assertPosition("DEMO", "3", "360.00", "560.00");
    }

    @Test
    void invalidRowRollsBackNewTradesBeforeIt() throws Exception {
        ledger.importCsv(EXAMPLE);
        Path invalid = csv("""
                T4,2025-01-09,OTHER,BUY,1,50
                T5,2025-01-09,OTHER,HOLD,1,50
                """);

        assertThrows(TradeException.class, () -> ledger.importCsv(invalid));

        assertEquals(Set.of("DEMO"), ledger.positions().keySet());
    }

    @Test
    void oversellingRollsBackImport() throws Exception {
        ledger.importCsv(EXAMPLE);
        Path oversell = csv("""
                T4,2025-01-09,OTHER,BUY,1,50
                T5,2025-01-09,DEMO,SELL,4,150
                """);

        TradeException error = assertThrows(TradeException.class, () -> ledger.importCsv(oversell));

        assertEquals("Trade 'T5' on 2025-01-09: cannot sell 4 shares of DEMO: only 3 available",
                error.getMessage());
        assertEquals(Set.of("DEMO"), ledger.positions().keySet());
        assertPosition("DEMO", "3", "360.00", "560.00");
    }

    @Test
    void replaysByDateThenInsertionOrder() throws Exception {
        // The sale is inserted first, and the same-day buys are not in trade ID order.
        ledger.importCsv(csv("""
                A,2025-01-08,DEMO,SELL,10,150
                C,2025-01-06,DEMO,BUY,10,100
                B,2025-01-06,DEMO,BUY,10,120
                """));

        assertPosition("DEMO", "10", "1200", "500");
    }

    private Path csv(String rows) throws IOException {
        return Files.writeString(tempDir.resolve("trades.csv"),
                "trade_id,date,symbol,side,quantity,price\n" + rows);
    }

    private void assertPosition(String symbol, String shares, String costBasis, String profit)
            throws Exception {
        Position position = ledger.positions().get(symbol);
        assertAmount(shares, position.shares());
        assertAmount(costBasis, position.costBasis());
        assertAmount(profit, position.realizedProfit());
    }

    private static void assertAmount(String expected, BigDecimal actual) {
        // compareTo ignores scale, so 360 and 360.00 are equal.
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "expected " + expected + " but was " + actual);
    }
}
