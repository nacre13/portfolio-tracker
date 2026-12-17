package portfolio;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;

/** Open FIFO lots and realized profit for one symbol. */
class Position {
    private record Lot(BigDecimal quantity, BigDecimal price) {}

    private final Deque<Lot> lots = new ArrayDeque<>();
    private BigDecimal realizedProfit = BigDecimal.ZERO;

    void apply(Trade trade) {
        switch (trade.side()) {
            case BUY -> lots.addLast(new Lot(trade.quantity(), trade.price()));
            case SELL -> sell(trade);
        }
    }

    private void sell(Trade trade) {
        BigDecimal available = shares();
        if (trade.quantity().compareTo(available) > 0) {
            throw new TradeException("cannot sell %s shares of %s: only %s available".formatted(
                    trade.quantity().toPlainString(), trade.symbol(), available.toPlainString()));
        }
        BigDecimal unsold = trade.quantity();
        while (unsold.signum() > 0) {
            Lot lot = lots.removeFirst();
            BigDecimal sold = unsold.min(lot.quantity());
            realizedProfit = realizedProfit.add(sold.multiply(trade.price().subtract(lot.price())));
            unsold = unsold.subtract(sold);
            BigDecimal left = lot.quantity().subtract(sold);
            if (left.signum() > 0) {
                lots.addFirst(new Lot(left, lot.price()));
            }
        }
    }

    BigDecimal shares() {
        return lots.stream().map(Lot::quantity).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    BigDecimal costBasis() {
        return lots.stream().map(lot -> lot.quantity().multiply(lot.price()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    BigDecimal realizedProfit() {
        return realizedProfit;
    }
}
