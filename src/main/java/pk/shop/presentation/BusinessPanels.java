package pk.shop.presentation;

import pk.shop.application.ShopStore;
import pk.shop.application.ShopStore.*;
import pk.shop.domain.*;
import pk.shop.infrastructure.AiClient;
import pk.shop.infrastructure.Credentials;
import pk.shop.infrastructure.Json;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.*;
import javafx.geometry.*;
import javafx.print.PrinterJob;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.input.KeyCode;
import javafx.stage.FileChooser;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.*;

/** Screen actions always call the shared transactional store; no independent panel balances. */
public final class BusinessPanels {
    private final StockController host;
    private final ShopStore store;
    private final ObservableList<CartRow> cart=FXCollections.observableArrayList();
    private String cartKind="SALE",cartToken=UUID.randomUUID().toString();
    private final Map<String,String> formState=new HashMap<>();
    private Party selectedParty;
    private javafx.collections.ListChangeListener<CartRow> cartListener;
    private List<Product> catalogue=List.of();
    private record CartRow(Product product,long quantity,long rate,String batch,LocalDate expiry){public CartRow(Product p,long q,long r){this(p,q,r,"",null);}}
    public BusinessPanels(StockController host,ShopStore store){this.host=host;this.store=store;}
    private <T>void load(Callable<T> work,Consumer<T> next){host.run(work,next,host::status);}
    private void write(Callable<?> work,Runnable next){load(()->{work.call();return true;},ignored->{host.status("Changes saved");next.run();});}
    public void show(String page){
        host.content(new VBox(16,new Label("Loading "+page.toLowerCase(Locale.ROOT)+"…")));
        switch(page){
            case "Dashboard" -> dashboard();
            case "Billing" -> transactionPage(false);
            case "Purchases" -> documentList(true);
            case "Customers" -> partyList("CUSTOMER");
            case "Suppliers" -> partyList("SUPPLIER");
            case "Accounts" -> accounts();
            case "Reports" -> reports();
            case "Notifications" -> notifications(false);
            case "Settings" -> settings();
            default -> throw new IllegalArgumentException("Unknown screen.");
        }
    }
    private void dashboard(){
        load(store::dashboard,data->{
            Label heading=title("Shop Overview & Counter Status");
            Label dateLabel=new Label("Business Date: "+ShopStore.today().toString()+"  ·  Windows Single-Counter Mode");
            dateLabel.getStyleClass().add("muted");
            VBox header=new VBox(4,heading,dateLabel);

            HBox stats=new HBox(14);
            stats.getChildren().add(statCard("Today's Net Sales",Money.format(data.todayNetSales()),"Cash: "+Money.format(data.todayCash())+" · Digital: "+Money.format(data.todayDigital())));
            stats.getChildren().add(statCard("Counter Cash in Drawer",Money.format(data.drawerCash()),"Drawer Session Balance"));
            stats.getChildren().add(statCard("Today's Bills",data.billsCount()+" Bills","Walk-ins & Account sales"));
            stats.getChildren().add(statCard("Inventory Alerts",data.lowStock().size()+" Items Low",data.alertCount()+" Unread notices"));

            Button newBill=primary("+ New Bill (F2)",()->host.openBusiness("Billing"));
            Button addProduct=button("+ Add Product",()->{host.showStock();host.openProduct(null);});
            Button addCust=button("+ Add Customer",()->partyForm(null,"CUSTOMER"));
            Button cashDrawer=button("Cash Session",()->host.openBusiness("Accounts"));
            Button queueView=button("FIFO Queue Order (F3)",host::openQueue);
            FlowPane quickBar=new FlowPane(10,10,newBill,addProduct,addCust,cashDrawer,queueView);
            VBox quickBox=panel(new Label("Quick Counter Actions"),quickBar);

            TableView<Document> recentTable=table(data.recentSales());
            col(recentTable,"Bill",Document::number);
            col(recentTable,"Customer",d->d.party()==null?"Walk-in":d.party());
            col(recentTable,"Total",d->Money.format(d.total()));
            col(recentTable,"Paid",d->Money.format(d.cash()+d.digital()));
            Button viewRec=button("View Receipt",()->{
                Document sel=recentTable.getSelectionModel().getSelectedItem();
                if(sel!=null) receipt(sel.id());
            });
            viewRec.disableProperty().bind(recentTable.getSelectionModel().selectedItemProperty().isNull());
            VBox leftCol=panel(title("Today's Recent Bills"),recentTable,viewRec);
            HBox.setHgrow(leftCol,Priority.ALWAYS);

            TableView<Product> lowTable=table(data.lowStock());
            col(lowTable,"Item",Product::name);
            col(lowTable,"Stock",Product::stockText);
            col(lowTable,"Min",Product::minimumText);
            Button openStock=button("Restock Products",host::showStock);
            VBox rightCol=panel(title("Low Stock Warnings"),lowTable,openStock);
            rightCol.setPrefWidth(380);

            HBox split=new HBox(14,leftCol,rightCol);
            VBox.setVgrow(split,Priority.ALWAYS);

            VBox page=new VBox(16,header,stats,quickBox,split);
            host.content(scroll(page));
        });
    }
    private VBox statCard(String title,String value,String sub){
        Label t=new Label(title); t.getStyleClass().add("muted"); t.setStyle("-fx-font-weight: bold; -fx-font-size: 12px;");
        Label v=new Label(value); v.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #7A263A;");
        Label s=new Label(sub); s.getStyleClass().add("muted"); s.setStyle("-fx-font-size: 11px;");
        VBox card=new VBox(6,t,v,s);
        card.getStyleClass().addAll("surface","metric");
        card.setPadding(new Insets(14,16,14,16));
        HBox.setHgrow(card,Priority.ALWAYS);
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }
    private void transactionPage(boolean purchase){
        load(()->new Object[]{store.products(),store.parties(purchase?"SUPPLIER":"CUSTOMER"),store.draft(purchase?"purchase":"sale"),store.packs()},data->{
            catalogue=(List<Product>)data[0];List<Party> parties=(List<Party>)data[1];
            String kind=purchase?"PURCHASE":"SALE";
            if(!cartKind.equals(kind)){cart.clear();cartKind=kind;cartToken=UUID.randomUUID().toString();formState.clear();}
        if(cart.isEmpty()&&!((String)data[2]).isBlank())restoreCart((String)data[2]);
            ComboBox<Product> product=new ComboBox<>(FXCollections.observableArrayList(catalogue.stream().filter(Product::active).toList())); product.setId("billProduct"); product.setMaxWidth(Double.MAX_VALUE);product.setPrefWidth(340);
            product.setConverter(new javafx.util.StringConverter<>(){public String toString(Product p){return p==null?"":p.name()+" — "+p.stockText();}public Product fromString(String s){return null;}});
            TextField search=new TextField();search.setPromptText("Scan barcode (e.g. 5*code) or search");search.setId("billSearch");
            search.textProperty().addListener((o,a,b)->{
                String raw=b.strip();
                String q=raw.contains("*")?raw.substring(raw.indexOf('*')+1).strip():raw;
                String query=q.toLowerCase(Locale.ROOT);
                product.getItems().setAll(catalogue.stream().filter(Product::active).filter(p->(p.name()+" "+(p.barcode()==null?"":p.barcode())).toLowerCase(Locale.ROOT).contains(query)).toList());
                if(product.getItems().size()==1)product.setValue(product.getItems().getFirst());
            });
            TextField quantity=new TextField("1"),rate=new TextField();quantity.setId("billQuantity");rate.setId("billRate");
            product.valueProperty().addListener((o,a,b)->{if(b!=null)rate.setText(Money.input(purchase?b.purchasePrice():b.salePrice()));});
            ComboBox<String> quantityUnit=select("Stock unit","Gram","Dozen","Pack");
            List<Pack> packs=(List<Pack>)data[3];Label packHint=new Label();product.valueProperty().addListener((o,a,b)->{if(b!=null)packHint.setText(packs.stream().filter(p->p.productId()==b.id()).map(p->p.label()+": "+b.unit().amount(p.baseQuantity())+" "+b.unit().symbol()).findFirst().orElse("No pack configured"));});
            TextField batch=new TextField();DatePicker expiry=new DatePicker();
            Label error=error();
            TableView<CartRow> table=table(cart);
            col(table,"Item",r->r.product().name());col(table,"Quantity",r->r.product().unit().amount(r.quantity())+" "+r.product().unit().symbol());col(table,"Rate",r->Money.format(r.rate()));col(table,"Amount",r->Money.format(ShopStore.lineAmount(r.product().unit(),r.quantity(),r.rate())));
            Button add=button("Add Item",()->attempt(error,()->{
                Product p=product.getValue();check(p!=null,"Select a product.");
                long q=switch(quantityUnit.getValue()){
                    case "Gram"->{check(p.unit()==Unit.KILOGRAM,"Grams apply to weight products.");yield Unit.PIECE.toBase(quantity.getText());}
                    case "Dozen"->{check(p.unit()==Unit.PIECE,"Dozens apply to piece products.");yield Math.multiplyExact(Unit.PIECE.toBase(quantity.getText()),12);}
                    case "Pack"->{Pack pack=packs.stream().filter(x->x.productId()==p.id()).findFirst().orElseThrow(()->new IllegalArgumentException("Configure this product's pack in Settings first."));yield Math.multiplyExact(Unit.PIECE.toBase(quantity.getText()),pack.baseQuantity());}
                    default->p.unit().toBase(quantity.getText());};
                long price=Money.parse(rate.getText());ShopStore.lineAmount(p.unit(),q,price);
                CartRow old=cart.stream().filter(r->r.product().id()==p.id()).findFirst().orElse(null);long next=q+(old==null?0:old.quantity());
                check(purchase||next<=p.stockBase(),"Only "+p.stockText()+" is available.");if(old!=null){check(!purchase||Objects.equals(old.expiry(),expiry.getValue())&&old.batch().equals(batch.getText()),"Record different batches in separate purchases.");cart.remove(old);}cart.add(new CartRow(p,next,price,batch.getText(),expiry.getValue()));saveCart();search.clear();search.requestFocus();
            })); add.setId("addBillItem");
            search.setOnAction(e->{
                String raw=search.getText().strip();
                if(raw.isBlank()){if(product.getValue()!=null)add.fire();return;}
                double mult=1.0;String code=raw;
                if(raw.contains("*")){
                    int star=raw.indexOf('*');
                    try{mult=Double.parseDouble(raw.substring(0,star).strip());code=raw.substring(star+1).strip();}catch(NumberFormatException ignored){}
                }
                final String lookup=code;
                Product matched=catalogue.stream().filter(Product::active).filter(p->p.barcode()!=null&&p.barcode().equalsIgnoreCase(lookup)).findFirst().orElse(null);
                if(matched==null&&(lookup.startsWith("20")||lookup.startsWith("99"))&&(lookup.length()==12||lookup.length()==13)){
                    String prefix7=lookup.substring(0,7);
                    matched=catalogue.stream().filter(Product::active).filter(p->p.barcode()!=null&&(p.barcode().equals(prefix7)||p.barcode().equals(lookup.substring(2,7)))).findFirst().orElse(null);
                    if(matched!=null&&matched.unit()==Unit.KILOGRAM){try{int grams=Integer.parseInt(lookup.substring(7,12));mult=grams/1000.0;}catch(Exception ignored){}}
                }
                if(matched==null){
                    if(product.getValue()!=null)matched=product.getValue();
                    else if(product.getItems().size()==1)matched=product.getItems().getFirst();
                }
                if(matched!=null){
                    product.setValue(matched);
                    if(matched.unit()==Unit.KILOGRAM)quantity.setText(String.format(Locale.ROOT,"%.3f",mult));
                    else quantity.setText(String.valueOf(mult==(long)mult?(long)mult:mult));
                    quantityUnit.setValue("Stock unit");
                    add.fire();
                    search.clear();
                    Platform.runLater(search::requestFocus);
                }else{
                    error.setText("Product not found: "+lookup);
                    search.selectAll();
                }
            });
            Button remove=button("Remove Item",()->{CartRow row=table.getSelectionModel().getSelectedItem();if(row!=null){cart.remove(row);saveCart();}});remove.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
            Button plusQty=button("+",()->{
                CartRow row=table.getSelectionModel().getSelectedItem();
                if(row!=null){
                    int idx=table.getSelectionModel().getSelectedIndex();
                    long step=row.product().unit()==Unit.KILOGRAM?500:1;
                    long next=row.quantity()+step;
                    if(purchase||next<=row.product().stockBase()){
                        cart.set(idx,new CartRow(row.product(),next,row.rate(),row.batch(),row.expiry()));
                        table.getSelectionModel().select(idx);
                        saveCart();
                    }else{error.setText("Only "+row.product().stockText()+" is available.");}
                }
            });
            Button minusQty=button("-",()->{
                CartRow row=table.getSelectionModel().getSelectedItem();
                if(row!=null){
                    int idx=table.getSelectionModel().getSelectedIndex();
                    long step=row.product().unit()==Unit.KILOGRAM?500:1;
                    long next=row.quantity()-step;
                    if(next>0){
                        cart.set(idx,new CartRow(row.product(),next,row.rate(),row.batch(),row.expiry()));
                        table.getSelectionModel().select(idx);
                        saveCart();
                    }else{cart.remove(row);saveCart();}
                }
            });
            plusQty.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
            minusQty.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
            table.setOnKeyPressed(e->{if(e.getCode()==KeyCode.DELETE)remove.fire();});
            ComboBox<Party> party=new ComboBox<>(FXCollections.observableArrayList(parties));party.setPromptText(purchase?"Select supplier":"Walk-in customer");party.setMaxWidth(Double.MAX_VALUE);party.setId("billParty");
            String partySaved=formState.get("party");if(partySaved!=null)parties.stream().filter(p->Long.toString(p.id()).equals(partySaved)).findFirst().ifPresent(party::setValue);
            TextField discount=new TextField(formState.getOrDefault("discount","0.00"));TextField cash=new TextField(formState.getOrDefault("cash","0.00"));TextField digital=new TextField(formState.getOrDefault("digital","0.00"));TextField invoice=new TextField(formState.getOrDefault("invoice",""));
            discount.setId("billDiscount");cash.setId("billCash");digital.setId("billDigital");
            Label totalVal=new Label("Rs. 0.00");totalVal.getStyleClass().add("pos-total-val");
            Label totalTitle=new Label("TOTAL PAYABLE");totalTitle.getStyleClass().add("pos-total-title");
            VBox totalBox=new VBox(2,totalTitle,totalVal);totalBox.getStyleClass().add("pos-display-box");
            Label changeText=new Label("CHANGE TO RETURN: Rs. 0.00");changeText.getStyleClass().add("pos-change-text");
            HBox changeBox=new HBox(changeText);changeBox.getStyleClass().add("pos-change-box");changeBox.setVisible(false);changeBox.setManaged(false);
            Label dueText=new Label("CUSTOMER BALANCE DUE: Rs. 0.00");dueText.getStyleClass().add("pos-due-text");
            HBox dueBox=new HBox(dueText);dueBox.getStyleClass().add("pos-due-box");dueBox.setVisible(false);dueBox.setManaged(false);
            Label total=new Label(),remaining=new Label(),change=new Label();total.getStyleClass().add("billing-total");
            total.setVisible(false);total.setManaged(false);remaining.setVisible(false);remaining.setManaged(false);change.setVisible(false);change.setManaged(false);
            Runnable recalc=()->{try{
                long gross=gross();long d=Money.parse(discount.getText());long net=gross-d;
                check(net>=0,"Discount exceeds total.");
                long paid=Money.parse(cash.getText())+Money.parse(digital.getText());
                String netStr=Money.format(net);
                total.setText(netStr);
                totalVal.setText(netStr);
                long diff=paid-net;
                if(diff>0){
                    changeText.setText("CHANGE TO RETURN: "+Money.format(diff));
                    changeBox.setVisible(true);changeBox.setManaged(true);
                    dueBox.setVisible(false);dueBox.setManaged(false);
                }else if(diff<0 && party.getValue()!=null){
                    dueText.setText("CUSTOMER BALANCE DUE: "+Money.format(-diff));
                    dueBox.setVisible(true);dueBox.setManaged(true);
                    changeBox.setVisible(false);changeBox.setManaged(false);
                }else{
                    changeBox.setVisible(false);changeBox.setManaged(false);
                    dueBox.setVisible(false);dueBox.setManaged(false);
                }
                remaining.setText("Remaining: "+Money.format(Math.max(0,net-paid)));
                change.setText("Change: "+Money.format(Math.max(0,paid-net)));
                error.setText("");
            }catch(Exception ex){error.setText(ex.getMessage());}};
            if(cartListener!=null)cart.removeListener(cartListener);cartListener=c->recalc.run();cart.addListener(cartListener);
            for(var entry:Map.of("discount",discount,"cash",cash,"digital",digital,"invoice",invoice).entrySet())entry.getValue().textProperty().addListener((o,a,b)->{formState.put(entry.getKey(),b);recalc.run();saveCart();});
            party.valueProperty().addListener((o,a,b)->{if(b==null)formState.remove("party");else formState.put("party",Long.toString(b.id()));saveCart();recalc.run();});
            Button exact=button("Pay Exact Cash",()->{attempt(error,()->{cash.setText(Money.input(Math.max(0,gross()-Money.parse(discount.getText())-Money.parse(digital.getText()))));});});
            Button q100=button("100",()->cash.setText("100.00")); q100.getStyleClass().add("quick-cash-btn");
            Button q500=button("500",()->cash.setText("500.00")); q500.getStyleClass().add("quick-cash-btn");
            Button q1000=button("1000",()->cash.setText("1000.00")); q1000.getStyleClass().add("quick-cash-btn");
            Button q5000=button("5000",()->cash.setText("5000.00")); q5000.getStyleClass().add("quick-cash-btn");
            FlowPane quickCash=new FlowPane(6,6,exact,q100,q500,q1000,q5000);
            Button finalize=button(purchase?"Save Purchase":"Save & Print Bill",()->attempt(error,()->{
                long net=gross()-Money.parse(discount.getText()),digitalApplied=Money.parse(digital.getText()),tender=Money.parse(cash.getText());check(net>=0,"Review the discount.");check(digitalApplied<=net,"Digital payment exceeds total.");
                Long partyId=party.getValue()==null?null:party.getValue().id();
                if(!purchase && partyId==null && tender==0 && digitalApplied==0 && net>0){
                    tender=net;
                    cash.setText(Money.input(net));
                }
                long cashApplied=Math.min(tender,net-digitalApplied);List<CartItem> lines=cart.stream().map(r->new CartItem(r.product().id(),r.quantity(),r.rate(),r.batch(),r.expiry())).toList();
                String operation=cartToken,ref=invoice.getText();long savedDiscount=Money.parse(discount.getText());
                host.run(()->{long id=store.post(operation,kind,partyId,lines,cashApplied,digitalApplied,savedDiscount,ref,"");store.saveDraft(purchase?"purchase":"sale","");return id;},id->{cart.clear();formState.clear();cartToken=UUID.randomUUID().toString();host.status((purchase?"Purchase":"Bill")+" saved");receipt(id,!purchase);},error::setText);
            }));finalize.getStyleClass().add("primary");finalize.setId("finalizeBill");
            Button hold=button("Hold Bill",()->{saveCart();host.status("Draft saved. Open Billing to resume.");});
            Button clear=button("Discard Bill",()->{if(confirm("Discard this draft bill?","Unsaved items and payment entries will be removed.","Discard Bill")){cart.clear();formState.clear();cartToken=UUID.randomUUID().toString();write(()->{store.saveDraft(purchase?"purchase":"sale","");return null;},()->transactionPage(purchase));}});
            VBox left=panel(new HBox(10,field("Search products",search),button("Bill History",()->documentList(purchase))),new FlowPane(10,10,field("Product",product),field("Quantity",quantity),field("Quantity unit",quantityUnit),field("Rate (Rs per kg/piece)",rate),add),table,new HBox(10,remove,minusQty,plusQty,hold,clear));VBox.setVgrow(table,Priority.ALWAYS);
            left.getChildren().add(2,packHint);if(purchase)left.getChildren().add(3,new FlowPane(12,12,field("Batch (optional)",batch),field("Expiry (optional)",expiry)));
            VBox right=panel(totalBox,changeBox,dueBox,field(purchase?"Supplier":"Customer",party),button(purchase?"Add Supplier":"Add Customer",()->partyForm(null,purchase?"SUPPLIER":"CUSTOMER")),field("Discount (Rs)",discount),field("Cash received / paid (Rs)",cash),field("Digital payment (Rs)",digital),quickCash,total,remaining,change);
            if(purchase)right.getChildren().add(field("Supplier invoice reference",invoice));right.getChildren().addAll(error,finalize);right.setPrefWidth(290);right.setMinWidth(270);
            right.getChildren().removeAll(error,finalize);
            ScrollPane paymentScroll=scroll(right);right.setMinWidth(0);VBox footer=panel(error,finalize);
            VBox payments=new VBox(10,paymentScroll,footer);payments.setPrefWidth(305);payments.setMinWidth(285);VBox.setVgrow(paymentScroll,Priority.ALWAYS);
            HBox body=new HBox(16,left,payments);HBox.setHgrow(left,Priority.ALWAYS);host.content(body);recalc.run();Platform.runLater(search::requestFocus);
        });
    }
    private long gross(){return cart.stream().mapToLong(r->ShopStore.lineAmount(r.product().unit(),r.quantity(),r.rate())).sum();}
    private void saveCart(){StringBuilder b=new StringBuilder(cartToken).append('\n');for(var entry:formState.entrySet())b.append("meta|").append(entry.getKey()).append('|').append(Base64.getEncoder().encodeToString(entry.getValue().getBytes(StandardCharsets.UTF_8))).append('\n');for(CartRow r:cart)b.append(r.product().id()).append('|').append(r.quantity()).append('|').append(r.rate()).append('|').append(Base64.getEncoder().encodeToString(r.batch().getBytes(StandardCharsets.UTF_8))).append('|').append(r.expiry()==null?"":r.expiry()).append('\n');host.persistDraft(cartKind.equals("SALE")?"sale":"purchase",b.toString());}
    private void restoreCart(String value){try{String[] rows=value.split("\n");cartToken=rows[0];for(int i=1;i<rows.length;i++){String[] p=rows[i].split("\\|",-1);if(p[0].equals("meta")){formState.put(p[1],new String(Base64.getDecoder().decode(p[2]),StandardCharsets.UTF_8));continue;}Product product=catalogue.stream().filter(x->x.id()==Long.parseLong(p[0])).findFirst().orElse(null);if(product!=null)cart.add(new CartRow(product,Long.parseLong(p[1]),Long.parseLong(p[2]),p.length>3?new String(Base64.getDecoder().decode(p[3]),StandardCharsets.UTF_8):"",p.length>4&&!p[4].isBlank()?LocalDate.parse(p[4]):null));}}catch(Exception e){cart.clear();host.status("The previous draft could not be read. Start a new bill.");}}

