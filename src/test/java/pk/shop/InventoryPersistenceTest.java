package pk.shop;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pk.shop.application.InventoryService;
import pk.shop.domain.*;
import pk.shop.infrastructure.*;
import java.nio.file.Path;
import java.sql.SQLException;
import static org.junit.jupiter.api.Assertions.*;

class InventoryPersistenceTest {
    @TempDir Path directory;
    Database database;
    ProductRepository repository;
    InventoryService service;
    @BeforeEach void setup() throws Exception {
        database=new Database(directory.resolve("test.db")); database.initialize();
        repository=new ProductRepository(database);service=new InventoryService(repository);service.refresh();
    }
    ProductDraft sugar(String barcode,long opening) { return new ProductDraft("Sugar",barcode,"Loose goods",Unit.KILOGRAM,12000,14000,opening,5000); }

    @Test void persistsInventoryOrderAndOpeningMovementsAcrossRestart() throws Exception {
        var first=service.create(sugar("100",20000)).getFirst();
        service.create(new ProductDraft("Eggs","101","Dairy",Unit.PIECE,2500,3000,60,12));
        InventoryService restarted=new InventoryService(new ProductRepository(database));
        var products=restarted.refresh();
        assertEquals("Sugar",products.getFirst().name()); assertEquals("Eggs",products.get(1).name());
        assertEquals(20000,products.getFirst().stockBase());
        assertEquals(20000,repository.movements(first.id()).getFirst().quantity());
        database.initialize(); assertEquals(2,repository.all().size());
    }
    @Test void duplicateBarcodeDoesNotPartiallySave() throws Exception {
        service.create(sugar("ABC",2000));
        SQLException error=assertThrows(SQLException.class,() -> service.create(sugar("ABC",3000)));
        assertTrue(error.getMessage().contains("barcode")); assertEquals(1,repository.all().size());
        try(var connection=database.open();var statement=connection.createStatement();var rows=statement.executeQuery("SELECT COUNT(*) FROM stock_movements")) {
            rows.next(); assertEquals(1,rows.getInt(1));
        }
    }
    @Test void multipleProductsCanHaveNoBarcode() throws Exception {
        service.create(sugar("",100));service.create(sugar(" ",200));assertEquals(2,repository.all().size());
    }
    @Test void editsCannotRewriteStockOrChangeUnit() throws Exception {
        var product=service.create(sugar("100",2000)).getFirst();
        var edited=service.update(product.id(),new ProductDraft("White sugar","100","Loose goods",Unit.KILOGRAM,12500,15000,999999,3000)).getFirst();
        assertEquals(2000,edited.stockBase()); assertEquals(15000,edited.salePrice());assertEquals(1,repository.movements(product.id()).size());
        assertThrows(IllegalArgumentException.class,() -> service.update(product.id(),new ProductDraft("White sugar","100","",Unit.PIECE,0,0,0,0)));
    }
    @Test void adjustmentsReconcileAndRequireReason() throws Exception {
        var product=service.create(sugar("100",2000)).getFirst();
        service.adjust(product.id(),1750,"Physical count");
        var movements=repository.movements(product.id());
        assertEquals(-250,movements.getFirst().quantity());
        assertEquals(1750,movements.stream().mapToLong(ProductRepository.Movement::quantity).sum());
        assertThrows(IllegalArgumentException.class,() -> service.adjust(product.id(),1000," "));
        assertEquals(1750,repository.all().getFirst().stockBase());
    }
    @Test void deactivationRetainsOrderAndHistoryAndPreventsAdjustments() throws Exception {
        var product=service.create(sugar("100",2000)).getFirst();
        var inactive=service.setActive(product.id(),false).getFirst();
        assertFalse(inactive.active());assertEquals(2000,inactive.stockBase());assertEquals(1,repository.movements(product.id()).size());
        assertThrows(SQLException.class,() -> service.adjust(product.id(),0,"Count"));
        assertTrue(service.setActive(product.id(),true).getFirst().active());
    }
    @Test void foreignKeysAreEnabledOnEveryConnection() throws Exception {
        try(var connection=database.open();var statement=connection.createStatement()) {
            assertThrows(SQLException.class,() -> statement.executeUpdate("INSERT INTO stock_movements(product_id,quantity_base,reason,note) VALUES(999,1,'OPENING','Invalid')"));
        }
    }
}
