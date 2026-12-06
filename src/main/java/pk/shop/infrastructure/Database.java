package pk.shop.infrastructure;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class Database {
    private final Path path;
    public Database(Path path) { this.path = path.toAbsolutePath(); }
    public Path path() { return path; }
    public Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + path);
        try (var statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
        } catch (SQLException e) { connection.close(); throw e; }
        return connection;
    }
    public void initialize() throws Exception {
        Files.createDirectories(path.getParent());
        try (var connection = open(); var statement = connection.createStatement()) {
            var version = statement.executeQuery("PRAGMA user_version");
            version.next();
            int schema = version.getInt(1);
            version.close();
            if (schema > 4) throw new SQLException("This database needs a newer application version.");
            if (schema == 4) return;
            if (schema == 3) { ShopSchema.queue(connection); return; }
            if (schema == 2) { ShopSchema.features(connection); return; }
            if (schema == 1) { ShopSchema.upgrade(connection); return; }
            connection.setAutoCommit(false);
            try {
                statement.executeUpdate("""
                    CREATE TABLE products (
                      id INTEGER PRIMARY KEY AUTOINCREMENT,
                      name TEXT NOT NULL CHECK(length(trim(name)) BETWEEN 1 AND 120),
                      barcode TEXT UNIQUE,
                      category TEXT NOT NULL,
                      unit TEXT NOT NULL CHECK(unit IN ('PIECE','KILOGRAM')),
                      purchase_price INTEGER NOT NULL CHECK(purchase_price >= 0),
                      sale_price INTEGER NOT NULL CHECK(sale_price >= 0),
                      stock_base INTEGER NOT NULL CHECK(stock_base >= 0),
                      minimum_base INTEGER NOT NULL CHECK(minimum_base >= 0),
                      active INTEGER NOT NULL DEFAULT 1 CHECK(active IN (0,1)),
                      created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
                statement.executeUpdate("""
                    CREATE TABLE stock_movements (
                      id INTEGER PRIMARY KEY AUTOINCREMENT,
                      product_id INTEGER NOT NULL REFERENCES products(id),
                      quantity_base INTEGER NOT NULL,
                      reason TEXT NOT NULL CHECK(reason IN ('OPENING','ADJUSTMENT')),
                      note TEXT NOT NULL,
                      created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
                statement.executeUpdate("CREATE INDEX stock_product ON stock_movements(product_id, id)");
                statement.execute("PRAGMA user_version = 1");
                connection.commit();
                connection.setAutoCommit(true);
                ShopSchema.upgrade(connection);
            } catch (SQLException e) { connection.rollback(); throw e; }
        }
    }
}
