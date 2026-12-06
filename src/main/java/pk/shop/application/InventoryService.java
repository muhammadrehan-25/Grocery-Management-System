package pk.shop.application;

import pk.shop.domain.*;
import pk.shop.infrastructure.*;
import java.sql.SQLException;
import java.util.List;

/** Accessed only by the single inventory executor. Durable data is rehydrated in FIFO creation order. */
public final class InventoryService {
    private final ProductRepository repository;
    private InventoryQueue<Product> inventory = new InventoryQueue<>();
    public InventoryService(ProductRepository repository) { this.repository = repository; }
    public List<Product> refresh() throws SQLException {
        InventoryQueue<Product> next = new InventoryQueue<>();
        List<Product> products=repository.all();
        for (Product product : products) if(product.active()) next.enqueue(product);
        inventory = next;
        return products;
    }
    public List<Product> create(ProductDraft draft) throws SQLException {
        repository.create(draft);
        return refresh();
    }
    public List<Product> importProducts(List<ProductDraft> drafts) throws SQLException {
        repository.importProducts(drafts);
        return refresh();
    }
    public List<Product> update(long id, ProductDraft draft) throws SQLException {
        Product product = repository.all().stream().filter(item -> item.id()==id).findFirst().orElseThrow(() -> new IllegalArgumentException("Product not found. Refresh stock."));
        repository.update(product, draft);
        return refresh();
    }
    public List<Product> setActive(long id, boolean active) throws SQLException { repository.setActive(id, active); return refresh(); }
    public List<Product> adjust(long id, long quantity, String reason) throws SQLException { repository.adjust(id, quantity, reason); return refresh(); }
    public List<ProductRepository.Movement> movements(long id) throws SQLException { return repository.movements(id); }
    public List<Product> dequeue()throws SQLException{Product front=inventory.peek();repository.dequeue(front.id());inventory.dequeue();return refresh();}
}
