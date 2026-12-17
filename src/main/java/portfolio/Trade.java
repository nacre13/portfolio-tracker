package portfolio;

import java.math.BigDecimal;
import java.time.LocalDate;

record Trade(LocalDate date, String symbol, Side side, BigDecimal quantity, BigDecimal price) {
    enum Side { BUY, SELL }
}
