package pk.shop.application;

import pk.shop.domain.*;
import pk.shop.infrastructure.*;
import java.math.*;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Transactional local shop operations. All amounts are paisa, quantities are base units. */
public final class ShopStore {
    public record Party(long id,String kind,String name,String phone,String address,String whatsapp,boolean reminders,long limit,long balance) {
        @Override public String toString(){return name + (phone.isBlank()?"":" — "+phone);}
    }
    public record CartItem(long productId,long quantity,long rate,String batch,LocalDate expiry){public CartItem(long productId,long quantity,long rate){this(productId,quantity,rate,"",null);}}
    public record Pack(long productId,String label,long baseQuantity){ }
    public record Batch(long id,long productId,String name,String label,String expiry,long remaining,Unit unit){ }
    public record Document(long id,String kind,Long partyId,String party,String date,long total,long cash,long digital,String note){
        public String number(){return switch(kind){case "SALE"->"S";case "PURCHASE"->"P";case "SALE_RETURN"->"SR";default->"PR";}+String.format("-%06d",id);}
        @Override public String toString(){return number()+" | "+date+" | "+(party==null?"Walk-in":party)+" | "+Money.format(total);}
    }
    public record Line(long id,long productId,String name,Unit unit,long quantity,long rate,long cost,long amount,long returned){
        public long available(){return quantity-returned;}
        @Override public String toString(){return name+" — "+unit.amount(available())+" "+unit.symbol()+" returnable";}
    }
    public record LedgerRow(String date,String description,long change,long balance){ }
    public record CashRow(String date,String description,String category,String method,long amount){ }
    public record CashSession(long id,long opening,long expected,String opened){ }
    public record Notice(String issue,String category,String title,String detail,boolean read,boolean resolved){ }
    public record Reminder(long id,long partyId,String name,String phone,String channel,String status,long amount,String message){ }
    public record Report(long sales,long purchases,long returns,long grossProfit,long expenses,long cash,long digital,long receivable,long payable){ }
    public record DashboardData(long todaySales,long todayReturns,long todayNetSales,long todayCash,long todayDigital,long drawerCash,int billsCount,List<Document> recentSales,List<Product> lowStock,int alertCount){ }
    private final Database db;
    public ShopStore(Database db){this.db=db;}
    public Database database(){return db;}
    private interface Work<T>{T apply(Connection c)throws Exception;}
    private <T>T transaction(Work<T> work)throws Exception{
        try(var c=db.open()){c.setAutoCommit(false);try{T result=work.apply(c);c.commit();return result;}catch(Exception e){c.rollback();throw e;}}
    }
    public static LocalDate today(){return LocalDate.now(ZoneId.of("Asia/Karachi"));}
    private void require(boolean condition,String message){if(!condition)throw new IllegalArgumentException(message);}
    public List<Product> products()throws Exception{return new ProductRepository(db).all();}

