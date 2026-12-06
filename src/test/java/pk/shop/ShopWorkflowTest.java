package pk.shop;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import pk.shop.application.ShopStore;
import pk.shop.application.ShopStore.*;
import pk.shop.infrastructure.*;
import pk.shop.domain.*;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ShopWorkflowTest {
    @TempDir Path folder;
    Database db; ShopStore store; ProductRepository products;long sugar,eggs,customer,supplier;
    @BeforeEach void setup()throws Exception{
        db=new Database(folder.resolve("shop.db"));db.initialize();store=new ShopStore(db);products=new ProductRepository(db);
        sugar=products.create(new ProductDraft("Sugar","100","Loose",Unit.KILOGRAM,10000,15000,2000,1000));
        eggs=products.create(new ProductDraft("Eggs","101","Food",Unit.PIECE,2000,3000,24,6));
        customer=store.saveParty(null,"CUSTOMER","Ali","923001234567","","YES",true,0,10000,LocalDate.of(2026,9,20));
        supplier=store.saveParty(null,"SUPPLIER","Supplier","","","UNKNOWN",false,0,0,ShopStore.today());
    }
    String token(){return UUID.randomUUID().toString();}
    Party party(long id,String kind)throws Exception{return store.parties(kind).stream().filter(p->p.id()==id).findFirst().orElseThrow();}
    Product product(long id)throws Exception{return products.all().stream().filter(p->p.id()==id).findFirst().orElseThrow();}
    @Test void creditSalePaymentAndReturnKeepAllPanelsConsistent()throws Exception{
        long bill=store.post(token(),"SALE",customer,List.of(new CartItem(sugar,250,15000),new CartItem(eggs,2,3000)),2000,0,0,"","");
        assertEquals(1750,product(sugar).stockBase());assertEquals(22,product(eggs).stockBase());
        assertEquals(17750,party(customer,"CUSTOMER").balance());
        assertEquals(9750,store.documents("SALE").getFirst().total());
        store.payment("payment-once",customer,10000,"CASH","Recovery");store.payment("payment-once",customer,10000,"CASH","Retry");
        assertEquals(7750,party(customer,"CUSTOMER").balance());
        var line=store.lines(bill).stream().filter(l->l.productId()==sugar).findFirst().orElseThrow();
        store.returnItem(token(),bill,line.id(),250,true,"ACCOUNT","Returned bag");
        assertEquals(2000,product(sugar).stockBase());assertEquals(4000,party(customer,"CUSTOMER").balance());
        assertThrows(IllegalArgumentException.class,()->store.returnItem(token(),bill,line.id(),1,true,"CASH","Again"));
        assertEquals(12000,store.report(ShopStore.today(),ShopStore.today()).cash());
    }
    @Test void failedOrRepeatedBillNeverPartiallyPosts()throws Exception{
        assertThrows(IllegalArgumentException.class,()->store.post(token(),"SALE",null,List.of(new CartItem(eggs,2,3000),new CartItem(sugar,9999,15000)),0,0,0,"",""));
        assertEquals(24,product(eggs).stockBase());assertTrue(store.documents("SALE").isEmpty());
        String t=token();long id=store.post(t,"SALE",null,List.of(new CartItem(eggs,2,3000)),6000,0,0,"","");
        assertEquals(id,store.post(t,"SALE",null,List.of(new CartItem(eggs,2,3000)),6000,0,0,"",""));assertEquals(22,product(eggs).stockBase());assertEquals(1,store.documents("SALE").size());
    }
    @Test void purchasesUpdateWeightedCostPayablesAndRejectDuplicateInvoice()throws Exception{
        long id=store.post(token(),"PURCHASE",supplier,List.of(new CartItem(sugar,2000,20000)),10000,0,0,"INV-1","");
        assertEquals(4000,product(sugar).stockBase());assertEquals(15000,product(sugar).purchasePrice());assertEquals(30000,party(supplier,"SUPPLIER").balance());
        assertThrows(IllegalArgumentException.class,()->store.post(token(),"PURCHASE",supplier,List.of(new CartItem(eggs,12,2200)),0,0,0,"INV-1",""));
        assertEquals(24,product(eggs).stockBase());
        store.payment(token(),supplier,5000,"CASH","Bank slip");assertEquals(25000,party(supplier,"SUPPLIER").balance());
        var line=store.lines(id).getFirst();store.returnItem(token(),id,line.id(),500,true,"ACCOUNT","Supplier return");assertEquals(3500,product(sugar).stockBase());assertEquals(15000,party(supplier,"SUPPLIER").balance());
    }
    @Test void discountedReturnCannotRefundMoreThanTheOriginalNetAmount()throws Exception{
        long id=store.post(token(),"SALE",null,List.of(new CartItem(eggs,3,3000)),8000,0,1000,"","");
        var line=store.lines(id).getFirst();for(int i=0;i<3;i++)store.returnItem(token(),id,line.id(),1,true,"CASH","Partial return");
        assertEquals(0,store.report(ShopStore.today(),ShopStore.today()).cash());assertEquals(24,product(eggs).stockBase());
    }
    @Test void cashSessionSeparatesDigitalAndOwnerWithdrawalFromExpenses()throws Exception{
        store.openCash(10000);store.recordCash(token(),"EXPENSE",2000,"CASH","Electricity");store.recordCash(token(),"WITHDRAWAL",1000,"CASH","Owner");store.recordCash(token(),"EXPENSE",3000,"DIGITAL","Internet");
        assertEquals(7000,store.cashSession().expected());assertThrows(IllegalArgumentException.class,()->store.openCash(0));
        var session=store.cashSession();store.closeCash(session.id(),6800,"Short by Rs 2");assertNull(store.cashSession());assertEquals(5000,store.report(ShopStore.today(),ShopStore.today()).expenses());
    }
    @Test void reminderAgingConsentAndMonthlyUniqueness()throws Exception{
        store.prepareReminders(LocalDate.of(2026,10,1));assertTrue(store.reminders().isEmpty());
        store.prepareReminders(LocalDate.of(2026,11,1));store.prepareReminders(LocalDate.of(2026,11,1));assertEquals(1,store.reminders().size());assertEquals("READY",store.reminders().getFirst().status());assertEquals(10000,store.reminders().getFirst().amount());
        store.payment(token(),customer,10000,"CASH","Cleared");assertEquals(0,party(customer,"CUSTOMER").balance());store.prepareReminders(LocalDate.of(2026,12,1));assertEquals(1,store.reminders().size());
    }
    @Test void backupRestorePreservesRecordsAndCreatesSafetyCopy()throws Exception{
        Path backup=store.backup(folder.resolve("backup.db"));products.adjust(eggs,20,"Count");assertEquals(20,product(eggs).stockBase());store.restore(backup);assertEquals(24,product(eggs).stockBase());
        assertTrue(java.nio.file.Files.list(folder).anyMatch(p->p.getFileName().toString().startsWith("before-restore-")));
    }
    @Test void noticesPersistReadStateAndResolveAfterRestock()throws Exception{
        products.adjust(eggs,0,"Empty");var notice=store.notices(false).stream().filter(n->n.issue().equals("stock:"+eggs)).findFirst().orElseThrow();store.markRead(notice.issue());assertTrue(store.notices(false).stream().filter(n->n.issue().equals(notice.issue())).findFirst().orElseThrow().read());
        products.adjust(eggs,24,"Restock");assertTrue(store.notices(false).stream().noneMatch(n->n.issue().equals(notice.issue())));assertTrue(store.notices(true).stream().filter(n->n.issue().equals(notice.issue())).findFirst().orElseThrow().resolved());
    }
    @Test void advancesAndCreditLimitsAreEnforced()throws Exception{
        long p=store.saveParty(null,"CUSTOMER","Advance customer","","","NO",false,5000,0,ShopStore.today());store.payment(token(),p,10000,"CASH","Advance");
        store.post(token(),"SALE",p,List.of(new CartItem(eggs,4,3000)),0,0,0,"","");assertEquals(2000,party(p,"CUSTOMER").balance());
        assertThrows(IllegalArgumentException.class,()->store.post(token(),"SALE",p,List.of(new CartItem(eggs,2,3000)),0,0,0,"",""));
    }
}
