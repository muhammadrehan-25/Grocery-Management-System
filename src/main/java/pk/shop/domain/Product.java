package pk.shop.domain;

public record Product(long id, String name, String barcode, String category, Unit unit,
                      long purchasePrice, long salePrice, long stockBase, long minimumBase, boolean active) {
    public String stockText() { return unit.amount(stockBase) + " " + unit.symbol(); }
    public String minimumText() { return unit.amount(minimumBase) + " " + unit.symbol(); }
    public String status() {
        if (!active) return "Inactive";
        if (stockBase == 0) return "Out of stock";
        return stockBase <= minimumBase ? "Low stock" : "In stock";
    }
}
