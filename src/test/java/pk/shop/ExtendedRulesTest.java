package pk.shop;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import pk.shop.application.*;
import pk.shop.application.ShopStore.*;
import pk.shop.infrastructure.*;
import pk.shop.domain.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ExtendedRulesTest {
    @TempDir Path folder;
    Database db;ShopStore store;ProductRepository products;long product,supplier;
    @BeforeEach void setup()throws Exception{db=new Database(folder.resolve("shop.db"));db.initialize();store=new ShopStore(db);products=new ProductRepository(db);product=products.create(new ProductDraft("Milk","","Food",Unit.PIECE,10000,15000,0,2));supplier=store.saveParty(null,"SUPPLIER","Vendor","","","UNKNOWN",false,0,0,ShopStore.today());}
    @Test void expiryIsTrackedConsumedAndReturnedWithoutLosingBatchHistory()throws Exception{
        store.post("purchase","PURCHASE",supplier,List.of(new CartItem(product,5,10000,"Batch 1",ShopStore.today().plusDays(3))),0,0,0,"","");assertEquals(5,store.batches().getFirst().remaining());
        long sale=store.post("sale","SALE",null,List.of(new CartItem(product,2,15000)),30000,0,0,"","");assertEquals(3,store.batches().getFirst().remaining());
        store.returnItem("return",sale,store.lines(sale).getFirst().id(),1,true,"CASH","Returned");assertEquals(4,store.batches().getFirst().remaining());assertEquals(4,products.all().getFirst().stockBase());
        assertTrue(store.notices(false).stream().anyMatch(n->n.category().equals("EXPIRY")));
        try(var c=db.open();var s=c.createStatement()){s.executeUpdate("UPDATE batches SET expiry='2020-01-01'");}
        assertThrows(IllegalArgumentException.class,()->store.post("expired-sale","SALE",null,List.of(new CartItem(product,1,15000)),15000,0,0,"",""));
        store.adjustStock(product,0,"Remove expired stock");assertEquals(0,store.batches().getFirst().remaining());
    }
    @Test void discountedPurchaseCostAndPackConversionAreStoredExactly()throws Exception{
        store.post("purchase","PURCHASE",supplier,List.of(new CartItem(product,10,10000)),90000,0,10000,"","");assertEquals(9000,products.all().getFirst().purchasePrice());
        store.savePack(product,"Carton",12);assertEquals(12,store.packs().getFirst().baseQuantity());
    }
    @Test void queueDequeueAndReactivationPreserveHistoryAndPersistRearOrder()throws Exception{
        long second=products.create(new ProductDraft("Eggs","","Food",Unit.PIECE,100,200,12,0));InventoryService inventory=new InventoryService(products);inventory.refresh();inventory.dequeue();assertFalse(products.all().stream().filter(p->p.id()==product).findFirst().orElseThrow().active());
        inventory.setActive(product,true);assertEquals(second,products.all().getFirst().id());assertEquals(product,products.all().getLast().id());
        InventoryService restarted=new InventoryService(products);restarted.refresh();restarted.dequeue();assertFalse(products.all().stream().filter(p->p.id()==second).findFirst().orElseThrow().active());assertEquals(1,products.movements(second).size());
    }
    @Test void paidDebtsCancelPreviouslyPreparedMessagesBeforeOpening()throws Exception{
        long customer=store.saveParty(null,"CUSTOMER","Customer","923001234567","","YES",true,0,10000,LocalDate.of(2026,9,1));store.prepareReminders(LocalDate.of(2026,11,1));long id=store.reminders().getFirst().id();store.payment("clear",customer,10000,"CASH","");assertEquals("CANCELLED",store.reminders().getFirst().status());assertThrows(IllegalArgumentException.class,()->store.reminder(id));
    }
    @Test void restoreRejectsAnUnrelatedDatabaseWithoutTouchingShopData()throws Exception{
        Path fake=folder.resolve("unrelated.db");try(var c=java.sql.DriverManager.getConnection("jdbc:sqlite:"+fake);var s=c.createStatement()){s.execute("PRAGMA user_version=4");}
        assertThrows(IllegalArgumentException.class,()->store.restore(fake));assertEquals(1,products.all().size());
    }
    @Test void providerJsonRoundTripsEscapesAndRejectsMalformedResponses(){
        var data=Map.of("text","Quoted \"item\"\nnew line\\path","items",List.of(1,true,"چینی"));String encoded=Json.encode(data);Map<?,?> decoded=(Map<?,?>)Json.parse(encoded);assertEquals(data.get("text"),decoded.get("text"));assertThrows(IllegalArgumentException.class,()->Json.parse("{\"bad\": [1,}"));assertThrows(IllegalArgumentException.class,()->Json.parse("{} trailing"));
    }
    @Test void backgroundPreparationMakesConsistentDailyBackup()throws Exception{
        JobRunner.maintenance(store);Path backup=folder.resolve("backups/shop-"+ShopStore.today()+".db");assertTrue(Files.exists(backup));JobRunner.maintenance(store);assertTrue(Files.size(backup)>0);
    }
}