    private void documentList(boolean purchase){load(()->store.documents(purchase?"PURCHASE":"SALE"),documents->{
        TableView<Document> table=table(documents);col(table,"Bill",Document::number);col(table,"Date",Document::date);col(table,purchase?"Supplier":"Customer",d->d.party()==null?"Walk-in":d.party());col(table,"Total",d->Money.format(d.total()));col(table,"Paid",d->Money.format(d.cash()+d.digital()));
        Button view=button("View Receipt",()->{if(table.getSelectionModel().getSelectedItem()!=null)receipt(table.getSelectionModel().getSelectedItem().id());});
        Button returns=button("Record Return",()->{if(table.getSelectionModel().getSelectedItem()!=null)returnForm(table.getSelectionModel().getSelectedItem());});
        view.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());returns.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        host.content(panel(new HBox(10,primary(purchase?"Record Purchase":"New Bill",()->transactionPage(purchase)),view,returns),table));
    });}
    private void partyList(String kind){load(()->store.parties(kind),parties->{
        TextField search=new TextField();search.setPromptText("Search name or phone");var filtered=new javafx.collections.transformation.FilteredList<>(FXCollections.observableArrayList(parties));
        search.textProperty().addListener((o,a,b)->filtered.setPredicate(p->(p.name()+" "+p.phone()).toLowerCase(Locale.ROOT).contains(b.toLowerCase(Locale.ROOT))));
        TableView<Party> table=table(filtered);col(table,"Name",Party::name);col(table,"Phone",Party::phone);col(table,"Outstanding",p->Money.format(p.balance()));col(table,"WhatsApp",Party::whatsapp);col(table,"Reminders",p->p.reminders()?"Enabled":"Off");
        Button account=button("View Account",()->{selectedParty=table.getSelectionModel().getSelectedItem();if(selectedParty!=null)account(selectedParty);});Button edit=button("Edit Account",()->partyForm(table.getSelectionModel().getSelectedItem(),kind));
        account.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());edit.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        host.content(panel(new HBox(10,primary(kind.equals("CUSTOMER")?"Add Customer":"Add Supplier",()->partyForm(null,kind)),account,edit),field("Search accounts",search),table));
    });}
    private void partyForm(Party party,String kind){
        TextField name=new TextField(party==null?"":party.name()),phone=new TextField(party==null?"":party.phone()),address=new TextField(party==null?"":party.address()),limit=new TextField(party==null?"0.00":Money.input(party.limit())),opening=new TextField("0.00");name.setId("partyName");phone.setId("partyPhone");opening.setId("partyOpening");
        ComboBox<String> whatsapp=select("UNKNOWN","YES","NO");if(party!=null)whatsapp.setValue(party.whatsapp());CheckBox permission=new CheckBox("Customer agreed to account reminders");permission.setSelected(party!=null&&party.reminders());DatePicker age=new DatePicker(ShopStore.today());Label error=error();
        VBox form=panel(field("Name",name),field("Phone (international format preferred)",phone),field("Address",address),field("WhatsApp available",whatsapp),permission,field("Credit limit (Rs; 0 means no limit)",limit));
        if(party==null)form.getChildren().addAll(field("Opening amount owed (Rs)",opening),field("Opening balance date",age));
        Button save=primary("Save Account",()->attempt(error,()->{long l=Money.parse(limit.getText()),o=Money.parse(opening.getText());String n=name.getText(),p=phone.getText(),a=address.getText(),w=whatsapp.getValue();boolean consent=permission.isSelected();LocalDate date=age.getValue();write(()->store.saveParty(party==null?null:party.id(),kind,n,p,a,w,consent,l,o,date),()->partyList(kind));}));save.setId("saveParty");
        form.getChildren().addAll(error,new HBox(10,save,button("Back to Accounts",()->partyList(kind))));host.content(scroll(form));
    }
    private void account(Party party){load(()->store.ledger(party.id()),rows->{
        long current=rows.isEmpty()?0:rows.getLast().balance();TableView<LedgerRow> table=table(rows);col(table,"Date",LedgerRow::date);col(table,"Description",LedgerRow::description);col(table,"Change",r->Money.format(r.change()));col(table,"Balance",r->Money.format(r.balance()));
        TextField amount=new TextField(),note=new TextField();amount.setId("accountPayment");ComboBox<String> method=select("CASH","DIGITAL");Label error=error();String token=UUID.randomUUID().toString();
        Button payment=primary(party.kind().equals("CUSTOMER")?"Receive Payment":"Record Payment",()->attempt(error,()->{long value=Money.parse(amount.getText());String m=method.getValue(),n=note.getText();write(()->{store.payment(token,party.id(),value,m,n);return null;},()->account(party));}));
        Button sendWa=button("Send via WhatsApp",()->{
            String phone=party.phone().replaceAll("[^0-9]","");
            if(phone.startsWith("0")&&phone.length()==11) phone="92"+phone.substring(1);
            if(phone.length()<11){error.setText("Enter a valid customer phone number before sending WhatsApp.");return;}
            try{java.awt.Desktop.getDesktop().browse(java.net.URI.create("https://wa.me/"+phone+"?text="+java.net.URLEncoder.encode(statement(party,rows),StandardCharsets.UTF_8)));host.status("WhatsApp statement draft opened");}catch(Exception ex){error.setText("Could not open browser: "+ex.getMessage());}
        });
        VBox content=panel(title(party.name()),new Label("Outstanding balance: "+Money.format(current)+(current<0?" (advance)":"")),table,new FlowPane(12,12,field("Payment amount (Rs)",amount),field("Method",method),field("Reference / note",note),payment),error,new HBox(10,button("Print Statement",()->printText(statement(party,rows))),button("Export Statement",()->exportText(statement(party,rows),"statement.txt")),sendWa,button("Back to Accounts",()->partyList(party.kind()))));host.content(content);
    });}
    private String statement(Party p,List<LedgerRow> rows){StringBuilder b=new StringBuilder(p.name()+"\nAccount statement\n");for(LedgerRow r:rows)b.append(r.date()).append("  ").append(r.description()).append("  ").append(Money.format(r.change())).append("  Balance ").append(Money.format(r.balance())).append('\n');return b.toString();}
    private void returnForm(Document original){load(()->store.lines(original.id()),lines->{
        ComboBox<Line> item=new ComboBox<>(FXCollections.observableArrayList(lines.stream().filter(l->l.available()>0).toList()));item.setId("returnItem");item.setMaxWidth(Double.MAX_VALUE);TextField quantity=new TextField();quantity.setId("returnQuantity");TextArea reason=new TextArea();reason.setId("returnReason");reason.setPrefRowCount(3);CheckBox saleable=new CheckBox("Returned item is suitable for sale");saleable.setSelected(true);ComboBox<String> settlement=select("ACCOUNT","CASH","DIGITAL");if(original.partyId()==null)settlement.setValue("CASH");Label error=error();String token=UUID.randomUUID().toString();
        host.content(scroll(panel(title(original.number()),field("Item",item),field("Return quantity (kg or pieces)",quantity),saleable,field("Settlement",settlement),field("Reason",reason),new Label("Outstanding debt is reduced first. Any remaining refund uses the selected method."),error,new HBox(10,primary("Record Return",()->attempt(error,()->{Line line=item.getValue();check(line!=null,"Select an item.");long q=line.unit().toBase(quantity.getText());boolean usable=saleable.isSelected();String s=settlement.getValue(),r=reason.getText();write(()->store.returnItem(token,original.id(),line.id(),q,usable,s,r),()->documentList(original.kind().equals("PURCHASE")));})),button("Back to Bills",()->documentList(original.kind().equals("PURCHASE")))))));
    });}
    private void receipt(long id){receipt(id,false);}
    private void receipt(long id,boolean printAfter){load(()->store.receipt(id),text->{TextArea preview=new TextArea(text);preview.setEditable(false);preview.setWrapText(false);preview.getStyleClass().add("receipt");VBox content=panel(title("Receipt"),preview,new HBox(10,primary("Print Receipt",()->printText(text)),button("Export Receipt",()->exportText(text,"receipt-"+id+".txt")),button("New Bill",()->transactionPage(false))));VBox.setVgrow(preview,Priority.ALWAYS);host.content(content);if(printAfter&&!Boolean.getBoolean("shop.uiTests"))Platform.runLater(()->printText(text));});}
    private void printText(String text){PrinterJob job=PrinterJob.createPrinterJob();if(job==null){host.status("No printer is available. Install a printer or export the receipt.");return;}if(!job.showPrintDialog(host.window()))return;String[] rows=text.split("\n");int perPage=35;for(int start=0;start<rows.length;start+=perPage){Label page=new Label(String.join("\n",Arrays.copyOfRange(rows,start,Math.min(rows.length,start+perPage))));page.setStyle("-fx-font-family: 'Consolas'; -fx-font-size: 10px;");if(!job.printPage(page)){job.cancelJob();host.status("Printing failed. The saved transaction is unchanged.");return;}}job.endJob();host.status("Print job submitted");}
    private void exportText(String text,String name){FileChooser chooser=new FileChooser();chooser.setInitialFileName(name);var file=chooser.showSaveDialog(host.window());if(file!=null)write(()->{Files.writeString(file.toPath(),text,StandardCharsets.UTF_8);return null;},()->host.status("File exported"));}

    private void accounts(){load(()->new Object[]{store.cashHistory(),store.cashSession()},data->{
        List<CashRow> history=(List<CashRow>)data[0];CashSession session=(CashSession)data[1];TableView<CashRow> table=table(history);col(table,"Date",CashRow::date);col(table,"Description",CashRow::description);col(table,"Type",CashRow::category);col(table,"Method",CashRow::method);col(table,"Amount",r->Money.format(r.amount()));
        ComboBox<String> category=select("EXPENSE","WITHDRAWAL","CASH_ADDED"),method=select("CASH","DIGITAL");TextField amount=new TextField(),description=new TextField();amount.setId("entryAmount");description.setId("entryDescription");Label error=error();String token=UUID.randomUUID().toString();
        TextField count=new TextField("0.00"),closingNote=new TextField();
        Button cashAction=primary(session==null?"Open Cash Session":"Close Cash Session",()->attempt(error,()->{long value=Money.parse(count.getText());String n=closingNote.getText();if(session==null)write(()->{store.openCash(value);return null;},this::accounts);else if(confirm("Close this cash session?","Expected "+Money.format(session.expected())+". Difference: "+Money.format(value-session.expected()),"Close Session"))write(()->{store.closeCash(session.id(),value,n);return null;},this::accounts);}));
        VBox cash=panel(title("Cash Session"),new Label(session==null?"No cash session is open.":"Opening: "+Money.format(session.opening())+"   Expected cash: "+Money.format(session.expected())),new FlowPane(12,12,field(session==null?"Opening cash (Rs)":"Counted cash (Rs)",count),field("Closing note",closingNote),cashAction));
        VBox content=panel(new HBox(10,button("Sale Returns",()->documentList(false)),button("Purchase Returns",()->documentList(true))),cash,new FlowPane(12,12,field("Entry type",category),field("Method",method),field("Amount (Rs)",amount),field("Description",description),primary("Record Entry",()->attempt(error,()->{long value=Money.parse(amount.getText());String cat=category.getValue(),m=method.getValue(),d=description.getText();write(()->{store.recordCash(token,cat,value,m,d);return null;},this::accounts);}))),error,table);host.content(content);
    });}
    private void reports(){DatePicker from=new DatePicker(ShopStore.today().withDayOfMonth(1)),to=new DatePicker(ShopStore.today());VBox results=new VBox(12);Label error=error();Runnable update=()->attempt(error,()->{LocalDate f=from.getValue(),t=to.getValue();check(f!=null&&t!=null,"Select both dates.");load(()->store.report(f,t),r->{String text="Period: "+f+" to "+t+"\nSales: "+Money.format(r.sales())+"\nSale returns: "+Money.format(r.returns())+"\nNet sales: "+Money.format(r.sales()-r.returns())+"\nPurchases: "+Money.format(r.purchases())+"\nGross profit: "+Money.format(r.grossProfit())+"\nExpenses: "+Money.format(r.expenses())+"\nEstimated net profit: "+Money.format(r.grossProfit()-r.expenses())+"\nCash movement: "+Money.format(r.cash())+"\nDigital movement: "+Money.format(r.digital())+"\nCurrent customer receivables: "+Money.format(r.receivable())+"\nCurrent supplier payables: "+Money.format(r.payable());TextArea area=new TextArea(text);area.setEditable(false);area.setPrefRowCount(17);results.getChildren().setAll(area,new HBox(10,button("Export Report",()->exportText(text,"report.txt")),button("Print Report",()->printText(text))));});});
        host.content(panel(new FlowPane(12,12,field("From",from),field("To",to),primary("View Report",update),button("Stock Report",this::stockReport),button("Batch Expiry",this::batchReport),button("Ask Assistant",this::assistance)),error,results));update.run();}
    private void stockReport(){load(store::products,products->{TableView<Product> table=table(products);col(table,"Product",Product::name);col(table,"Quantity",Product::stockText);col(table,"Cost per unit",p->Money.format(p.purchasePrice()));col(table,"Sale price",p->Money.format(p.salePrice()));col(table,"Status",Product::status);host.content(panel(table,button("Back to Reports",this::reports)));});}
    private void batchReport(){load(store::batches,batches->{TableView<Batch> table=table(batches);col(table,"Product",Batch::name);col(table,"Batch",Batch::label);col(table,"Expiry",b->b.expiry()==null?"Not recorded":b.expiry());col(table,"Remaining",b->b.unit().amount(b.remaining())+" "+b.unit().symbol());host.content(panel(table,button("Back to Reports",this::reports)));});}
    private void notifications(boolean resolved){load(()->store.notices(resolved),notices->{
        VBox rows=new VBox(12);for(Notice n:notices){Button read=button(n.read()?"Read":"Mark as Read",()->write(()->{store.markRead(n.issue());return null;},()->notifications(resolved)));read.setDisable(n.read());rows.getChildren().add(panel(title(n.title()),new Label(n.detail()),new HBox(10,new Label(n.resolved()?"Resolved":n.read()?"Read":"Unread"),read,button(n.category().equals("CREDIT")?"View Customers":"View Stock",()->{if(!n.category().equals("CREDIT"))host.showStock();else host.openBusiness("Customers");}))));}
        if(rows.getChildren().isEmpty())rows.getChildren().add(new Label("No active notifications."));
        CheckBox all=new CheckBox("Include resolved alerts");all.setSelected(resolved);all.setOnAction(e->notifications(all.isSelected()));host.content(scroll(panel(new HBox(12,all,button("Refresh Alerts",()->notifications(resolved)),button("Payment Reminders",this::reminders)),rows)));
    });}
    private void reminders(){load(store::reminders,rows->{
        DatePicker period=new DatePicker(ShopStore.today().withDayOfMonth(1));TableView<Reminder> table=table(rows);col(table,"Customer",Reminder::name);col(table,"Channel",Reminder::channel);col(table,"Status",Reminder::status);col(table,"Amount",r->Money.format(r.amount()));Label error=error();
        Button open=button("Open WhatsApp Draft",()->{Reminder r=table.getSelectionModel().getSelectedItem();if(r!=null)load(()->store.reminder(r.id()),fresh->attempt(error,()->{check(fresh.channel().equals("WHATSAPP"),"This reminder is not configured for WhatsApp.");String phone=fresh.phone().replaceAll("[^0-9]","");if(phone.startsWith("0")&&phone.length()==11)phone="92"+phone.substring(1);check(phone.length()>=11,"Save the customer's phone number, for example 03001234567 or 923001234567.");java.awt.Desktop.getDesktop().browse(java.net.URI.create("https://wa.me/"+phone+"?text="+java.net.URLEncoder.encode(fresh.message(),StandardCharsets.UTF_8)));host.status("WhatsApp draft opened. Sending and delivery are not confirmed.");}));});open.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        Button copy=button("Copy Message",()->{Reminder r=table.getSelectionModel().getSelectedItem();if(r!=null){var content=new javafx.scene.input.ClipboardContent();content.putString(r.message());javafx.scene.input.Clipboard.getSystemClipboard().setContent(content);host.status("Message copied");}});
        host.content(panel(new Label("Automatic delivery requires a configured WhatsApp or SMS service. Drafts are not marked as sent."),new FlowPane(12,12,field("Monthly run date",period),primary("Prepare Reminders",()->attempt(error,()->{LocalDate date=period.getValue();check(date!=null&&!date.isAfter(ShopStore.today()),"Select a current or past monthly run date.");write(()->store.prepareReminders(date),this::reminders);})),open,copy),error,table));
    });}
    private void settings(){load(store::settings,values->{
        TextField name=new TextField(values.getOrDefault("shop.name","Grocery Shop")),phone=new TextField(values.getOrDefault("shop.phone",""));
        CheckBox auto=new CheckBox("Create a daily backup when the app opens");auto.setSelected(!values.getOrDefault("backup.auto","true").equals("false"));
        PasswordField currentPin=new PasswordField(),newPin=new PasswordField();Label pinError=error();
        VBox owner=panel(title("Owner Access"),field("Current PIN (if configured)",currentPin),field("New PIN (6 to 12 digits)",newPin),pinError,primary("Set Owner PIN",()->attempt(pinError,()->{String old=currentPin.getText(),next=newPin.getText();String existing=values.getOrDefault("owner.pin","");write(()->{if(!existing.isBlank()&&!pk.shop.infrastructure.OwnerAccess.verify(old,existing))throw new IllegalArgumentException("The current PIN did not match. Try again.");store.saveSettings(Map.of("owner.pin",pk.shop.infrastructure.OwnerAccess.hash(next)));return null;},this::settings);}))); 
        Label error=error();VBox form=panel(field("Shop name",name),field("Shop contact",phone),auto,new Label("Database: "+store.database().path()),new Label("Automatic WhatsApp/SMS delivery needs a provider account. No delivery service is connected."),error,new FlowPane(10,10,primary("Save Settings",()->attempt(error,()->{check(!name.getText().isBlank(),"Enter the shop name.");String n=name.getText(),p=phone.getText(),backup=Boolean.toString(auto.isSelected());write(()->{store.saveSettings(Map.of("shop.name",n,"shop.phone",p,"backup.auto",backup));return null;},this::settings);})),button("Create Backup",()->{FileChooser choose=new FileChooser();choose.setInitialFileName("shop-"+ShopStore.today()+"-"+System.currentTimeMillis()+".db");var file=choose.showSaveDialog(host.window());if(file!=null)write(()->store.backup(file.toPath()),()->host.status("Backup created"));}),button("Restore Backup",()->{FileChooser choose=new FileChooser();var file=choose.showOpenDialog(host.window());if(file!=null&&confirm("Replace current shop records?","A safety backup will be created before restoring "+file.getName()+".","Restore Backup"))write(()->{store.restore(file.toPath());return null;},()->{cart.clear();formState.clear();host.showStock();});})),new FlowPane(10,10,button("Payment Reminders",this::reminders),button("Configure Packs",this::packSettings),button("Configure AI",this::aiSettings)),new FlowPane(10,10,button("Enable Monthly Preparation",()->{if(confirm("Enable monthly reminder preparation?","Windows will prepare reminder drafts on the first day at 10:00. Delivery requires a separate service.","Enable Monthly Task"))load(()->pk.shop.application.JobRunner.schedule(true),host::status);}),button("Disable Monthly Task",()->{if(confirm("Remove the monthly task?","Reminders will still be prepared when the application opens.","Remove Monthly Task"))load(()->pk.shop.application.JobRunner.schedule(false),host::status);})));host.content(scroll(form));
        form.getChildren().add(owner);
    });}
    private void packSettings(){load(store::products,products->{ComboBox<Product> product=new ComboBox<>(FXCollections.observableArrayList(products));product.setConverter(new javafx.util.StringConverter<>(){public String toString(Product p){return p==null?"":p.name();}public Product fromString(String text){return null;}});TextField label=new TextField("Carton"),quantity=new TextField("12");Label error=error();host.content(panel(field("Product",product),field("Pack name",label),field("Quantity per pack (kg or pieces)",quantity),error,new HBox(10,primary("Save Pack",()->attempt(error,()->{Product p=product.getValue();check(p!=null,"Select a product.");long q=p.unit().toBase(quantity.getText());String name=label.getText();write(()->{store.savePack(p.id(),name,q);return null;},this::settings);})),button("Back to Settings",this::settings))));});}
    private void aiSettings(){load(store::settings,values->{TextField endpoint=new TextField(values.getOrDefault("ai.endpoint","")),model=new TextField(values.getOrDefault("ai.model",""));PasswordField key=new PasswordField();Credentials credentials=new Credentials(store.database().path().getParent());Label error=error();host.content(scroll(panel(field("Chat API endpoint (HTTPS)",endpoint),field("Model",model),field(credentials.has("ai")?"Replacement API key (leave blank to keep)":"API key",key),new Label("The provider must support the chat-completions message format. Keys are protected for this Windows user and excluded from database backups."),error,new HBox(10,primary("Save AI Settings",()->attempt(error,()->{String url=endpoint.getText().strip(),m=model.getText().strip(),secret=key.getText();check(url.startsWith("https://")&&!m.isBlank(),"Enter an HTTPS endpoint and model.");write(()->{credentials.save("ai",secret);store.saveSettings(Map.of("ai.endpoint",url,"ai.model",m));return null;},this::settings);})),button("Back to Settings",this::settings)))));});}
    private void assistance(){load(()->new Object[]{store.settings(),store.report(ShopStore.today().withDayOfMonth(1),ShopStore.today()),store.products()},data->{Map<String,String> config=(Map<String,String>)data[0];Report report=(Report)data[1];List<Product> products=(List<Product>)data[2];Credentials credentials=new Credentials(store.database().path().getParent());
        TextArea question=new TextArea("Summarize this month's sales, expenses and stock issues.");question.setPrefRowCount(3);TextArea answer=new TextArea();answer.setWrapText(true);answer.setPrefRowCount(15);Label error=error(),imageLabel=new Label("No invoice image selected");Path[] image={null};
        String context="Verified month-to-date totals: sales="+Money.format(report.sales())+", returns="+Money.format(report.returns())+", gross profit="+Money.format(report.grossProfit())+", expenses="+Money.format(report.expenses())+". Product catalogue: "+Json.encode(products.stream().map(p->Map.of("id",p.id(),"name",p.name(),"unit",p.unit().symbol(),"stock",p.stockText())).toList());
        Button invoice=button("Select Invoice Image",()->{FileChooser chooser=new FileChooser();chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Invoice images","*.png","*.jpg","*.jpeg"));var file=chooser.showOpenDialog(host.window());if(file!=null){image[0]=file.toPath();imageLabel.setText(file.getName());question.setText("Extract this supplier invoice as JSON only: {\"items\":[{\"productId\":123,\"quantity\":\"1.5\",\"rate\":\"100.00\"}]}. Match only catalogue products with confidence. Quantity and rate must use the catalogue kg or piece unit. Use productId 0 for unknown products; do not invent missing values. A person will review the draft.");}});
        Button ask=primary("Request Assistance",()->attempt(error,()->{String prompt=question.getText();Path upload=image[0];check(credentials.has("ai"),"Configure an AI provider and key in Settings first.");if(upload!=null&&!confirm("Send this invoice image to the AI provider?","The selected image will leave this computer. Review the returned draft before recording a purchase.","Send Invoice Image"))return;error.setText("Request in progress. Billing remains available.");host.external(()->new AiClient().ask(config.getOrDefault("ai.endpoint",""),config.getOrDefault("ai.model",""),credentials.read("ai"),context,prompt,upload),result->{error.setText("");answer.setText(result);},error::setText);}));
        Button importDraft=button("Import Reviewed Items",()->attempt(error,()->{String raw=answer.getText().strip();if(raw.startsWith("```"))raw=raw.substring(raw.indexOf('\n')+1,raw.lastIndexOf("```"));Map<?,?> parsed=(Map<?,?>)Json.parse(raw);List<?> entries=(List<?>)parsed.get("items");check(entries!=null&&!entries.isEmpty()&&entries.size()<=100,"The draft needs 1 to 100 items.");List<CartRow> imported=new ArrayList<>();Set<Long> seen=new HashSet<>();for(Object entry:entries){Map<?,?> row=(Map<?,?>)entry;long id=new java.math.BigDecimal(row.get("productId").toString()).longValueExact();Product p=products.stream().filter(x->x.id()==id&&x.active()).findFirst().orElseThrow(()->new IllegalArgumentException("Match every draft item to an active product before importing."));check(seen.add(id),"Combine duplicate products in the draft first.");long q=p.unit().toBase(row.get("quantity").toString()),rate=Money.parse(row.get("rate").toString());ShopStore.lineAmount(p.unit(),q,rate);imported.add(new CartRow(p,q,rate));}if(!cart.isEmpty()&&!confirm("Replace the current bill draft?","The reviewed invoice items will start a purchase draft.","Replace Draft"))return;cartKind="PURCHASE";formState.clear();cart.setAll(imported);cartToken=UUID.randomUUID().toString();saveCart();transactionPage(true);}));
        host.content(scroll(panel(field("Question or extraction instructions",question),new FlowPane(10,10,invoice,imageLabel,ask),error,field("Reviewable response",answer),new HBox(10,importDraft,button("Back to Reports",this::reports)))));
    });}

    @FunctionalInterface private interface CheckedAction {void run() throws Exception;}
    private void attempt(Label error,CheckedAction action){try{error.setText("");action.run();}catch(Exception e){error.setText(e.getMessage()==null?"Review the entries and try again.":e.getMessage());}}
    private static void check(boolean condition,String message){if(!condition)throw new IllegalArgumentException(message);}
    private boolean confirm(String title,String detail,String action){Alert alert=new Alert(Alert.AlertType.CONFIRMATION);alert.initOwner(host.window());alert.setTitle(title);alert.setHeaderText(title);alert.setContentText(detail);ButtonType accept=new ButtonType(action,ButtonBar.ButtonData.OK_DONE);alert.getButtonTypes().setAll(ButtonType.CANCEL,accept);alert.getDialogPane().getStylesheets().add(getClass().getResource("/pk/shop/theme.css").toExternalForm());return alert.showAndWait().filter(accept::equals).isPresent();}
    private Button button(String text,Runnable action){Button button=new Button(text);button.setOnAction(e->action.run());return button;}
    private Button primary(String text,Runnable action){Button button=button(text,action);button.getStyleClass().add("primary");return button;}
    private Label title(String text){Label label=new Label(text);label.getStyleClass().add("section-title");return label;}
    private Label error(){Label label=new Label();label.setWrapText(true);label.getStyleClass().add("error");return label;}
    private VBox field(String text,Node input){Label label=new Label(text);label.setLabelFor(input);return new VBox(6,label,input);}
    private VBox panel(Node...nodes){VBox box=new VBox(16,nodes);box.getStyleClass().add("surface");for(Node node:nodes){if(node instanceof TableView<?>)VBox.setVgrow(node,Priority.ALWAYS);if(node instanceof Label label){label.setWrapText(true);label.setMaxWidth(Double.MAX_VALUE);}}return box;}
    private ScrollPane scroll(Node node){ScrollPane pane=new ScrollPane(node);pane.setFitToWidth(true);return pane;}
    private ComboBox<String> select(String...values){ComboBox<String> box=new ComboBox<>(FXCollections.observableArrayList(values));box.setValue(values[0]);return box;}
    private <T>TableView<T> table(Collection<T> rows){return table(FXCollections.observableArrayList(rows));}
    private <T>TableView<T> table(ObservableList<T> rows){TableView<T> table=new TableView<>(rows);table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);table.setPlaceholder(new Label("No records to display."));table.setPrefHeight(370);return table;}
    private <T>void col(TableView<T> table,String name,Function<T,String> value){TableColumn<T,String> column=new TableColumn<>(name);column.setCellValueFactory(row->new ReadOnlyStringWrapper(value.apply(row.getValue())));column.setPrefWidth(160);table.getColumns().add(column);}
}
