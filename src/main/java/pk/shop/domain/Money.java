package pk.shop.domain;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

public final class Money {
    private Money() { }
    public static long parse(String value) {
        try {
            long amount = new BigDecimal(value.trim()).movePointRight(2).longValueExact();
            if (amount < 0 || amount > 100_000_000_000L) throw new IllegalArgumentException("Price is outside the supported range.");
            return amount;
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException("Enter a price with up to 2 decimal places.");
        }
    }
    public static String input(long paisa) { return BigDecimal.valueOf(paisa, 2).toPlainString(); }
    public static String format(long paisa) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.US);
        format.setMinimumFractionDigits(2); format.setMaximumFractionDigits(2);
        return "Rs " + format.format(BigDecimal.valueOf(paisa, 2));
    }
}