    public List<Party> parties(String kind)throws Exception{
        try(var c=db.open();var s=c.prepareStatement("SELECT p.*,COALESCE((SELECT SUM(delta) FROM ledger WHERE party_id=p.id),0) balance FROM parties p WHERE kind=? ORDER BY name,id")){
            s.setString(1,kind);List<Party> result=new ArrayList<>();try(var r=s.executeQuery()){while(r.next())result.add(party(r));}return result;
        }
    }
    private Party party(ResultSet r)throws Exception{return new Party(r.getLong("id"),r.getString("kind"),r.getString("name"),r.getString("phone"),r.getString("address"),r.getString("whatsapp"),r.getBoolean("reminders"),r.getLong("credit_limit"),r.getLong("balance"));}
    public long saveParty(Long id,String kind,String name,String phone,String address,String whatsapp,boolean reminders,long limit,long opening,LocalDate age)throws Exception{
        require(Set.of("CUSTOMER","SUPPLIER").contains(kind),"Select an account type.");require(name!=null&&!name.isBlank()&&name.length()<=120,"Enter an account name of up to 120 characters.");
        require(phone!=null&&phone.matches("[+0-9 ()-]{0,25}"),"Enter a valid phone number.");require(Set.of("YES","NO","UNKNOWN").contains(whatsapp),"Select WhatsApp availability.");require(limit>=0,"Credit limit cannot be negative.");
        require(!reminders||!phone.isBlank(),"Enter a phone number before enabling reminders.");
        return transaction(c->{
            if(id!=null){execute(c,"UPDATE parties SET name=?,phone=?,address=?,whatsapp=?,reminders=?,credit_limit=? WHERE id=? AND kind=?",name.strip(),phone.strip(),address,whatsapp,reminders,limit,id,kind);return id;}
            long next=insert(c,"INSERT INTO parties(kind,name,phone,address,whatsapp,reminders,credit_limit) VALUES(?,?,?,?,?,?,?)",kind,name.strip(),phone.strip(),address,whatsapp,reminders,limit);
            if(opening!=0){require(age!=null&&!age.isAfter(today()),"Select a valid opening balance date.");ledger(c,next,null,"Opening balance",opening,age,null);if(opening>0)execute(c,"INSERT INTO open_items(party_id,business_date,remaining) VALUES(?,?,?)",next,age.toString(),opening);}
            return next;
        });
    }
    private long balance(Connection c,long id)throws Exception{return scalar(c,"SELECT COALESCE(SUM(delta),0) FROM ledger WHERE party_id=?",id);}
    private void checkParty(Connection c,Long id,String kind)throws Exception{
        if(id==null){require(kind.equals("CUSTOMER"),"Select a supplier.");return;}
        require(scalar(c,"SELECT COUNT(*) FROM parties WHERE id=? AND kind=?",id,kind)==1,"Select a valid "+kind.toLowerCase(Locale.ROOT)+" account.");
    }
    public static long lineAmount(Unit unit,long quantity,long rate){
        if(quantity<=0||quantity>1_000_000_000L||rate<0||rate>100_000_000_000L)throw new IllegalArgumentException("Enter a positive quantity and valid rate.");
        return BigDecimal.valueOf(rate).multiply(BigDecimal.valueOf(quantity)).divide(BigDecimal.valueOf(unit==Unit.KILOGRAM?1000:1),0,RoundingMode.HALF_UP).longValueExact();
    }
    public long post(String token,String kind,Long partyId,List<CartItem> items,long cash,long digital,long discount,String reference,String note)throws Exception{
        require(Set.of("SALE","PURCHASE").contains(kind),"Select a valid transaction type.");require(token!=null&&!token.isBlank(),"Transaction reference is missing.");
        require(!items.isEmpty(),"Add at least one product.");require(cash>=0&&digital>=0&&discount>=0,"Amounts cannot be negative.");
        return transaction(c->{
            long existing=scalar(c,"SELECT COALESCE(MAX(id),0) FROM documents WHERE token=?",token);if(existing!=0)return existing;
            checkParty(c,partyId,kind.equals("SALE")?"CUSTOMER":"SUPPLIER");
            require(kind.equals("SALE")||reference.isBlank()||scalar(c,"SELECT COUNT(*) FROM documents WHERE kind='PURCHASE' AND party_id=? AND invoice_ref=?",partyId,reference)==0,"This supplier invoice has already been recorded.");
            List<Product> selected=new ArrayList<>();Set<Long> seen=new HashSet<>();long subtotal=0;
            for(CartItem item:items){require(seen.add(item.productId()),"Combine duplicate product lines before saving.");Product p=product(c,item.productId());require(p.active(),"Reactivate "+p.name()+" before using it.");if(kind.equals("SALE"))require(p.stockBase()>=item.quantity(),"Insufficient stock for "+p.name()+".");subtotal=Math.addExact(subtotal,lineAmount(p.unit(),item.quantity(),item.rate()));selected.add(p);}
            require(discount<=subtotal,"Discount cannot exceed the bill total.");long total=subtotal-discount;long paid=Math.addExact(cash,digital);require(paid<=total,"Applied payment cannot exceed the bill. Record cash change separately.");
            require(partyId!=null||paid==total,"Select a customer for a credit sale.");
            if(kind.equals("SALE")&&partyId!=null){long limit=scalar(c,"SELECT credit_limit FROM parties WHERE id=?",partyId);if(limit>0)require(balance(c,partyId)+total-paid<=limit,"This sale exceeds the customer's credit limit.");}
            long id=insert(c,"INSERT INTO documents(token,kind,party_id,business_date,total,discount,cash,digital,invoice_ref,note) VALUES(?,?,?,?,?,?,?,?,?,?)",token,kind,partyId,today().toString(),total,discount,cash,digital,reference,note);
            long remainingDiscount=discount,remainingGross=subtotal;
            for(int i=0;i<items.size();i++){
                CartItem item=items.get(i);Product p=selected.get(i);long gross=lineAmount(p.unit(),item.quantity(),item.rate());
                long share=i==items.size()-1?remainingDiscount:(remainingGross==0?0:BigDecimal.valueOf(remainingDiscount).multiply(BigDecimal.valueOf(gross)).divide(BigDecimal.valueOf(remainingGross),0,RoundingMode.HALF_UP).longValueExact());
                remainingDiscount-=share;remainingGross-=gross;
                long line=insert(c,"INSERT INTO document_lines(document_id,product_id,name,unit,quantity,rate,cost,amount) VALUES(?,?,?,?,?,?,?,?)",id,p.id(),p.name(),p.unit().name(),item.quantity(),item.rate(),p.purchasePrice(),gross-share);
                if(kind.equals("SALE"))consumeBatches(c,p.id(),item.quantity(),line,false);
                else{require(item.expiry()==null||!item.expiry().isBefore(today()),"Purchase expiry cannot be in the past.");execute(c,"INSERT INTO batches(product_id,purchase_line,label,expiry,remaining) VALUES(?,?,?,?,?)",p.id(),line,item.batch(),item.expiry()==null?null:item.expiry().toString(),item.quantity());}
                long delta=kind.equals("SALE")?-item.quantity():item.quantity();
                long nextStock=Math.addExact(p.stockBase(),delta);require(nextStock<=1_000_000_000L,"Stock exceeds the supported quantity.");
                if(kind.equals("PURCHASE")){
                    long cost=BigDecimal.valueOf(p.purchasePrice()).multiply(BigDecimal.valueOf(p.stockBase())).add(BigDecimal.valueOf(gross-share).multiply(BigDecimal.valueOf(p.unit()==Unit.KILOGRAM?1000:1))).divide(BigDecimal.valueOf(nextStock),0,RoundingMode.HALF_UP).longValueExact();
                    execute(c,"UPDATE products SET stock_base=?,purchase_price=? WHERE id=?",nextStock,cost,p.id());
                }else execute(c,"UPDATE products SET stock_base=? WHERE id=?",nextStock,p.id());
                move(c,p.id(),delta,kind,kind+" #"+id);
            }
            if(partyId!=null){
                long previous=balance(c,partyId);ledger(c,partyId,id,kind+" #"+id,total-paid,today(),null);
                long due=Math.max(0,total-paid+Math.min(0,previous));if(due>0)execute(c,"INSERT INTO open_items(party_id,document_id,business_date,remaining) VALUES(?,?,?,?)",partyId,id,today().toString(),due);
            }
            int sign=kind.equals("SALE")?1:-1;cash(c,kind+" #"+id,kind,"CASH",cash*sign,id,null);cash(c,kind+" #"+id,kind,"DIGITAL",digital*sign,id,null);
            return id;
        });
    }
    public void payment(String token,long partyId,long amount,String method,String note)throws Exception{
        require(amount>0&&amount<=100_000_000_000L,"Enter a positive payment within the supported range.");checkMethod(method);
        transaction(c->{if(scalar(c,"SELECT COUNT(*) FROM ledger WHERE token=?",token)>0)return null;
            String kind=text(c,"SELECT kind FROM parties WHERE id=?",partyId);require(!kind.isBlank(),"Select an account.");
            ledger(c,partyId,null,"Payment"+(note.isBlank()?"":" — "+note),-amount,today(),token);allocate(c,partyId,amount,null);
            cash(c,"Payment: "+text(c,"SELECT name FROM parties WHERE id=?",partyId),"PAYMENT",method,kind.equals("CUSTOMER")?amount:-amount,null,token);return null;});
    }
    private long allocate(Connection c,long partyId,long amount,Long preferred)throws Exception{
        long remaining=amount;
        try(var s=c.prepareStatement("SELECT id,remaining FROM open_items WHERE party_id=? AND remaining>0 ORDER BY CASE WHEN document_id=? THEN 0 ELSE 1 END,business_date,id")){
            s.setLong(1,partyId);if(preferred==null)s.setNull(2,Types.BIGINT);else s.setLong(2,preferred);
            List<long[]> dues=new ArrayList<>();try(var r=s.executeQuery()){while(r.next())dues.add(new long[]{r.getLong(1),r.getLong(2)});}
            for(long[] due:dues){long used=Math.min(remaining,due[1]);execute(c,"UPDATE open_items SET remaining=remaining-? WHERE id=?",used,due[0]);remaining-=used;if(remaining==0)break;}
        }return amount-remaining;
    }
    public List<Document> documents(String kind)throws Exception{
        try(var c=db.open();var s=c.prepareStatement("SELECT d.*,p.name party FROM documents d LEFT JOIN parties p ON p.id=d.party_id WHERE (?='' OR d.kind=?) ORDER BY d.id DESC")){
            s.setString(1,kind);s.setString(2,kind);List<Document> rows=new ArrayList<>();try(var r=s.executeQuery()){while(r.next())rows.add(document(r));}return rows;
        }
    }
    private Document document(ResultSet r)throws Exception{long party=r.getLong("party_id");Long partyId=r.wasNull()?null:party;return new Document(r.getLong("id"),r.getString("kind"),partyId,r.getString("party"),r.getString("business_date"),r.getLong("total"),r.getLong("cash"),r.getLong("digital"),r.getString("note"));}
    private Document document(Connection c,long id)throws Exception{
        try(var s=c.prepareStatement("SELECT d.*,p.name party FROM documents d LEFT JOIN parties p ON p.id=d.party_id WHERE d.id=?")){s.setLong(1,id);try(var r=s.executeQuery()){require(r.next(),"Bill not found.");return document(r);}}
    }
    public List<Line> lines(long documentId)throws Exception{try(var c=db.open()){return lines(c,documentId);}}
    private List<Line> lines(Connection c,long documentId)throws Exception{
        try(var s=c.prepareStatement("SELECT l.*,COALESCE((SELECT SUM(quantity) FROM document_lines WHERE original_line=l.id),0) returned FROM document_lines l WHERE document_id=? ORDER BY l.id")){
            s.setLong(1,documentId);List<Line> rows=new ArrayList<>();try(var r=s.executeQuery()){while(r.next())rows.add(new Line(r.getLong("id"),r.getLong("product_id"),r.getString("name"),Unit.valueOf(r.getString("unit")),r.getLong("quantity"),r.getLong("rate"),r.getLong("cost"),r.getLong("amount"),r.getLong("returned")));}return rows;
        }
    }
    public long returnItem(String token,long docId,long lineId,long quantity,boolean saleable,String settlement,String reason)throws Exception{
        require(quantity>0,"Enter a positive return quantity.");require(!reason.isBlank(),"Enter a return reason.");require(Set.of("ACCOUNT","CASH","DIGITAL").contains(settlement),"Select a settlement method.");
        return transaction(c->{
            long existing=scalar(c,"SELECT COALESCE(MAX(id),0) FROM documents WHERE token=?",token);if(existing>0)return existing;
            Document original=document(c,docId);require(original.kind().equals("SALE")||original.kind().equals("PURCHASE"),"Select an original sale or purchase.");
            Line line=lines(c,docId).stream().filter(l->l.id()==lineId).findFirst().orElseThrow(()->new IllegalArgumentException("Select an item from this bill."));
            require(quantity<=line.available(),"Return quantity exceeds the amount remaining on the original bill.");
            long already=scalar(c,"SELECT COALESCE(SUM(amount),0) FROM document_lines WHERE original_line=?",line.id());
            long amount=quantity==line.available()?line.amount()-already:BigDecimal.valueOf(line.amount()).multiply(BigDecimal.valueOf(quantity)).divide(BigDecimal.valueOf(line.quantity()),0,RoundingMode.HALF_UP).longValueExact();
            amount=Math.min(amount,line.amount()-already);
            boolean sale=original.kind().equals("SALE");String kind=sale?"SALE_RETURN":"PURCHASE_RETURN";
            Product p=product(c,line.productId());long delta=sale?(saleable?quantity:0):-quantity;require(p.stockBase()+delta>=0,"Not enough stock to return to the supplier.");
            require(original.partyId()!=null||!settlement.equals("ACCOUNT"),"Walk-in returns require a cash or digital refund.");
            long refund=amount;
            if(original.partyId()!=null){long applied=allocate(c,original.partyId(),amount,docId);refund=settlement.equals("ACCOUNT")?0:amount-applied;}
            long cash=settlement.equals("CASH")?refund:0,digital=settlement.equals("DIGITAL")?refund:0;
            long id=insert(c,"INSERT INTO documents(token,kind,party_id,reference_id,business_date,total,cash,digital,note) VALUES(?,?,?,?,?,?,?,?,?)",token,kind,original.partyId(),docId,today().toString(),amount,cash,digital,reason);
            long returnLine=insert(c,"INSERT INTO document_lines(document_id,product_id,name,unit,quantity,rate,cost,amount,original_line,saleable) VALUES(?,?,?,?,?,?,?,?,?,?)",id,p.id(),line.name(),line.unit().name(),quantity,line.rate(),line.cost(),amount,line.id(),saleable);
            if(sale&&saleable)restoreBatches(c,line.id(),returnLine,quantity);
            if(!sale)consumeBatches(c,p.id(),quantity,returnLine,true);
            execute(c,"UPDATE products SET stock_base=stock_base+? WHERE id=?",delta,p.id());move(c,p.id(),delta,kind,reason+" (#"+id+")");
            if(!sale){long next=p.stockBase()-quantity;long factor=p.unit()==Unit.KILOGRAM?1000:1;long cost=next==0?0:BigDecimal.valueOf(p.purchasePrice()).multiply(BigDecimal.valueOf(p.stockBase())).subtract(BigDecimal.valueOf(amount).multiply(BigDecimal.valueOf(factor))).max(BigDecimal.ZERO).divide(BigDecimal.valueOf(next),0,RoundingMode.HALF_UP).longValueExact();execute(c,"UPDATE products SET purchase_price=? WHERE id=?",cost,p.id());}
            if(original.partyId()!=null)ledger(c,original.partyId(),id,kind+" #"+id,-amount+refund,today(),null);
            int sign=sale?-1:1;cash(c,kind+" #"+id,kind,"CASH",cash*sign,id,null);cash(c,kind+" #"+id,kind,"DIGITAL",digital*sign,id,null);return id;
        });
    }
    public List<LedgerRow> ledger(long id)throws Exception{
        try(var c=db.open();var s=c.prepareStatement("SELECT * FROM ledger WHERE party_id=? ORDER BY id")){s.setLong(1,id);List<LedgerRow> rows=new ArrayList<>();long total=0;try(var r=s.executeQuery()){while(r.next()){total+=r.getLong("delta");rows.add(new LedgerRow(r.getString("business_date"),r.getString("description"),r.getLong("delta"),total));}}return rows;}
    }
    public void recordCash(String token,String category,long amount,String method,String description)throws Exception{
        require(Set.of("EXPENSE","WITHDRAWAL","CASH_ADDED").contains(category),"Select a cash entry type.");require(amount>0&&amount<=100_000_000_000L,"Enter a positive amount.");require(!description.isBlank(),"Enter a description.");checkMethod(method);
        transaction(c->{if(scalar(c,"SELECT COUNT(*) FROM cash_entries WHERE token=?",token)>0)return null;cash(c,description,category,method,category.equals("CASH_ADDED")?amount:-amount,null,token);return null;});
    }
    public List<CashRow> cashHistory()throws Exception{
        try(var c=db.open();var s=c.createStatement();var r=s.executeQuery("SELECT * FROM cash_entries ORDER BY id DESC")){List<CashRow> rows=new ArrayList<>();while(r.next())rows.add(new CashRow(r.getString("business_date"),r.getString("description"),r.getString("category"),r.getString("method"),r.getLong("amount")));return rows;}
    }
    public CashSession cashSession()throws Exception{try(var c=db.open()){return session(c);}}
    private CashSession session(Connection c)throws Exception{
        try(var s=c.createStatement();var r=s.executeQuery("SELECT *,opening+COALESCE((SELECT SUM(amount) FROM cash_entries WHERE method='CASH' AND id>start_entry),0) expected_now FROM cash_sessions WHERE closed_at IS NULL")){
            return r.next()?new CashSession(r.getLong("id"),r.getLong("opening"),r.getLong("expected_now"),r.getString("opened_at")):null;}
    }
    public void openCash(long opening)throws Exception{
        require(opening>=0,"Opening cash cannot be negative.");transaction(c->{require(session(c)==null,"Close the current cash session first.");execute(c,"INSERT INTO cash_sessions(start_entry,opening) VALUES((SELECT COALESCE(MAX(id),0) FROM cash_entries),?)",opening);return null;});
    }
    public void closeCash(long id,long actual,String note)throws Exception{
        require(actual>=0,"Actual cash cannot be negative.");transaction(c->{CashSession open=session(c);require(open!=null&&open.id()==id,"This cash session is no longer open. Refresh accounts.");execute(c,"UPDATE cash_sessions SET closed_at=CURRENT_TIMESTAMP,expected=?,actual=?,note=? WHERE id=?",open.expected(),actual,note,id);return null;});
    }
    public Report report(LocalDate from,LocalDate to)throws Exception{
        require(!to.isBefore(from),"End date must be on or after the start date.");try(var c=db.open()){
            long sales=scalar(c,"SELECT COALESCE(SUM(total),0) FROM documents WHERE kind='SALE' AND business_date BETWEEN ? AND ?",from.toString(),to.toString());
            long purchases=scalar(c,"SELECT COALESCE(SUM(total),0) FROM documents WHERE kind='PURCHASE' AND business_date BETWEEN ? AND ?",from.toString(),to.toString());
            long returns=scalar(c,"SELECT COALESCE(SUM(total),0) FROM documents WHERE kind='SALE_RETURN' AND business_date BETWEEN ? AND ?",from.toString(),to.toString());
            long costs=0,returnedCost=0;
            try(var s=c.prepareStatement("SELECT l.*,d.kind FROM document_lines l JOIN documents d ON d.id=l.document_id WHERE d.kind IN ('SALE','SALE_RETURN') AND d.business_date BETWEEN ? AND ?")){
                s.setString(1,from.toString());s.setString(2,to.toString());try(var r=s.executeQuery()){while(r.next()){long cost=lineAmount(Unit.valueOf(r.getString("unit")),r.getLong("quantity"),r.getLong("cost"));if(r.getString("kind").equals("SALE"))costs+=cost;else if(r.getBoolean("saleable"))returnedCost+=cost;}}
            }
            long expenses=-scalar(c,"SELECT COALESCE(SUM(amount),0) FROM cash_entries WHERE category='EXPENSE' AND business_date BETWEEN ? AND ?",from.toString(),to.toString());
            return new Report(sales,purchases,returns,sales-returns-costs+returnedCost,expenses,scalar(c,"SELECT COALESCE(SUM(amount),0) FROM cash_entries WHERE method='CASH' AND business_date BETWEEN ? AND ?",from.toString(),to.toString()),scalar(c,"SELECT COALESCE(SUM(amount),0) FROM cash_entries WHERE method='DIGITAL' AND business_date BETWEEN ? AND ?",from.toString(),to.toString()),outstanding(c,"CUSTOMER"),outstanding(c,"SUPPLIER"));
        }
    }
    private long outstanding(Connection c,String kind)throws Exception{return scalar(c,"SELECT COALESCE(SUM(balance),0) FROM (SELECT SUM(l.delta) balance FROM ledger l JOIN parties p ON p.id=l.party_id WHERE p.kind=? GROUP BY p.id HAVING SUM(l.delta)>0)",kind);}
    public DashboardData dashboard()throws Exception{
        LocalDate today=today();
        Report r=report(today,today);
        List<Document> allDocs=documents("SALE");
        List<Document> todaySales=allDocs.stream().filter(d->d.date().equals(today.toString())).toList();
        List<Product> prods=products();
        List<Product> lowStock=prods.stream().filter(p->p.active()&&p.stockBase()<=p.minimumBase()).toList();
        CashSession sess=cashSession();
        long drawer=sess==null?r.cash():sess.expected();
        int alertCount=(int)notices(false).stream().filter(n->!n.read()).count();
        return new DashboardData(r.sales(),r.returns(),r.sales()-r.returns(),r.cash(),r.digital(),drawer,todaySales.size(),todaySales.stream().limit(8).toList(),lowStock.stream().limit(8).toList(),alertCount);
    }

