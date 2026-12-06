package pk.shop.infrastructure;

import java.sql.Connection;
import java.sql.SQLException;

final class ShopSchema {
    private ShopSchema() { }
    static void upgrade(Connection c) throws SQLException {
        c.setAutoCommit(false);
        try(var s=c.createStatement()) {
            s.executeUpdate("ALTER TABLE stock_movements RENAME TO stock_movements_v1");
            s.executeUpdate("CREATE TABLE stock_movements(id INTEGER PRIMARY KEY AUTOINCREMENT, product_id INTEGER NOT NULL REFERENCES products(id), quantity_base INTEGER NOT NULL, reason TEXT NOT NULL, note TEXT NOT NULL, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            s.executeUpdate("INSERT INTO stock_movements SELECT * FROM stock_movements_v1");
            s.executeUpdate("DROP TABLE stock_movements_v1");
            s.executeUpdate("CREATE INDEX stock_product ON stock_movements(product_id,id)");
            s.executeUpdate("""
                CREATE TABLE parties(id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL CHECK(kind IN ('CUSTOMER','SUPPLIER')),
                name TEXT NOT NULL, phone TEXT NOT NULL DEFAULT '', address TEXT NOT NULL DEFAULT '', whatsapp TEXT NOT NULL DEFAULT 'UNKNOWN',
                reminders INTEGER NOT NULL DEFAULT 0, credit_limit INTEGER NOT NULL DEFAULT 0, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)
                """);
            s.executeUpdate("""
                CREATE TABLE documents(id INTEGER PRIMARY KEY AUTOINCREMENT, token TEXT NOT NULL UNIQUE, kind TEXT NOT NULL CHECK(kind IN ('SALE','PURCHASE','SALE_RETURN','PURCHASE_RETURN')),
                party_id INTEGER REFERENCES parties(id), reference_id INTEGER REFERENCES documents(id), invoice_ref TEXT NOT NULL DEFAULT '',
                business_date TEXT NOT NULL, total INTEGER NOT NULL CHECK(total>=0), discount INTEGER NOT NULL DEFAULT 0,
                cash INTEGER NOT NULL DEFAULT 0 CHECK(cash>=0), digital INTEGER NOT NULL DEFAULT 0 CHECK(digital>=0), note TEXT NOT NULL DEFAULT '',created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)
                """);
            s.executeUpdate("""
                CREATE TABLE document_lines(id INTEGER PRIMARY KEY AUTOINCREMENT,document_id INTEGER NOT NULL REFERENCES documents(id),
                product_id INTEGER NOT NULL REFERENCES products(id),name TEXT NOT NULL,unit TEXT NOT NULL,quantity INTEGER NOT NULL CHECK(quantity>0),
                rate INTEGER NOT NULL CHECK(rate>=0),cost INTEGER NOT NULL CHECK(cost>=0),amount INTEGER NOT NULL CHECK(amount>=0),
                original_line INTEGER REFERENCES document_lines(id),saleable INTEGER NOT NULL DEFAULT 1)
                """);
            s.executeUpdate("CREATE TABLE ledger(id INTEGER PRIMARY KEY AUTOINCREMENT,party_id INTEGER NOT NULL REFERENCES parties(id),document_id INTEGER REFERENCES documents(id),token TEXT UNIQUE,business_date TEXT NOT NULL,description TEXT NOT NULL,delta INTEGER NOT NULL,created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            s.executeUpdate("CREATE TABLE open_items(id INTEGER PRIMARY KEY AUTOINCREMENT,party_id INTEGER NOT NULL REFERENCES parties(id),document_id INTEGER UNIQUE REFERENCES documents(id),business_date TEXT NOT NULL,remaining INTEGER NOT NULL CHECK(remaining>=0))");
            s.executeUpdate("CREATE TABLE cash_entries(id INTEGER PRIMARY KEY AUTOINCREMENT,business_date TEXT NOT NULL,description TEXT NOT NULL,category TEXT NOT NULL,method TEXT NOT NULL CHECK(method IN ('CASH','DIGITAL')),amount INTEGER NOT NULL,document_id INTEGER REFERENCES documents(id),token TEXT UNIQUE)");
            s.executeUpdate("CREATE TABLE cash_sessions(id INTEGER PRIMARY KEY AUTOINCREMENT,opened_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,start_entry INTEGER NOT NULL,opening INTEGER NOT NULL,closed_at TEXT,expected INTEGER,actual INTEGER,note TEXT NOT NULL DEFAULT '')");
            s.executeUpdate("CREATE UNIQUE INDEX single_open_session ON cash_sessions((1)) WHERE closed_at IS NULL");
            s.executeUpdate("CREATE TABLE settings(key TEXT PRIMARY KEY,value TEXT NOT NULL)");
            s.executeUpdate("CREATE TABLE drafts(key TEXT PRIMARY KEY,value TEXT NOT NULL,updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            s.executeUpdate("CREATE TABLE notices(issue TEXT PRIMARY KEY,category TEXT NOT NULL,title TEXT NOT NULL,detail TEXT NOT NULL,read INTEGER NOT NULL DEFAULT 0,resolved INTEGER NOT NULL DEFAULT 0,updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            s.executeUpdate("CREATE TABLE reminder_jobs(id INTEGER PRIMARY KEY AUTOINCREMENT,party_id INTEGER NOT NULL REFERENCES parties(id),period TEXT NOT NULL,amount INTEGER NOT NULL,channel TEXT NOT NULL,status TEXT NOT NULL,message TEXT NOT NULL,created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,UNIQUE(party_id,period))");
            s.executeUpdate("CREATE INDEX ledger_party ON ledger(party_id,id)");
            s.executeUpdate("CREATE INDEX open_party ON open_items(party_id,business_date,id)");
            s.executeUpdate("CREATE INDEX document_date ON documents(business_date,kind)");
            s.executeUpdate("PRAGMA user_version=2"); c.commit();
        } catch(SQLException e) {c.rollback();throw e;} finally {c.setAutoCommit(true);}
        features(c);
    }
    static void features(Connection c)throws SQLException{
        c.setAutoCommit(false);try(var s=c.createStatement()){
            s.executeUpdate("CREATE TABLE product_packs(product_id INTEGER PRIMARY KEY REFERENCES products(id),label TEXT NOT NULL,base_quantity INTEGER NOT NULL CHECK(base_quantity>0))");
            s.executeUpdate("CREATE TABLE batches(id INTEGER PRIMARY KEY AUTOINCREMENT,product_id INTEGER NOT NULL REFERENCES products(id),purchase_line INTEGER REFERENCES document_lines(id),label TEXT NOT NULL,expiry TEXT,remaining INTEGER NOT NULL CHECK(remaining>=0))");
            s.executeUpdate("CREATE TABLE batch_moves(id INTEGER PRIMARY KEY AUTOINCREMENT,batch_id INTEGER NOT NULL REFERENCES batches(id),line_id INTEGER REFERENCES document_lines(id),delta INTEGER NOT NULL)");
            s.executeUpdate("PRAGMA user_version=3");c.commit();
        }catch(SQLException e){c.rollback();throw e;}finally{c.setAutoCommit(true);}
        queue(c);
    }
    static void queue(Connection c)throws SQLException{
        c.setAutoCommit(false);try(var s=c.createStatement()){
            s.executeUpdate("CREATE TABLE inventory_order(sequence INTEGER PRIMARY KEY AUTOINCREMENT,product_id INTEGER NOT NULL UNIQUE REFERENCES products(id))");
            s.executeUpdate("INSERT INTO inventory_order(product_id) SELECT id FROM products WHERE active=1 ORDER BY id");
            s.executeUpdate("CREATE TABLE inventory_events(id INTEGER PRIMARY KEY AUTOINCREMENT,product_id INTEGER NOT NULL REFERENCES products(id),operation TEXT NOT NULL,created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            s.executeUpdate("PRAGMA user_version=4");c.commit();
        }catch(SQLException e){c.rollback();throw e;}finally{c.setAutoCommit(true);}
    }
}
