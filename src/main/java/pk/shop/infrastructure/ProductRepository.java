package pk.shop.infrastructure;

import pk.shop.domain.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public final class ProductRepository {
    public record Movement(long quantity, String reason, String note, String timestamp) { }
    private final Database database;
    public ProductRepository(Database database) { this.database = database; }
    public List<Product> all() throws SQLException {
        try (var connection = database.open(); var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT p.* FROM products p LEFT JOIN inventory_order q ON q.product_id=p.id ORDER BY q.sequence IS NULL,q.sequence,p.id")) {
            List<Product> products = new ArrayList<>();
            while (rows.next()) products.add(read(rows));
            return List.copyOf(products);
        }
    }
    public long create(ProductDraft draft) throws SQLException {
        try (var connection = database.open()) {
            connection.setAutoCommit(false);
            try (var insert = connection.prepareStatement("""
                INSERT INTO products(name,barcode,category,unit,purchase_price,sale_price,stock_base,minimum_base)
                VALUES(?,?,?,?,?,?,?,?)
                """)) {
                bind(insert, draft);
                insert.setLong(7, draft.openingBase()); insert.setLong(8, draft.minimumBase());
                insert.executeUpdate();
                long id;
                try (var statement = connection.createStatement(); var rows = statement.executeQuery("SELECT last_insert_rowid()")) { rows.next(); id = rows.getLong(1); }
                movement(connection, id, draft.openingBase(), "OPENING", "Opening stock");
                try(var q=connection.prepareStatement("INSERT INTO inventory_order(product_id) VALUES(?)")){q.setLong(1,id);q.executeUpdate();}
                try(var q=connection.prepareStatement("INSERT INTO inventory_events(product_id,operation) VALUES(?,'ENQUEUE')")){q.setLong(1,id);q.executeUpdate();}
                connection.commit();
                return id;
            } catch (SQLException e) { connection.rollback(); throw friendly(e); }
        }
    }
    public int importProducts(List<ProductDraft> drafts) throws SQLException {
        try (var connection = database.open()) {
            connection.setAutoCommit(false);
            try (var insert = connection.prepareStatement("INSERT INTO products(name,barcode,category,unit,purchase_price,sale_price,stock_base,minimum_base) VALUES(?,?,?,?,?,?,?,?)");
                 var qOrder = connection.prepareStatement("INSERT INTO inventory_order(product_id) VALUES(?)");
                 var qEvent = connection.prepareStatement("INSERT INTO inventory_events(product_id,operation) VALUES(?,'ENQUEUE')");
                 var qMove = connection.prepareStatement("INSERT INTO stock_movements(product_id,quantity_base,reason,note) VALUES(?,?,?,?)")) {
                int count = 0;
                for (ProductDraft draft : drafts) {
                    bind(insert, draft);
                    insert.setLong(7, draft.openingBase()); insert.setLong(8, draft.minimumBase());
                    insert.executeUpdate();
                    long id;
                    try (var statement = connection.createStatement(); var rows = statement.executeQuery("SELECT last_insert_rowid()")) { rows.next(); id = rows.getLong(1); }
                    qMove.setLong(1, id); qMove.setLong(2, draft.openingBase()); qMove.setString(3, "OPENING"); qMove.setString(4, "Bulk Import"); qMove.executeUpdate();
                    qOrder.setLong(1, id); qOrder.executeUpdate();
                    qEvent.setLong(1, id); qEvent.executeUpdate();
                    count++;
                }
                connection.commit();
                return count;
            } catch (SQLException e) { connection.rollback(); throw friendly(e); }
        }
    }
    public void update(Product old, ProductDraft draft) throws SQLException {
        if (old.unit() != draft.unit()) throw new IllegalArgumentException("The stock unit cannot be changed after creation.");
        try (var connection = database.open(); var statement = connection.prepareStatement("""
            UPDATE products SET name=?,barcode=?,category=?,unit=?,purchase_price=?,sale_price=?,minimum_base=? WHERE id=?
            """)) {
            bind(statement, draft); statement.setLong(7, draft.minimumBase()); statement.setLong(8, old.id());
            if (statement.executeUpdate() != 1) throw new SQLException("Product no longer exists. Refresh stock.");
        } catch (SQLException e) { throw friendly(e); }
    }
    public void setActive(long id, boolean active) throws SQLException {
        try (var connection = database.open(); var statement = connection.prepareStatement("UPDATE products SET active=? WHERE id=?")) {
            connection.setAutoCommit(false);
            try {
            statement.setBoolean(1, active); statement.setLong(2, id);
            if (statement.executeUpdate() != 1) throw new SQLException("Product no longer exists.");
            try(var q=connection.prepareStatement(active?"INSERT INTO inventory_order(product_id) VALUES(?) ON CONFLICT(product_id) DO NOTHING":"DELETE FROM inventory_order WHERE product_id=?")){q.setLong(1,id);q.executeUpdate();}
            try(var q=connection.prepareStatement("INSERT INTO inventory_events(product_id,operation) VALUES(?,?)")){q.setLong(1,id);q.setString(2,active?"ENQUEUE":"DEACTIVATE");q.executeUpdate();}connection.commit();
            }catch(SQLException e){connection.rollback();throw e;}
        }
    }
    public void dequeue(long expected) throws SQLException {
        try(var c=database.open()){c.setAutoCommit(false);try{
            try(var s=c.createStatement();var r=s.executeQuery("SELECT product_id FROM inventory_order ORDER BY sequence LIMIT 1")){if(!r.next()||r.getLong(1)!=expected)throw new SQLException("The queue front changed. Refresh inventory order.");}
            try(var s=c.prepareStatement("DELETE FROM inventory_order WHERE product_id=?")){s.setLong(1,expected);s.executeUpdate();}
            try(var s=c.prepareStatement("UPDATE products SET active=0 WHERE id=?")){s.setLong(1,expected);s.executeUpdate();}
            try(var s=c.prepareStatement("INSERT INTO inventory_events(product_id,operation) VALUES(?,'DEQUEUE')")){s.setLong(1,expected);s.executeUpdate();}c.commit();
        }catch(SQLException e){c.rollback();throw e;}}
    }
    public void adjust(long id, long counted, String reason) throws SQLException {
        if (counted < 0 || counted > 1_000_000_000L || reason == null || reason.isBlank()) throw new IllegalArgumentException("Enter a counted quantity and adjustment reason.");
        try (var connection = database.open()) {
            connection.setAutoCommit(false);
            try (var select = connection.prepareStatement("SELECT stock_base FROM products WHERE id=? AND active=1");
                 var update = connection.prepareStatement("UPDATE products SET stock_base=? WHERE id=?")) {
                select.setLong(1, id);
                long previous;
                try (var rows = select.executeQuery()) {
                    if (!rows.next()) throw new SQLException("Select an active product.");
                    previous = rows.getLong(1);
                }
                if (previous == counted) throw new IllegalArgumentException("The counted quantity matches current stock.");
                update.setLong(1, counted); update.setLong(2, id); update.executeUpdate();
                movement(connection, id, counted - previous, "ADJUSTMENT", reason.strip());
                connection.commit();
            } catch (SQLException | RuntimeException e) { connection.rollback(); throw e; }
        }
    }
    public List<Movement> movements(long id) throws SQLException {
        try (var connection = database.open(); var select = connection.prepareStatement("SELECT * FROM stock_movements WHERE product_id=? ORDER BY id DESC")) {
            select.setLong(1, id);
            List<Movement> items = new ArrayList<>();
            try (var rows = select.executeQuery()) { while(rows.next()) items.add(new Movement(rows.getLong("quantity_base"), rows.getString("reason"), rows.getString("note"), rows.getString("created_at"))); }
            return List.copyOf(items);
        }
    }
    private void bind(PreparedStatement statement, ProductDraft draft) throws SQLException {
        statement.setString(1, draft.name());
        statement.setString(2, draft.barcode().isBlank() ? null : draft.barcode());
        statement.setString(3, draft.category()); statement.setString(4, draft.unit().name());
        statement.setLong(5, draft.purchasePrice()); statement.setLong(6, draft.salePrice());
    }
    private void movement(Connection connection, long id, long quantity, String reason, String note) throws SQLException {
        try (var statement = connection.prepareStatement("INSERT INTO stock_movements(product_id,quantity_base,reason,note) VALUES(?,?,?,?)")) {
            statement.setLong(1,id); statement.setLong(2,quantity); statement.setString(3,reason); statement.setString(4,note); statement.executeUpdate();
        }
    }
    private SQLException friendly(SQLException error) {
        if (error.getMessage().contains("products.barcode")) return new SQLException("This barcode already belongs to another product.", error);
        return error;
    }
    private Product read(ResultSet row) throws SQLException {
        return new Product(row.getLong("id"), row.getString("name"), row.getString("barcode"), row.getString("category"), Unit.valueOf(row.getString("unit")), row.getLong("purchase_price"), row.getLong("sale_price"), row.getLong("stock_base"), row.getLong("minimum_base"), row.getBoolean("active"));
    }
}
