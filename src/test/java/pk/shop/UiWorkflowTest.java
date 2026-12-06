package pk.shop;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import pk.shop.application.ShopStore;
import pk.shop.domain.*;
import pk.shop.infrastructure.*;
import pk.shop.presentation.StockController;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named="shop.uiTests",matches="true")
class UiWorkflowTest {
    @TempDir Path folder;
    static <T>T fx(Callable<T> work)throws Exception{FutureTask<T> task=new FutureTask<>(work);Platform.runLater(task);return task.get(15,TimeUnit.SECONDS);}
    static void await(BooleanSupplier condition)throws Exception{long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(15);while(!condition.getAsBoolean()){if(System.nanoTime()>deadline)fail("Timed out waiting for the UI workflow.");Thread.sleep(70);}}
    Stage stage;Parent root;StockController controller;ShopStore store;
    @BeforeAll static void toolkit()throws Exception{CountDownLatch started=new CountDownLatch(1);Platform.startup(()->{Platform.setImplicitExit(false);started.countDown();});assertTrue(started.await(15,TimeUnit.SECONDS));}
    @AfterAll static void stopToolkit(){Platform.exit();}
    boolean has(String selector){try{return fx(()->{root.applyCss();root.layout();return root.lookup(selector)!=null;});}catch(Exception e){throw new RuntimeException(e);}}
    boolean ready(){try{return fx(()->!root.lookup("#workspace").isDisabled());}catch(Exception e){throw new RuntimeException(e);}}
    void click(String text)throws Exception{fx(()->{Button b=(Button)root.lookupAll(".button").stream().filter(n->n instanceof Button btn&&btn.getText().equals(text)).findFirst().orElseThrow(()->new AssertionError("Missing button: "+text));assertFalse(b.isDisabled(),"Disabled button: "+text);b.fire();return null;});await(this::ready);}
    void fill(String id,String value)throws Exception{await(()->has("#"+id));fx(()->{((TextInputControl)root.lookup("#"+id)).setText(value);return null;});}
    @SuppressWarnings("unchecked") void choose(String id,int index)throws Exception{fx(()->{((ComboBox<Object>)root.lookup("#"+id)).getSelectionModel().select(index);return null;});}
    void capture(String name)throws Exception{fx(()->{root.applyCss();root.layout();var image=root.snapshot(null,null);var out=new java.awt.image.BufferedImage((int)image.getWidth(),(int)image.getHeight(),java.awt.image.BufferedImage.TYPE_INT_ARGB);for(int y=0;y<out.getHeight();y++)for(int x=0;x<out.getWidth();x++)out.setRGB(x,y,image.getPixelReader().getArgb(x,y));Path path=Path.of("target/ui-check",name+".png");Files.createDirectories(path.getParent());javax.imageio.ImageIO.write(out,"png",path.toFile());return null;});}
    @Test void realControlsSaveProductsBillsAndOpenEveryPanel()throws Exception{
        Database db=new Database(folder.resolve("ui.db"));db.initialize();store=new ShopStore(db);
        fx(()->{FXMLLoader loader=new FXMLLoader(getClass().getResource("/pk/shop/shell.fxml"));root=loader.load();controller=loader.getController();stage=new Stage();Scene scene=new Scene(root,1240,760);scene.getStylesheets().add(getClass().getResource("/pk/shop/theme.css").toExternalForm());stage.setScene(scene);stage.show();controller.start(db.path());return null;});
        try{
            await(this::ready);click("Billing");await(()->has("#billSearch")&&ready());capture("billing-empty");
            click("Stock");click("Add Product");await(()->has("#productName"));fill("productName","UI Sugar");choose("productUnit",1);fill("productPurchasePrice","100.00");fill("productSalePrice","150.00");fill("productOpening","2");fill("productMinimum","1");click("Save Product");
            await(()->{try{return store.products().size()==1;}catch(Exception e){return false;}});capture("stock");assertEquals(2000,store.products().getFirst().stockBase());
            click("Customers");click("Add Customer");fill("partyName","UI Customer");fill("partyPhone","923001234567");click("Save Account");await(()->{try{return store.parties("CUSTOMER").size()==1;}catch(Exception e){return false;}});
            click("Suppliers");click("Add Supplier");fill("partyName","UI Supplier");click("Save Account");
            click("Billing");await(()->has("#billProduct")&&ready());choose("billProduct",0);fill("billQuantity","0.250");click("Add Item");click("Pay Exact Cash");capture("billing-cart");click("Save & Print Bill");await(()->{try{return store.documents("SALE").size()==1;}catch(Exception e){return false;}});await(()->ready());capture("receipt");assertEquals(1750,store.products().getFirst().stockBase());assertTrue(store.receipt(store.documents("SALE").getFirst().id()).contains("37.50"));
            click("Purchases");click("Record Purchase");await(()->has("#billProduct")&&ready());choose("billParty",0);choose("billProduct",0);fill("billQuantity","1");click("Add Item");click("Save Purchase");await(()->{try{return store.documents("PURCHASE").size()==1;}catch(Exception e){return false;}});assertEquals(2750,store.products().getFirst().stockBase());
            for(String page:new String[]{"Accounts","Reports","Notifications","Settings","Customers","Suppliers"}){click(page);await(this::ready);capture(page.toLowerCase());}
            assertEquals(10000,store.parties("SUPPLIER").getFirst().balance());
            click("Billing");click("Bill History");fx(()->{TableView<?> table=(TableView<?>)root.lookup(".table-view");table.getSelectionModel().selectFirst();return null;});click("Record Return");await(()->has("#returnItem"));choose("returnItem",0);fill("returnQuantity","0.250");fill("returnReason","UI return");click("Record Return");await(()->{try{return store.documents("SALE_RETURN").size()==1;}catch(Exception e){return false;}});assertEquals(3000,store.products().getFirst().stockBase());
            click("Customers");fx(()->{((TableView<?>)root.lookup(".table-view")).getSelectionModel().selectFirst();return null;});click("View Account");fill("accountPayment","100.00");click("Receive Payment");assertEquals(-10000,store.parties("CUSTOMER").getFirst().balance());capture("customer-ledger");
            click("Accounts");fill("entryAmount","5.00");fill("entryDescription","UI shop expense");click("Record Entry");assertEquals(500,store.report(ShopStore.today(),ShopStore.today()).expenses());
            click("Reports");click("Stock Report");capture("stock-report");click("Back to Reports");click("Batch Expiry");capture("batch-report");click("Back to Reports");click("Ask Assistant");capture("assistance");click("Request Assistance");assertTrue(fx(()->root.lookupAll(".label").stream().anyMatch(n->n instanceof Label l&&l.getText().contains("Configure an AI provider"))));
            click("Settings");click("Payment Reminders");click("Prepare Reminders");capture("reminders");click("Settings");click("Configure AI");capture("ai-settings");click("Settings");click("Configure Packs");capture("packing-settings");
            click("Billing");await(()->has("#billSearch")&&ready());fx(()->{stage.setWidth(1024);stage.setHeight(700);return null;});await(()->{try{return fx(()->root.getLayoutBounds().getWidth()<=1024);}catch(Exception e){return false;}});capture("billing-1024");
            CountDownLatch externalWait=new CountDownLatch(1);fx(()->{controller.external(()->{externalWait.await(10,TimeUnit.SECONDS);return true;},ignored->{},ignored->{});return null;});click("Customers");click("Billing");assertTrue(has("#billSearch"));externalWait.countDown();
        }finally{fx(()->{controller.close();stage.close();return null;});}
    }
}
