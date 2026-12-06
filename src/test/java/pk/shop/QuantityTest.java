package pk.shop;

import org.junit.jupiter.api.Test;
import pk.shop.domain.*;
import static org.junit.jupiter.api.Assertions.*;

class QuantityTest {
    @Test void gramsRemainExactAcrossConversion() {
        assertEquals(250,Unit.KILOGRAM.toBase("0.250"));
        assertEquals(1750,Unit.KILOGRAM.toBase("2")-Unit.KILOGRAM.toBase("0.25"));
        assertEquals("1.75",Unit.KILOGRAM.amount(1750));
        assertThrows(IllegalArgumentException.class,() -> Unit.KILOGRAM.toBase("0.0001"));
    }
    @Test void piecesMustBeWholeAndNonnegative() {
        assertEquals(12,Unit.PIECE.toBase("12"));
        assertThrows(IllegalArgumentException.class,() -> Unit.PIECE.toBase("1.5"));
        assertThrows(IllegalArgumentException.class,() -> Unit.PIECE.toBase("-1"));
        assertThrows(IllegalArgumentException.class,() -> Unit.PIECE.toBase("NaN"));
    }
    @Test void pricePrecisionIsNotSilentlyRounded() {
        assertEquals(1025,Money.parse("10.25")); assertEquals("10.25",Money.input(1025));
        assertThrows(IllegalArgumentException.class,() -> Money.parse("10.251"));
        assertThrows(IllegalArgumentException.class,() -> Money.parse("-0.01"));
        assertThrows(IllegalArgumentException.class,() -> Money.parse("1e30"));
    }
}
