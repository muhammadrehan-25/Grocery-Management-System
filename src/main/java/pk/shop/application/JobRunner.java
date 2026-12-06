package pk.shop.application;

import pk.shop.infrastructure.Database;
import java.nio.file.*;
import java.util.*;

public final class JobRunner {
    private JobRunner(){ }
    public static Path dataDirectory(String[] args){
        for(String arg:args)if(arg.startsWith("--data-dir="))return Path.of(arg.substring(11));
        String override=System.getProperty("shop.dataDir");if(override!=null)return Path.of(override);
        String local=System.getenv("LOCALAPPDATA");return Path.of(local!=null?local:System.getProperty("user.home"),"GroceryShop");
    }
    public static void maintenance(ShopStore store)throws Exception{
        store.prepareReminders(ShopStore.today().withDayOfMonth(1));store.reminders();store.refreshNotices();
        if(!store.settings().getOrDefault("backup.auto","true").equals("false")){
            Path backup=store.database().path().resolveSibling("backups").resolve("shop-"+ShopStore.today()+".db");if(!Files.exists(backup))store.backup(backup);
        }
    }
    public static void run(String[] args)throws Exception{Database db=new Database(dataDirectory(args).resolve("shop.db"));db.initialize();maintenance(new ShopStore(db));}
    public static String schedule(boolean enabled)throws Exception{
        String app=System.getProperty("jpackage.app-path",ProcessHandle.current().info().command().orElse(""));
        if(!app.toLowerCase(Locale.ROOT).endsWith(".exe")||app.toLowerCase(Locale.ROOT).endsWith("java.exe"))throw new IllegalArgumentException("Open the portable application to configure its monthly task.");
        List<String> command=enabled?List.of("schtasks.exe","/Create","/TN","GroceryShopMonthly","/SC","MONTHLY","/D","1","/ST","10:00","/TR","\""+app+"\" --monthly-job","/F"):List.of("schtasks.exe","/Delete","/TN","GroceryShopMonthly","/F");
        Process task=new ProcessBuilder(command).redirectErrorStream(true).start();String output=new String(task.getInputStream().readAllBytes(),java.nio.charset.Charset.defaultCharset());if(!task.waitFor(20,java.util.concurrent.TimeUnit.SECONDS)){task.destroy();throw new IllegalStateException("Task setup timed out. Try again.");}if(task.exitValue()!=0)throw new IllegalArgumentException("Windows could not change the monthly task. "+output.strip());return enabled?"Monthly preparation enabled for 10:00 on day 1. Delivery still requires a gateway.":"Monthly task removed.";
    }
}