    public Map<String,String> settings()throws Exception{try(var c=db.open();var s=c.createStatement();var r=s.executeQuery("SELECT * FROM settings")){Map<String,String> map=new HashMap<>();while(r.next())map.put(r.getString(1),r.getString(2));return map;}}
    public void saveSettings(Map<String,String> values)throws Exception{transaction(c->{for(var e:values.entrySet())execute(c,"INSERT INTO settings(key,value) VALUES(?,?) ON CONFLICT(key) DO UPDATE SET value=excluded.value",e.getKey(),e.getValue());return null;});}
    public void saveDraft(String key,String value)throws Exception{try(var c=db.open()){execute(c,"INSERT INTO drafts(key,value) VALUES(?,?) ON CONFLICT(key) DO UPDATE SET value=excluded.value,updated_at=CURRENT_TIMESTAMP",key,value);}}
    public String draft(String key)throws Exception{try(var c=db.open()){return text(c,"SELECT value FROM drafts WHERE key=?",key);}}
    public Path backup(Path destination)throws Exception{
        Path output=destination.toAbsolutePath();require(!Files.exists(output),"Choose a new backup filename.");Files.createDirectories(output.getParent());
        try(var c=db.open();var s=c.createStatement()){s.execute("VACUUM INTO '"+output.toString().replace("'","''")+"'");}return output;
    }
    public void restore(Path source)throws Exception{
        require(Files.isRegularFile(source),"Select an existing database backup.");
        try(var c=DriverManager.getConnection("jdbc:sqlite:"+source.toAbsolutePath());var s=c.createStatement();var r=s.executeQuery("PRAGMA integrity_check")){require(r.next()&&r.getString(1).equals("ok"),"This backup did not pass integrity checks.");}
        require(!Files.isSameFile(source,db.path()),"Select a backup, not the active database.");
        try(var c=DriverManager.getConnection("jdbc:sqlite:"+source.toAbsolutePath());var s=c.createStatement();var r=s.executeQuery("PRAGMA user_version")){require(r.next()&&r.getInt(1)>=2&&r.getInt(1)<=4,"Select a compatible shop backup.");}
        try(var c=DriverManager.getConnection("jdbc:sqlite:"+source.toAbsolutePath())){require(scalar(c,"SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name IN ('products','documents','document_lines','ledger','open_items','cash_entries','parties','settings')")==8,"The selected file is not a complete shop backup.");try(var s=c.createStatement();var r=s.executeQuery("PRAGMA foreign_key_check")){require(!r.next(),"The backup contains broken record references.");}}
        backup(db.path().resolveSibling("before-restore-"+System.currentTimeMillis()+".db"));Path staged=db.path().resolveSibling("restore-"+UUID.randomUUID()+".db");Files.copy(source,staged);try{Files.move(staged,db.path(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(staged,db.path(),StandardCopyOption.REPLACE_EXISTING);}db.initialize();
    }
    public void refreshNotices()throws Exception{
        transaction(c->{Set<String> active=new HashSet<>();
            for(Product p:new ProductRepository(db).all())if(p.active()&&p.stockBase()<=p.minimumBase()){String key="stock:"+p.id();active.add(key);notice(c,key,"STOCK",p.name()+": "+p.status(),p.stockText()+" available; minimum "+p.minimumText());}
            for(Product p:new ProductRepository(db).all())if(p.active()&&p.stockBase()>p.minimumBase()){
                String first=text(c,"SELECT COALESCE(MIN(d.business_date),'') FROM document_lines l JOIN documents d ON d.id=l.document_id WHERE l.product_id=? AND d.kind='SALE'",p.id());
                if(!first.isBlank()&&!LocalDate.parse(first).isAfter(today().minusDays(7))){long consumed=scalar(c,"SELECT COALESCE(SUM(CASE WHEN d.kind='SALE' THEN l.quantity ELSE -l.quantity END),0) FROM document_lines l JOIN documents d ON d.id=l.document_id WHERE l.product_id=? AND d.kind IN ('SALE','SALE_RETURN') AND d.business_date>=?",p.id(),today().minusDays(29).toString());long days=Math.min(30,java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(first),today())+1);if(consumed>0){long remainingDays=(long)Math.ceil((double)p.stockBase()*days/consumed);if(remainingDays<=3){String key="forecast:"+p.id();active.add(key);notice(c,key,"STOCK",p.name()+": estimated "+remainingDays+" days left","Estimate from "+days+" days of net sales. Current stock: "+p.stockText());}}}
            }
            for(Batch b:batches())if(b.remaining()>0&&b.expiry()!=null&&!LocalDate.parse(b.expiry()).isAfter(today().plusDays(14))){String key="expiry:"+b.id();active.add(key);notice(c,key,"EXPIRY",b.name()+": "+(LocalDate.parse(b.expiry()).isBefore(today())?"expired":"expiry approaching"),b.unit().amount(b.remaining())+" "+b.unit().symbol()+"; expiry "+b.expiry());}
            for(Party p:parties("CUSTOMER"))if(p.limit()>0&&p.balance()>p.limit()){String key="limit:"+p.id();active.add(key);notice(c,key,"CREDIT",p.name()+": credit limit exceeded",Money.format(p.balance()));}
            for(Party p:parties("CUSTOMER")){long aged=scalar(c,"SELECT COALESCE(SUM(remaining),0) FROM open_items WHERE party_id=? AND business_date<=?",p.id(),today().minusMonths(1).toString());if(aged>0){String key="debt:"+p.id();active.add(key);notice(c,key,"CREDIT",p.name()+": overdue balance",Money.format(aged)+" at least one calendar month old");}}
            List<String> old=new ArrayList<>();try(var s=c.createStatement();var r=s.executeQuery("SELECT issue FROM notices WHERE category IN ('STOCK','CREDIT','EXPIRY') AND resolved=0")){while(r.next())old.add(r.getString(1));}
            for(String key:old)if(!active.contains(key))execute(c,"UPDATE notices SET resolved=1,updated_at=CURRENT_TIMESTAMP WHERE issue=?",key);return null;
        });
    }
    private void notice(Connection c,String issue,String category,String title,String detail)throws Exception{
        execute(c,"INSERT INTO notices(issue,category,title,detail) VALUES(?,?,?,?) ON CONFLICT(issue) DO UPDATE SET title=excluded.title,detail=excluded.detail,read=CASE WHEN notices.resolved=1 OR notices.title<>excluded.title OR notices.detail<>excluded.detail THEN 0 ELSE notices.read END,resolved=0,updated_at=CURRENT_TIMESTAMP",issue,category,title,detail);
    }
    public List<Notice> notices(boolean includeResolved)throws Exception{
        refreshNotices();try(var c=db.open();var s=c.prepareStatement("SELECT * FROM notices WHERE (? OR resolved=0) ORDER BY read,updated_at DESC")){s.setBoolean(1,includeResolved);List<Notice> list=new ArrayList<>();try(var r=s.executeQuery()){while(r.next())list.add(new Notice(r.getString("issue"),r.getString("category"),r.getString("title"),r.getString("detail"),r.getBoolean("read"),r.getBoolean("resolved")));}return list;}
    }
    public void markRead(String issue)throws Exception{try(var c=db.open()){execute(c,"UPDATE notices SET read=1 WHERE issue=?",issue);}}
    public int prepareReminders(LocalDate run)throws Exception{
        require(run.getDayOfMonth()==1,"Select the first day of a month for the reminder run.");
        return transaction(c->{int count=0;for(Party p:parties("CUSTOMER")){
            if(!p.reminders()||p.phone().isBlank()||p.balance()<=0)continue;
            long eligible=scalar(c,"SELECT COALESCE(SUM(remaining),0) FROM open_items WHERE party_id=? AND business_date<=?",p.id(),run.minusMonths(1).toString());if(eligible<=0)continue;
            String channel=p.whatsapp().equals("YES")?"WHATSAPP":p.whatsapp().equals("NO")?"SMS":"REVIEW";
            String message=settings().getOrDefault("shop.name","Grocery Shop")+": Dear "+p.name()+", your outstanding amount at least one month old is "+Money.format(eligible)+" as of "+run+". Please contact the shop to arrange payment.";
            execute(c,"INSERT INTO reminder_jobs(party_id,period,amount,channel,status,message) VALUES(?,?,?,?,?,?) ON CONFLICT(party_id,period) DO UPDATE SET amount=excluded.amount,message=excluded.message,channel=excluded.channel WHERE reminder_jobs.status IN ('READY','REVIEW')",p.id(),run.toString(),eligible,channel,channel.equals("REVIEW")?"REVIEW":"READY",message);count++;
        }return count;});
    }
    public List<Reminder> reminders()throws Exception{
        transaction(c->{List<Object[]> jobs=new ArrayList<>();try(var s=c.createStatement();var r=s.executeQuery("SELECT j.*,p.name,p.phone,p.reminders,p.whatsapp FROM reminder_jobs j JOIN parties p ON p.id=j.party_id WHERE status IN ('READY','REVIEW')")){while(r.next())jobs.add(new Object[]{r.getLong("id"),r.getLong("party_id"),r.getString("period"),r.getString("name"),r.getString("phone"),r.getBoolean("reminders"),r.getString("whatsapp")});}
            for(Object[] job:jobs){long amount=scalar(c,"SELECT COALESCE(SUM(remaining),0) FROM open_items WHERE party_id=? AND business_date<=?",job[1],LocalDate.parse((String)job[2]).minusMonths(1).toString());String channel=job[6].equals("YES")?"WHATSAPP":job[6].equals("NO")?"SMS":"REVIEW";String state=amount==0||!(boolean)job[5]?"CANCELLED":((String)job[4]).isBlank()||channel.equals("REVIEW")?"REVIEW":"READY";String message=settings().getOrDefault("shop.name","Grocery Shop")+": Dear "+job[3]+", your outstanding amount at least one month old is "+Money.format(amount)+" as of "+job[2]+". Please contact the shop to arrange payment.";execute(c,"UPDATE reminder_jobs SET amount=?,status=?,channel=?,message=? WHERE id=?",amount,state,channel,message,job[0]);}return null;});
        try(var c=db.open();var s=c.createStatement();var r=s.executeQuery("SELECT j.*,p.name,p.phone FROM reminder_jobs j JOIN parties p ON p.id=j.party_id ORDER BY j.id DESC")){List<Reminder> rows=new ArrayList<>();while(r.next())rows.add(new Reminder(r.getLong("id"),r.getLong("party_id"),r.getString("name"),r.getString("phone"),r.getString("channel"),r.getString("status"),r.getLong("amount"),r.getString("message")));return rows;}
    }
    public Reminder reminder(long id)throws Exception{Reminder r=reminders().stream().filter(job->job.id()==id).findFirst().orElseThrow(()->new IllegalArgumentException("Reminder not found."));require(r.status().equals("READY"),"This reminder is no longer ready. Refresh the reminder list.");return r;}
    public String receipt(long id)throws Exception{
        try(var c=db.open()){
            Document d=document(c,id);Map<String,String> config=settings();StringBuilder b=new StringBuilder(config.getOrDefault("shop.name","Grocery Shop")).append('\n').append(config.getOrDefault("shop.phone","")).append("\n\n").append(d.number()).append("   ").append(d.date()).append('\n').append(d.party()==null?"Walk-in":d.party()).append("\n--------------------------------\n");
            for(Line l:lines(c,id))b.append(l.name()).append('\n').append(l.unit().amount(l.quantity())).append(' ').append(l.unit().symbol()).append(" x ").append(Money.format(l.rate())).append("   ").append(Money.format(l.amount())).append('\n');
            b.append("--------------------------------\nTotal: ").append(Money.format(d.total())).append("\nCash: ").append(Money.format(d.cash())).append("\nDigital: ").append(Money.format(d.digital())).append("\nUnpaid on bill: ").append(Money.format(d.total()-d.cash()-d.digital())).append('\n');
            return b.append("================================\n   Thank you for your visit!\n   Bika maal 3 din me tabdeel\n      hoga (Receipt lazmi hai)\n================================\n").toString();
        }
    }
    private Product product(Connection c,long id)throws Exception{
        try(var s=c.prepareStatement("SELECT * FROM products WHERE id=?")){s.setLong(1,id);try(var r=s.executeQuery()){require(r.next(),"Product not found. Refresh the catalogue.");return new Product(id,r.getString("name"),r.getString("barcode"),r.getString("category"),Unit.valueOf(r.getString("unit")),r.getLong("purchase_price"),r.getLong("sale_price"),r.getLong("stock_base"),r.getLong("minimum_base"),r.getBoolean("active"));}}
    }
    public List<Pack> packs()throws Exception{try(var c=db.open();var s=c.createStatement();var r=s.executeQuery("SELECT * FROM product_packs")){List<Pack> list=new ArrayList<>();while(r.next())list.add(new Pack(r.getLong(1),r.getString(2),r.getLong(3)));return list;}}
    public void savePack(long productId,String label,long quantity)throws Exception{require(!label.isBlank()&&quantity>0&&quantity<=1_000_000_000L,"Enter a pack name and positive base quantity.");try(var c=db.open()){product(c,productId);execute(c,"INSERT INTO product_packs VALUES(?,?,?) ON CONFLICT(product_id) DO UPDATE SET label=excluded.label,base_quantity=excluded.base_quantity",productId,label,quantity);}}
    public List<Batch> batches()throws Exception{try(var c=db.open();var s=c.createStatement();var r=s.executeQuery("SELECT b.*,p.name,p.unit FROM batches b JOIN products p ON p.id=b.product_id ORDER BY b.expiry IS NULL,b.expiry,b.id")){List<Batch> list=new ArrayList<>();while(r.next())list.add(new Batch(r.getLong("id"),r.getLong("product_id"),r.getString("name"),r.getString("label"),r.getString("expiry"),r.getLong("remaining"),Unit.valueOf(r.getString("unit"))));return list;}}
    public void adjustStock(long productId,long counted,String reason)throws Exception{
        require(counted>=0&&counted<=1_000_000_000L&&!reason.isBlank(),"Enter a counted quantity and adjustment reason.");transaction(c->{Product p=product(c,productId);require(p.active(),"Reactivate the product before adjusting stock.");long delta=counted-p.stockBase();require(delta!=0,"The counted quantity matches current stock.");if(delta<0)consumeBatches(c,productId,-delta,null,true);execute(c,"UPDATE products SET stock_base=? WHERE id=?",counted,productId);move(c,productId,delta,"ADJUSTMENT",reason);return null;});
    }
    private void consumeBatches(Connection c,long product,long quantity,Long line,boolean includeExpired)throws Exception{
        long stock=scalar(c,"SELECT stock_base FROM products WHERE id=?",product);long expired=scalar(c,"SELECT COALESCE(SUM(remaining),0) FROM batches WHERE product_id=? AND expiry<?",product,today().toString());require(includeExpired||quantity<=stock-expired,"Some stock has expired. Remove expired goods before this sale.");
        List<long[]> batches=new ArrayList<>();try(var s=c.prepareStatement("SELECT id,remaining FROM batches WHERE product_id=? AND remaining>0 AND (? OR expiry IS NULL OR expiry>=?) ORDER BY expiry IS NULL,expiry,id")){bind(s,product,includeExpired,today().toString());try(var r=s.executeQuery()){while(r.next())batches.add(new long[]{r.getLong(1),r.getLong(2)});}}
        long left=quantity;for(long[] b:batches){long used=Math.min(left,b[1]);execute(c,"UPDATE batches SET remaining=remaining-? WHERE id=?",used,b[0]);execute(c,"INSERT INTO batch_moves(batch_id,line_id,delta) VALUES(?,?,?)",b[0],line,-used);left-=used;if(left==0)break;}
    }
    private void restoreBatches(Connection c,long original,long line,long quantity)throws Exception{
        List<long[]> batches=new ArrayList<>();try(var s=c.prepareStatement("SELECT batch_id,-SUM(delta)-COALESCE((SELECT SUM(m.delta) FROM batch_moves m JOIN document_lines l ON l.id=m.line_id WHERE l.original_line=? AND m.batch_id=b.batch_id),0) used FROM batch_moves b WHERE line_id=? GROUP BY batch_id")){bind(s,original,original);try(var r=s.executeQuery()){while(r.next())batches.add(new long[]{r.getLong(1),r.getLong(2)});}}
        long left=quantity;for(long[] b:batches){long used=Math.min(left,Math.max(0,b[1]));if(used>0){execute(c,"UPDATE batches SET remaining=remaining+? WHERE id=?",used,b[0]);execute(c,"INSERT INTO batch_moves(batch_id,line_id,delta) VALUES(?,?,?)",b[0],line,used);left-=used;}if(left==0)break;}
    }
    private void checkMethod(String method){require(Set.of("CASH","DIGITAL").contains(method),"Select cash or digital payment.");}
    private void move(Connection c,long id,long delta,String reason,String note)throws Exception{execute(c,"INSERT INTO stock_movements(product_id,quantity_base,reason,note) VALUES(?,?,?,?)",id,delta,reason,note);}
    private void ledger(Connection c,long party,Long doc,String text,long delta,LocalDate date,String token)throws Exception{execute(c,"INSERT INTO ledger(party_id,document_id,token,business_date,description,delta) VALUES(?,?,?,?,?,?)",party,doc,token,date.toString(),text,delta);}
    private void cash(Connection c,String description,String category,String method,long amount,Long document,String token)throws Exception{if(amount!=0)execute(c,"INSERT INTO cash_entries(business_date,description,category,method,amount,document_id,token) VALUES(?,?,?,?,?,?,?)",today().toString(),description,category,method,amount,document,token);}
    private static void bind(PreparedStatement s,Object...args)throws Exception{for(int i=0;i<args.length;i++)s.setObject(i+1,args[i]);}
    private static int execute(Connection c,String sql,Object...args)throws Exception{try(var s=c.prepareStatement(sql)){bind(s,args);return s.executeUpdate();}}
    private static long insert(Connection c,String sql,Object...args)throws Exception{execute(c,sql,args);return scalar(c,"SELECT last_insert_rowid()");}
    private static long scalar(Connection c,String sql,Object...args)throws Exception{try(var s=c.prepareStatement(sql)){bind(s,args);try(var r=s.executeQuery()){return r.next()?r.getLong(1):0;}}}
    private static String text(Connection c,String sql,Object...args)throws Exception{try(var s=c.prepareStatement(sql)){bind(s,args);try(var r=s.executeQuery()){return r.next()?r.getString(1):"";}}}
}
