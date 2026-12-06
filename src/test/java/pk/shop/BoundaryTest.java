package pk.shop;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.*;
import org.junit.jupiter.api.io.TempDir;
import pk.shop.infrastructure.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class BoundaryTest {
    @TempDir Path folder;
    @Test @EnabledOnOs(OS.WINDOWS) void apiKeyUsesWindowsProtectionInsteadOfPlaintext()throws Exception{
        Credentials credentials=new Credentials(folder);credentials.save("ai","synthetic-key-for-test");assertTrue(credentials.has("ai"));assertEquals("synthetic-key-for-test",credentials.read("ai"));assertFalse(Files.readString(folder.resolve("credentials/ai.key")).contains("synthetic-key-for-test"));
    }
    @Test void assistanceWithoutAKeyOrHttpsDoesNotMakeANetworkRequest(){
        AiClient client=new AiClient();assertThrows(IllegalArgumentException.class,()->client.ask("https://invalid.example","model","","","Question",null));assertThrows(IllegalArgumentException.class,()->client.ask("http://invalid.example","model","synthetic","","Question",null));
    }
    @Test void ownerPinIsSaltedAndRejectsIncorrectValues()throws Exception{String first=OwnerAccess.hash("123456"),second=OwnerAccess.hash("123456");assertNotEquals(first,second);assertTrue(OwnerAccess.verify("123456",first));assertFalse(OwnerAccess.verify("123457",first));assertThrows(IllegalArgumentException.class,()->OwnerAccess.hash("123"));}
    @Test void legacyVersionOneDatabaseMigratesWithoutLosingProducts()throws Exception{
        Path file=folder.resolve("legacy.db");try(var c=java.sql.DriverManager.getConnection("jdbc:sqlite:"+file);var s=c.createStatement()){
            s.execute("CREATE TABLE products(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT,barcode TEXT UNIQUE,category TEXT,unit TEXT,purchase_price INTEGER,sale_price INTEGER,stock_base INTEGER,minimum_base INTEGER,active INTEGER,created_at TEXT)");
            s.execute("INSERT INTO products VALUES(1,'Legacy product',NULL,'','PIECE',100,200,12,2,1,CURRENT_TIMESTAMP)");s.execute("CREATE TABLE stock_movements(id INTEGER PRIMARY KEY AUTOINCREMENT,product_id INTEGER,quantity_base INTEGER,reason TEXT,note TEXT,created_at TEXT)");s.execute("INSERT INTO stock_movements VALUES(1,1,12,'OPENING','Initial',CURRENT_TIMESTAMP)");s.execute("PRAGMA user_version=1");
        }
        Database database=new Database(file);database.initialize();assertEquals("Legacy product",new ProductRepository(database).all().getFirst().name());try(var c=database.open();var s=c.createStatement();var r=s.executeQuery("SELECT product_id FROM inventory_order")){assertTrue(r.next());assertEquals(1,r.getLong(1));}
    }
}
