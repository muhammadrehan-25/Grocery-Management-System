package pk.shop.domain;

import java.math.BigDecimal;

public enum Unit {
    PIECE("Piece", "pc", 1), KILOGRAM("Kilogram", "kg", 1000);
    private final String label;
    private final String symbol;
    private final int factor;
    Unit(String label, String symbol, int factor) { this.label = label; this.symbol = symbol; this.factor = factor; }
    public String symbol() { return symbol; }
    public long toBase(String quantity) {
        try {
            long result = new BigDecimal(quantity.trim()).multiply(BigDecimal.valueOf(factor)).longValueExact();
            if (result < 0 || result > 1_000_000_000L) throw new IllegalArgumentException("Quantity is outside the supported range.");
            return result;
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException(this == PIECE ? "Enter a whole number of pieces." : "Enter kilograms with up to 3 decimal places.");
        }
    }
    public String amount(long base) { return BigDecimal.valueOf(base).divide(BigDecimal.valueOf(factor)).stripTrailingZeros().toPlainString(); }
    @Override public String toString() { return label; }
}
