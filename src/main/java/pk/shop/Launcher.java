package pk.shop;

public final class Launcher {
    private Launcher() { }
    public static void main(String[] args) {
        if(java.util.Arrays.asList(args).contains("--monthly-job")){try{pk.shop.application.JobRunner.run(args);}catch(Exception e){e.printStackTrace();System.exit(1);}return;}
        javafx.application.Application.launch(ShopApplication.class, args);
    }
}
