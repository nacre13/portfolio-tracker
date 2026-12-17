package portfolio;

/** A problem with the input that should be reported to the user. */
class TradeException extends RuntimeException {
    TradeException(String message) {
        super(message);
    }
}
