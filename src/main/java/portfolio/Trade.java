package portfolio;

import java.math.BigDecimal;
import java.time.LocalDate;

record Trade(LocalDate date, String symbol, Side side, BigDecimal quantity, BigDecimal price) {
    enum Side { BUY, SELL }

    Trade {
        // Canonical scale, so trades written as 10 and 10.0 are equal.
        quantity = quantity.stripTrailingZeros();
        price = price.stripTrailingZeros();
    }

    String describe() {
        return "%s %s %s %s @ %s".formatted(
                date, symbol, side, quantity.toPlainString(), price.toPlainString());
    }
}
