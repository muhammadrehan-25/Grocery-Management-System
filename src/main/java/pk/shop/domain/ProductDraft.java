package pk.shop.domain;

public record ProductDraft(String name, String barcode, String category, Unit unit,
                           long purchasePrice, long salePrice, long openingBase, long minimumBase) {
    public ProductDraft {
        name = name == null ? "" : name.strip();
        barcode = barcode == null ? "" : barcode.strip();
        category = category == null ? "" : category.strip();
        if (name.isEmpty() || name.length() > 120) throw new IllegalArgumentException("Enter a product name of up to 120 characters.");
        if (barcode.length() > 64 || category.length() > 80) throw new IllegalArgumentException("Barcode or category is too long.");
        if (unit == null) throw new IllegalArgumentException("Select a stock unit.");
        if (purchasePrice < 0 || salePrice < 0 || purchasePrice > 100_000_000_000L || salePrice > 100_000_000_000L)
            throw new IllegalArgumentException("Price is outside the supported range.");
        if (openingBase < 0 || minimumBase < 0 || openingBase > 1_000_000_000L || minimumBase > 1_000_000_000L)
            throw new IllegalArgumentException("Quantity is outside the supported range.");
    }
}
