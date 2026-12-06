package pk.shop;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import pk.shop.presentation.StockController;
import java.nio.file.Path;

public final class ShopApplication extends Application {
    private StockController controller;
    @Override public void start(Stage stage) throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/pk/shop/shell.fxml"));
        Scene scene = new Scene(loader.load(), 1280, 800);
        scene.getStylesheets().add(getClass().getResource("/pk/shop/theme.css").toExternalForm());
        controller = loader.getController();
        stage.setTitle("Grocery Shop");
        var iconStream = getClass().getResourceAsStream("/pk/shop/app-icon.png");
        if (iconStream != null) stage.getIcons().add(new javafx.scene.image.Image(iconStream));
        stage.setMinWidth(1024); stage.setMinHeight(700);
        stage.setScene(scene);
        var bounds=javafx.stage.Screen.getPrimary().getVisualBounds();
        stage.setWidth(Math.min(1280,bounds.getWidth()));stage.setHeight(Math.min(800,bounds.getHeight()));
        stage.setX(bounds.getMinX()+(bounds.getWidth()-stage.getWidth())/2);stage.setY(bounds.getMinY()+(bounds.getHeight()-stage.getHeight())/2);
        stage.show();
        Path folder = pk.shop.application.JobRunner.dataDirectory(getParameters().getRaw().toArray(String[]::new));
        controller.start(folder.resolve("shop.db"));
    }
    @Override public void stop() { if (controller != null) controller.close(); }
}
