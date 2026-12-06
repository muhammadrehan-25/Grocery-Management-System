package pk.shop.presentation;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.*;
import javafx.util.Duration;
import pk.shop.application.InventoryService;
import pk.shop.application.ShopStore;
import pk.shop.domain.*;
import pk.shop.infrastructure.*;
import javafx.stage.FileChooser;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.function.Function;

public final class StockController {
    @FXML private StackPane workspace;
    @FXML private VBox sidebar;
    @FXML private Button dashboardNav, stockNav, billingNav, purchasesNav, customersNav, suppliersNav, accountsNav, reportsNav, notificationsButton;
    @FXML private Label pageTitle, busyLabel, statusLabel, recordCount, clockLabel;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> { Thread thread = new Thread(r, "inventory-storage"); thread.setDaemon(true); return thread; });
    private final ExecutorService externalExecutor=Executors.newSingleThreadExecutor(r->{Thread thread=new Thread(r,"external-assistance");thread.setDaemon(true);return thread;});
    private boolean externalBusy;
    private final javafx.collections.ObservableList<Product> products = FXCollections.observableArrayList();
    private final TableView<Product> table = new TableView<>();
    private final TextField search = new TextField();
    private final ComboBox<String> filter = new ComboBox<>();
    private final Label totalMetric = new Label("0"), lowMetric = new Label("0"), zeroMetric = new Label("0");
    private InventoryService service;
    private ShopStore store;
    private BusinessPanels business;
    private String ownerHash="";
    private boolean working;
    private VBox stockPage;
    private String currentPage = "stock";
    private final java.util.Map<Long, String[]> formDrafts = new java.util.HashMap<>();

    @FXML public void initialize() {
        stockNav.setGraphic(Icons.get("stock"));
        notificationsButton.setGraphic(Icons.get("bell"));
        List<Button> planned = List.of(dashboardNav, billingNav, purchasesNav, customersNav, suppliersNav, accountsNav, reportsNav);
        for (Button button : planned) {
            button.setGraphic(Icons.get(button == dashboardNav || button == reportsNav ? "chart" : button == customersNav || button == suppliersNav ? "people" : "bill"));
            button.setOnAction(e -> openBusiness(button.getText()));
        }
        Button settings = new Button("Settings"); settings.setMaxWidth(Double.MAX_VALUE); settings.getStyleClass().add("nav-button"); settings.setOnAction(e -> openBusiness("Settings")); sidebar.getChildren().add(sidebar.getChildren().size()-1,settings);
        Timeline clock = new Timeline(new KeyFrame(Duration.ZERO, e -> {
            if (clockLabel != null) clockLabel.setText(LocalDateTime.now().format(DateTimeFormatter.ofPattern("hh:mm:ss a  ·  dd MMM yyyy")));
        }), new KeyFrame(Duration.seconds(1)));
        clock.setCycleCount(Animation.INDEFINITE);
        clock.play();
        buildStock();
        showStock();
    }

    public void start(Path path) {
        run(() -> {
            Database database = new Database(path);
            database.initialize();
            service = new InventoryService(new ProductRepository(database));
            store = new ShopStore(database);
            ownerHash=store.settings().getOrDefault("owner.pin","");
            pk.shop.application.JobRunner.maintenance(store);
            return service.refresh();
        }, values -> { if(ownerHash.isBlank())finishStartup(values);else unlock(values); }, message -> {
            Button retry = new Button("Try Again");retry.setOnAction(e -> start(path));workspace.getChildren().setAll(new VBox(16,new Label("The workspace could not be opened."),new Label(message),retry));status("Workspace unavailable");
        });
        workspace.getScene().getAccelerators().put(new KeyCodeCombination(KeyCode.F, KeyCombination.CONTROL_DOWN), () -> { showStock(); search.requestFocus(); });
        workspace.getScene().getAccelerators().put(new KeyCodeCombination(KeyCode.F1), () -> { showStock(); search.requestFocus(); });
        workspace.getScene().getAccelerators().put(new KeyCodeCombination(KeyCode.F2), () -> openBusiness("Billing"));
        workspace.getScene().getAccelerators().put(new KeyCodeCombination(KeyCode.F3), this::openQueue);
        workspace.getScene().getAccelerators().put(new KeyCodeCombination(KeyCode.F4), () -> openBusiness("Customers"));
    }
    private void finishStartup(List<Product> values){sidebar.setDisable(false);notificationsButton.setDisable(false);accept(values);business=new BusinessPanels(this,store);status("Workspace ready");if(values.isEmpty())showStock();else openBusiness("Dashboard");}
    private void unlock(List<Product> values){
        sidebar.setDisable(true);notificationsButton.setDisable(true);PasswordField pin=new PasswordField();pin.setMaxWidth(280);Label error=errorLabel();Button button=new Button("Unlock Shop");button.getStyleClass().add("primary");
        button.setOnAction(e->{String entered=pin.getText();run(()->pk.shop.infrastructure.OwnerAccess.verify(entered,ownerHash),valid->{if(valid)finishStartup(values);else{error.setText("The PIN did not match. Try again.");pin.clear();pin.requestFocus();}},error::setText);});pin.setOnAction(e->button.fire());workspace.getChildren().setAll(new VBox(16,heading("Unlock Shop"),field("Owner PIN",pin),error,button));Platform.runLater(pin::requestFocus);
    }

    private void buildStock() {
        stockPage = new VBox(20);
        HBox metrics = new HBox(16, metric("Active products", totalMetric), metric("Low stock", lowMetric), metric("Out of stock", zeroMetric));
        Button add = action("Add Product", "plus", () -> openProduct(null)); add.getStyleClass().add("primary");
        Button refresh = action("Refresh", "refresh", this::refresh);
        Button sampleCsv = new Button("Sample CSV"); sampleCsv.setOnAction(e -> exportSampleCsv());
        Button importCsv = new Button("Import CSV"); importCsv.setOnAction(e -> importCsvDialog());
        Region spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox heading = new HBox(10, heading("Products"), spacer, sampleCsv, importCsv, refresh, add); heading.setAlignment(Pos.CENTER_LEFT);
        search.setPromptText("Search name, barcode or category"); search.setAccessibleText("Search products");
        search.setPrefWidth(420); search.setMaxWidth(Double.MAX_VALUE);
        filter.getItems().setAll("Active products", "Low stock", "Out of stock", "Inactive products", "All products"); filter.setValue("Active products"); filter.setPrefWidth(180);
        HBox fields = new HBox(16, field("Search products", search), field("Show", filter)); HBox.setHgrow(fields.getChildren().getFirst(), Priority.ALWAYS);
        FilteredList<Product> filtered = new FilteredList<>(products);
        Runnable apply = () -> {
            String query = search.getText().strip().toLowerCase(java.util.Locale.ROOT);
            filtered.setPredicate(p -> {
                boolean matches = (p.name() + " " + (p.barcode() == null ? "" : p.barcode()) + " " + p.category()).toLowerCase(java.util.Locale.ROOT).contains(query);
                return matches && switch (filter.getValue()) {
                    case "Low stock" -> p.active() && p.stockBase() > 0 && p.stockBase() <= p.minimumBase();
                    case "Out of stock" -> p.active() && p.stockBase() == 0;
                    case "Inactive products" -> !p.active();
                    case "All products" -> true;
                    default -> p.active();
                };
            });
            recordCount.setText(filtered.size() + " of " + products.size() + " products");
            VBox placeholder = empty(products.isEmpty() ? "No products added" : "No matching products", products.isEmpty() ? "Add a product to start recording stock." : "Change the search or clear filters.");
            Button recovery = new Button(products.isEmpty() ? "Add Product" : "Clear Filters");
            recovery.setOnAction(e -> { if (products.isEmpty()) openProduct(null); else { search.clear(); filter.setValue("Active products"); } });
            placeholder.getChildren().add(recovery); table.setPlaceholder(placeholder);
        };
        search.textProperty().addListener((obs,a,b) -> apply.run()); filter.valueProperty().addListener((obs,a,b) -> apply.run());
        products.addListener((javafx.collections.ListChangeListener<Product>) change -> apply.run());
        SortedList<Product> sorted = new SortedList<>(filtered); sorted.comparatorProperty().bind(table.comparatorProperty()); table.setItems(sorted);
        table.getColumns().add(column("Product", p -> p.name(), 205));
        table.getColumns().add(column("Barcode", p -> p.barcode() == null ? "—" : p.barcode(), 130));
        table.getColumns().add(column("Category", p -> p.category().isBlank() ? "—" : p.category(), 110));
        table.getColumns().add(column("Available", Product::stockText, 115));
        table.getColumns().add(column("Sale price", p -> Money.format(p.salePrice()) + " / " + p.unit().symbol(), 145));
        table.getColumns().add(column("Status", Product::status, 125));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setAccessibleText("Products. Select a row, then use Edit Product or View Movements.");
        Button edit = action("Edit Product", "edit", () -> openProduct(selected()));
        Button adjust = new Button("Adjust Stock"); adjust.setOnAction(e -> openAdjustment(selected()));
        Button movements = new Button("View Movements"); movements.setOnAction(e -> openMovements(selected()));
        Button active = new Button("Deactivate Product"); active.setOnAction(e -> toggleActive(selected()));
        for (Button button : List.of(edit, adjust, movements, active)) button.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        table.getSelectionModel().selectedItemProperty().addListener((obs,a,b) -> active.setText(b != null && !b.active() ? "Reactivate Product" : "Deactivate Product"));
        Button queue = new Button("View Inventory Order"); queue.setOnAction(e -> openQueue());
        FlowPane actions = new FlowPane(8, 8, edit, adjust, movements, active, queue);
        VBox panel = new VBox(16, heading, fields, table, actions); panel.getStyleClass().add("surface");
        VBox.setVgrow(table, Priority.ALWAYS); VBox.setVgrow(panel, Priority.ALWAYS);
        stockPage.getChildren().addAll(metrics, panel);
        apply.run();
    }

    @FXML public void showStock() { currentPage = "stock"; pageTitle.setText("Stock");for(Node node:sidebar.getChildren())if(node instanceof Button button){button.getStyleClass().remove("nav-active");if(button==stockNav)button.getStyleClass().add("nav-active");}workspace.getChildren().setAll(stockPage); if(service!=null&&!working)refresh(); }
    @FXML public void showNotifications() {
        if(business!=null){openBusiness("Notifications");return;}
        currentPage = "notifications"; pageTitle.setText("Notifications");
        VBox list = new VBox(12);
        for (Product product : products) if (product.active() && product.stockBase() <= product.minimumBase()) {
            Label title = heading(product.name());
            Label detail = new Label(product.status() + "  ·  " + product.stockText() + " available  ·  Minimum " + product.minimumText());
            Button view = new Button("View Stock");
            view.setOnAction(e -> { filter.setValue("Active products"); search.setText(product.name()); showStock(); table.getSelectionModel().select(product); });
            Region spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);
            VBox text = new VBox(6, title, detail);
            HBox row = new HBox(16, Icons.get("stock"), text, spacer, view); row.setAlignment(Pos.CENTER_LEFT); row.getStyleClass().add("surface"); list.getChildren().add(row);
        }
        if (list.getChildren().isEmpty()) list.getChildren().add(empty("No stock alerts", "Products at or below their minimum stock will appear here."));
        ScrollPane scroll = new ScrollPane(list); scroll.setFitToWidth(true); workspace.getChildren().setAll(scroll);
    }

    public void openProduct(Product product) {
        if (working) return;
        TextField name = input(product == null ? "" : product.name());
        name.setId("productName");
        TextField barcode = input(product == null || product.barcode() == null ? "" : product.barcode());
        TextField category = input(product == null ? "" : product.category());
        ComboBox<Unit> unit = new ComboBox<>(FXCollections.observableArrayList(Unit.values())); unit.setValue(product == null ? Unit.PIECE : product.unit()); unit.setDisable(product != null); unit.setMaxWidth(Double.MAX_VALUE);
        TextField purchase = input(product == null ? "0.00" : Money.input(product.purchasePrice()));
        TextField sale = input(product == null ? "" : Money.input(product.salePrice()));
        sale.setId("productSalePrice");purchase.setId("productPurchasePrice");unit.setId("productUnit");
        TextField opening = input(product == null ? "0" : product.unit().amount(product.stockBase())); opening.setEditable(product == null);
        TextField minimum = input(product == null ? "0" : product.unit().amount(product.minimumBase()));
        opening.setId("productOpening");minimum.setId("productMinimum");
        GridPane grid = new GridPane(); grid.setHgap(16); grid.setVgap(14);
        ColumnConstraints left = new ColumnConstraints(); left.setPercentWidth(50);
        ColumnConstraints right = new ColumnConstraints(); right.setPercentWidth(50); grid.getColumnConstraints().setAll(left,right);
        grid.add(field("Product name", name),0,0,2,1); grid.add(field("Barcode (optional)", barcode),0,1); grid.add(field("Category (optional)",category),1,1);
        grid.add(field("Stock unit",unit),0,2); grid.add(field(product == null ? "Opening quantity" : "Current quantity (read-only)",opening),1,2);
        grid.add(field("Purchase price (Rs per unit)",purchase),0,3); grid.add(field("Sale price (Rs per unit)",sale),1,3);
        grid.add(field("Minimum quantity",minimum),0,4,2,1);
        Label hint = new Label("For kilograms, enter 0.250 for 250 grams. Stock adjustments are recorded separately."); hint.setWrapText(true); hint.getStyleClass().add("muted");
        Label error = errorLabel();
        VBox form = new VBox(16, grid, hint, error);
        long draftKey = product == null ? 0 : product.id();
        List<TextField> inputs = List.of(name,barcode,category,purchase,sale,opening,minimum);
        String[] previous = formDrafts.get(draftKey);
        if(previous != null) {
            for(int i=0;i<inputs.size();i++) inputs.get(i).setText(previous[i]);
            unit.setValue(Unit.valueOf(previous[7]));
        }
        Runnable remember = () -> {
            String[] values = new String[8]; for(int i=0;i<inputs.size();i++) values[i]=inputs.get(i).getText(); values[7]=unit.getValue().name(); formDrafts.put(draftKey,values);
        };
        for (TextField text : inputs) {
            text.textProperty().addListener((obs,a,b) -> { error.setText(""); remember.run(); });
            text.focusedProperty().addListener((obs,a,focused) -> {
                if(focused) { error.setText(""); return; }
                try {
                    if(text==name && name.getText().isBlank()) throw new IllegalArgumentException("Enter a product name.");
                    if(text==sale || text==purchase) Money.parse(text.getText());
                    if(text==opening || text==minimum) unit.getValue().toBase(text.getText());
                } catch(IllegalArgumentException ex) { error.setText(ex.getMessage()); }
            });
        }
        unit.valueProperty().addListener((obs,a,b) -> remember.run());
        Button save = new Button("Save Product"); save.getStyleClass().add("primary");
        save.setId("saveProduct");
        save.setOnAction(event -> {
            try {
                ProductDraft value = draft(name,barcode,category,unit,purchase,sale,opening,minimum);
                run(() -> product == null ? service.create(value) : service.update(product.id(),value), values -> {
                    accept(values); formDrafts.remove(draftKey); showStock(); status("Product saved");
                }, error::setText);
            } catch (IllegalArgumentException e) { error.setText(e.getMessage()); }
        });
        Button back = new Button("Back to Stock"); back.setOnAction(e -> { remember.run(); showStock(); status("Product draft kept for this session"); });
        Button discard = new Button("Discard Draft"); discard.setOnAction(e -> { formDrafts.remove(draftKey); showStock(); status("Product draft discarded"); });
        form.getChildren().add(new HBox(10,save,back,discard)); form.getStyleClass().add("surface"); form.setMaxWidth(760);
        ScrollPane scroll = new ScrollPane(form); scroll.setFitToWidth(true);
        currentPage="product"; pageTitle.setText(product==null ? "Add Product" : "Edit Product"); workspace.getChildren().setAll(scroll); Platform.runLater(name::requestFocus);
    }

    private ProductDraft draft(TextField name, TextField barcode, TextField category, ComboBox<Unit> unit, TextField purchase, TextField sale, TextField opening, TextField minimum) {
        return new ProductDraft(name.getText(),barcode.getText(),category.getText(),unit.getValue(),Money.parse(purchase.getText()),Money.parse(sale.getText()),unit.getValue().toBase(opening.getText()),unit.getValue().toBase(minimum.getText()));
    }

    private void openAdjustment(Product product) {
        if (product == null || working) return;
        if (!product.active()) { status("Reactivate this product before adjusting stock."); return; }
        TextField count = input(product.unit().amount(product.stockBase())); TextArea reason = new TextArea(); reason.setPrefRowCount(3); reason.setWrapText(true);
        Label error = errorLabel();
        Dialog<ButtonType> dialog = dialog("Adjust Stock — " + product.name(), new VBox(16, new Label("Current stock: " + product.stockText()), field("Counted quantity (" + product.unit().symbol() + ")",count),field("Reason",reason),error), "Save Adjustment");
        Node save = dialog.getDialogPane().lookupButton(dialog.getDialogPane().getButtonTypes().getFirst());
        save.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            e.consume();
            try { long quantity = product.unit().toBase(count.getText()); if (reason.getText().isBlank()) throw new IllegalArgumentException("Enter a reason for this adjustment.");
                String adjustmentReason=reason.getText();submitDialog(dialog,error,() -> {store.adjustStock(product.id(),quantity,adjustmentReason);return service.refresh();},"Stock adjustment saved");
            } catch (IllegalArgumentException ex) { error.setText(ex.getMessage()); }
        });
        count.textProperty().addListener((obs,a,b) -> error.setText("")); reason.textProperty().addListener((obs,a,b) -> error.setText(""));
        dialog.show();
    }

    private void openMovements(Product product) {
        if (product == null || working) return;
        run(() -> service.movements(product.id()), movements -> {
            VBox lines = new VBox(12);
            for (var movement : movements) {
                String sign = movement.quantity() > 0 ? "+" : "";
                String localTime = LocalDateTime.parse(movement.timestamp(),DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")).atOffset(ZoneOffset.UTC).atZoneSameInstant(ZoneId.of("Asia/Karachi")).format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm"));
                Label line = new Label(sign + product.unit().amount(movement.quantity()) + " " + product.unit().symbol() + "  ·  " + movement.reason() + "\n" + movement.note() + "\n" + localTime); line.setWrapText(true); line.getStyleClass().add("movement"); lines.getChildren().add(line);
            }
            ScrollPane scroll = new ScrollPane(lines); scroll.setFitToWidth(true); scroll.setPrefViewportHeight(350);
            information("Stock Movements — " + product.name(),scroll);
        },null);
    }

    private void toggleActive(Product product) {
        if (product == null || working) return;
        String verb = product.active() ? "Deactivate" : "Reactivate";
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(workspace.getScene().getWindow()); alert.setTitle(verb + " Product"); alert.setHeaderText(verb + " " + product.name() + "?");
        alert.setContentText("Stock and movement history will remain available.");
        ButtonType confirm = new ButtonType(verb + " Product", ButtonBar.ButtonData.OK_DONE); alert.getButtonTypes().setAll(confirm,ButtonType.CANCEL); style(alert);
        alert.showAndWait().filter(confirm::equals).ifPresent(choice -> run(() -> service.setActive(product.id(),!product.active()),values -> { accept(values); status("Product " + (product.active() ? "deactivated" : "reactivated")); },null));
    }

    public void openQueue() {
        List<Product> queued=products.stream().filter(Product::active).toList();
        VBox content = new VBox(14);
        content.setPadding(new Insets(4));
        Label header = new Label("Custom Linked-Node FIFO Queue (Academic DSA Demonstration)");
        header.setStyle("-fx-font-weight: bold; -fx-font-size: 15px; -fx-text-fill: #7A263A;");
        Label sub = new Label("Front: " + (queued.isEmpty() ? "None" : queued.getFirst().name()) + "  ·  Rear: " + (queued.isEmpty() ? "None" : queued.getLast().name()) + "  ·  Total Size: " + queued.size() + " active nodes");
        sub.getStyleClass().add("muted");
        content.getChildren().addAll(header, sub);

        VBox chain = new VBox(8);
        for (int i = 0; i < queued.size(); i++) {
            Product p = queued.get(i);
            boolean isFront = (i == 0);
            boolean isRear = (i == queued.size() - 1);
            HBox card = new HBox(12);
            card.getStyleClass().add("queue-card");
            if (isFront) card.getStyleClass().add("queue-card-front");
            else if (isRear) card.getStyleClass().add("queue-card-rear");
            card.setAlignment(Pos.CENTER_LEFT);

            Label num = new Label("Node " + (i + 1));
            num.setStyle("-fx-font-weight: bold; -fx-text-fill: #6F666A; -fx-min-width: 55;");
            Label name = new Label(p.name());
            name.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");
            Label stock = new Label("Available: " + p.stockText() + "  ·  Category: " + (p.category().isBlank() ? "General" : p.category()));
            stock.getStyleClass().add("muted");
            VBox details = new VBox(3, name, stock);
            HBox.setHgrow(details, Priority.ALWAYS);

            HBox badges = new HBox(6);
            if (isFront) {
                Label b = new Label("FRONT POINTER");
                b.getStyleClass().addAll("queue-badge", "queue-badge-front");
                badges.getChildren().add(b);
            }
            if (isRear) {
                Label b = new Label("REAR POINTER");
                b.getStyleClass().addAll("queue-badge", "queue-badge-rear");
                badges.getChildren().add(b);
            }
            card.getChildren().addAll(num, details, badges);
            chain.getChildren().add(card);

            if (i < queued.size() - 1) {
                Label arrow = new Label("    ▼   Node " + (i + 1) + ".next ➔ Node " + (i + 2));
                arrow.setStyle("-fx-text-fill: #7A263A; -fx-font-size: 11px; -fx-font-weight: bold;");
                chain.getChildren().add(arrow);
            } else {
                Label term = new Label("    ▼   Node " + (i + 1) + ".next ➔ NULL (End of Queue)");
                term.setStyle("-fx-text-fill: #6F666A; -fx-font-size: 11px; -fx-font-style: italic;");
                chain.getChildren().add(term);
            }
        }
        if (queued.isEmpty()) chain.getChildren().add(new Label("The inventory queue is currently empty (Front = Rear = null)."));
        content.getChildren().add(chain);

        HBox actions = new HBox(10);
        if (!queued.isEmpty()) {
            Product front = queued.getFirst();
            Button peek = new Button("Peek Front Node");
            peek.setOnAction(e -> {
                Alert alert = new Alert(Alert.AlertType.INFORMATION);
                alert.initOwner(window());
                alert.setTitle("Queue Peek Operation");
                alert.setHeaderText("Front Element: " + front.name());
                alert.setContentText("Operation: peek() [O(1) Time Complexity]\nProduct: " + front.name() + "\nAvailable: " + front.stockText() + "\nSale Price: " + Money.format(front.salePrice()) + "\n\nPeek inspects the front of the queue without altering state.");
                style(alert); alert.show();
            });
            Button dequeue = new Button("Dequeue Front Product");
            dequeue.setOnAction(e -> {
                Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
                confirm.initOwner(window());
                confirm.setHeaderText("Dequeue " + front.name() + "?");
                confirm.setContentText("Operation: dequeue() [O(1) Time Complexity]\nThis advances the front pointer and deactivates the product in active inventory while safely preserving sales history.");
                ButtonType yes = new ButtonType("Dequeue Product", ButtonBar.ButtonData.OK_DONE);
                confirm.getButtonTypes().setAll(ButtonType.CANCEL, yes);
                style(confirm);
                confirm.showAndWait().filter(yes::equals).ifPresent(v -> {
                    dequeue.setDisable(true);
                    run(service::dequeue, values -> { accept(values); status("Front product dequeued in O(1)"); }, message -> { dequeue.setDisable(false); status(message); });
                });
            });
            actions.getChildren().addAll(dequeue, peek);
        }
        Button exportTrace = new Button("Export FIFO Trace");
        exportTrace.setOnAction(e -> {
            StringBuilder trace = new StringBuilder();
            trace.append("=================================================================\n");
            trace.append("       INVENTORY FIFO QUEUE TRACE & COMPLEXITY REPORT           \n");
            trace.append("=================================================================\n\n");
            trace.append("Structure   : Custom Linked-Node Queue (InventoryQueue<Product>)\n");
            trace.append("Size        : ").append(queued.size()).append(" active products\n\n");
            trace.append("COMPLEXITY:\n");
            trace.append("  - Enqueue : O(1) [Rear pointer append]\n");
            trace.append("  - Dequeue : O(1) [Front pointer advance]\n");
            trace.append("  - Peek    : O(1) [Front node inspection]\n");
            trace.append("  - Traverse: O(n) [Sequential node visit]\n\n");
            trace.append("QUEUE NODES STATE (FRONT TO REAR):\n");
            trace.append(String.format("%-6s | %-6s | %-24s | %-12s | %-15s | %-10s\n", "Node", "ID", "Product Name", "Available", "Sale Price", "Pointer"));
            trace.append("--------------------------------------------------------------------------------\n");
            for (int i = 0; i < queued.size(); i++) {
                Product p = queued.get(i);
                String pos = (i == 0 ? "FRONT" : "") + (i == queued.size() - 1 ? (i == 0 ? " & REAR" : "REAR") : (i > 0 && i < queued.size() - 1 ? "NODE" : ""));
                trace.append(String.format("%-6d | %-6d | %-24s | %-12s | %-15s | %-10s\n",
                    (i + 1), p.id(), p.name(), p.stockText(), Money.format(p.salePrice()), pos));
            }
            trace.append("--------------------------------------------------------------------------------\n");
            trace.append("Rear node next points to: null\n");
            var clip = new javafx.scene.input.ClipboardContent();
            clip.putString(trace.toString());
            javafx.scene.input.Clipboard.getSystemClipboard().setContent(clip);
            status("FIFO Queue trace copied to clipboard for Word report");
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.initOwner(window());
            alert.setTitle("Queue Trace Exported");
            alert.setHeaderText("FIFO Queue Trace Copied to Clipboard!");
            alert.setContentText("The formatted trace table and complexity breakdown have been copied to your clipboard. Paste it directly into your assignment report or presentation.");
            style(alert); alert.show();
        });
        actions.getChildren().add(exportTrace);
        content.getChildren().add(actions);

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(400);
        information("Inventory Order — Linked-Node FIFO Queue", scroll);
    }

    private void submitDialog(Dialog<?> dialog, Label error, Callable<List<Product>> work, String success) {
        dialog.getDialogPane().setDisable(true);
        run(work, values -> { accept(values); dialog.getDialogPane().setDisable(false); dialog.close(); status(success); }, message -> { dialog.getDialogPane().setDisable(false); error.setText(message); });
    }

    private void refresh() { if(!working && service != null) run(service::refresh, values -> { accept(values); status("Stock refreshed"); }, null); }
    private Product selected() { return table.getSelectionModel().getSelectedItem(); }
    private void accept(List<Product> values) {
        products.setAll(values);
        totalMetric.setText(Long.toString(values.stream().filter(Product::active).count()));
        lowMetric.setText(Long.toString(values.stream().filter(p -> p.active() && p.stockBase()>0 && p.stockBase()<=p.minimumBase()).count()));
        long zero = values.stream().filter(p -> p.active() && p.stockBase()==0).count(); zeroMetric.setText(Long.toString(zero));
        long alerts = values.stream().filter(p -> p.active() && p.stockBase()<=p.minimumBase()).count(); notificationsButton.setText("Notifications" + (alerts>0 ? " ("+alerts+")" : ""));
        if (currentPage.equals("notifications")) showNotifications();
    }

    public <T> void run(Callable<T> operation, Consumer<T> success, Consumer<String> failure) {
        if (working) return;
        working=true; busyLabel.setText("Working…"); workspace.setDisable(true);
        CompletableFuture.supplyAsync(() -> { try { return operation.call(); } catch(Exception e) { throw new CompletionException(e); } },executor)
            .whenComplete((result,error) -> Platform.runLater(() -> {
                working=false; busyLabel.setText(""); workspace.setDisable(false);
                if(error==null) {success.accept(result);refreshBadge();}
                else {
                    Throwable cause=error; while(cause.getCause()!=null && (cause instanceof CompletionException)) cause=cause.getCause();
                    String message = cause.getMessage()==null ? "The operation could not be completed. Try again." : cause.getMessage();
                    cause.printStackTrace();
                    if(cause instanceof java.sql.SQLException && !message.startsWith("This barcode") && !message.startsWith("Select an active") && !message.startsWith("Product no longer") && !message.startsWith("This database needs"))
                        message = "The records could not be saved or loaded. Check that the data folder is available and try again.";
                    if(failure!=null) failure.accept(message); else status("Could not complete the operation: " + message);
                }
            }));
    }

    private Dialog<ButtonType> dialog(String title, Node content, String action) {
        Dialog<ButtonType> dialog = new Dialog<>(); dialog.setTitle(title); dialog.initOwner(workspace.getScene().getWindow());
        dialog.getDialogPane().setContent(content); dialog.getDialogPane().setPrefWidth(560);
        dialog.getDialogPane().getButtonTypes().addAll(new ButtonType(action,ButtonBar.ButtonData.OK_DONE),ButtonType.CANCEL); style(dialog);
        Node previous = workspace.getScene().getFocusOwner(); dialog.setOnHidden(e -> { if(previous!=null) previous.requestFocus(); });
        return dialog;
    }
    private void information(String title,Node content) {
        Dialog<Void> dialog = new Dialog<>(); dialog.initOwner(workspace.getScene().getWindow()); dialog.setTitle(title); dialog.getDialogPane().setContent(content); dialog.getDialogPane().setPrefWidth(620); dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE); style(dialog); dialog.show();
    }
    private void style(Dialog<?> dialog) { dialog.getDialogPane().getStylesheets().add(getClass().getResource("/pk/shop/theme.css").toExternalForm()); }
    private Button action(String title,String icon,Runnable work) { Button button=new Button(title,Icons.get(icon)); button.setOnAction(e -> work.run()); return button; }
    private TableColumn<Product,String> column(String title,Function<Product,String> value,int width) {
        TableColumn<Product,String> column=new TableColumn<>(title); column.setPrefWidth(width); column.setCellValueFactory(row -> new ReadOnlyStringWrapper(value.apply(row.getValue())));
        if(title.equals("Available") || title.equals("Sale price")) column.setStyle("-fx-alignment: CENTER-RIGHT;");
        return column;
    }
    private VBox metric(String title,Label value) { value.getStyleClass().add("metric-value"); VBox box=new VBox(6,new Label(title),value); box.getStyleClass().add("metric"); HBox.setHgrow(box,Priority.ALWAYS); box.setMaxWidth(Double.MAX_VALUE); return box; }
    private VBox field(String title,Node control) { Label label=new Label(title); label.setLabelFor(control); VBox box=new VBox(6,label,control); if(control instanceof Region region) region.setMaxWidth(Double.MAX_VALUE); return box; }
    private VBox empty(String title,String detail) { Label description=new Label(detail); description.getStyleClass().add("muted"); description.setWrapText(true); VBox box=new VBox(8,heading(title),description); box.setAlignment(Pos.CENTER); box.setPadding(new Insets(32)); return box; }
    private Label heading(String text) { Label label=new Label(text); label.getStyleClass().add("section-title"); return label; }
    private TextField input(String text) { return new TextField(text); }
    private Label errorLabel() { Label label=new Label(); label.getStyleClass().add("error"); label.setWrapText(true); return label; }
    public void status(String text) { statusLabel.setText(text); }
    public void openBusiness(String page) {
        if(working)return;
        if(business==null){status("Wait for the workspace to open, then try again.");return;}
        currentPage=page; pageTitle.setText(page); recordCount.setText("");
        for(Node node:sidebar.getChildren())if(node instanceof Button button){button.getStyleClass().remove("nav-active");if(button.getText().equals(page))button.getStyleClass().add("nav-active");}
        business.show(page);
    }
    public void content(Node node){workspace.getChildren().setAll(node);}
    public void persistDraft(String key,String value){
        CompletableFuture.runAsync(()->{try{store.saveDraft(key,value);}catch(Exception e){throw new CompletionException(e);}},executor)
            .exceptionally(error->{Platform.runLater(()->status("The draft could not be saved. Keep this window open and try again."));return null;});
    }
    public <T>void external(Callable<T> work,Consumer<T> success,Consumer<String> failure){
        if(externalBusy){failure.accept("A request is already in progress. Wait for its result.");return;}externalBusy=true;
        CompletableFuture.supplyAsync(()->{try{return work.call();}catch(Exception e){throw new CompletionException(e);}},externalExecutor).whenComplete((result,error)->Platform.runLater(()->{externalBusy=false;if(error==null)success.accept(result);else{Throwable cause=error;while(cause instanceof CompletionException&&cause.getCause()!=null)cause=cause.getCause();failure.accept(cause.getMessage()==null?"Assistance is unavailable. Try again later.":cause.getMessage());}}));
    }
    private void refreshBadge(){if(store==null)return;CompletableFuture.supplyAsync(()->{try{return store.notices(false).stream().filter(n->!n.read()).count();}catch(Exception e){return -1L;}},executor).thenAccept(count->Platform.runLater(()->{if(count>=0)notificationsButton.setText("Notifications"+(count>0?" ("+count+")":""));}));}
    public javafx.stage.Window window(){return workspace.getScene().getWindow();}
    public void exportSampleCsv() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Sample CSV Template");
        chooser.setInitialFileName("grocery_products_template.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Spreadsheet (*.csv)", "*.csv"));
        File file = chooser.showSaveDialog(workspace.getScene().getWindow());
        if (file == null) return;
        String sample = """
            Name,Barcode,Category,Unit,CostPrice,SalePrice,OpeningStock,MinStock
            Dalda Cooking Oil 1L,896400010101,Cooking Oil,PIECE,520.00,560.00,50,10
            Tapal Danedar Tea 430g,896400020202,Tea & Coffee,PIECE,680.00,720.00,40,8
            National Chilli Garlic 500g,896400030303,Sauces,PIECE,310.00,340.00,30,5
            Shan Biryani Masala 50g,896400040404,Spices,PIECE,95.00,110.00,60,15
            Surf Excel 1kg,896400050505,Detergents,PIECE,480.00,520.00,25,5
            Basmati Super Rice,896400060606,Grains,KILOGRAM,290.00,330.00,100.000,20.000
            Sugar White,896400070707,Grains,KILOGRAM,140.00,155.00,200.000,50.000
            Nestle MilkPak 1L,896400080808,Dairy,PIECE,270.00,290.00,80,15
            LU Prince Biscuits Half Roll,896400090909,Biscuits,PIECE,45.00,50.00,120,24
            Rooh Afza 800ml,896400101010,Beverages,PIECE,410.00,450.00,35,5
            """;
        try {
            Files.writeString(file.toPath(), sample, StandardCharsets.UTF_8);
            status("Sample CSV template saved: " + file.getName());
        } catch (IOException e) {
            status("Failed to save template: " + e.getMessage());
        }
    }

    public void importCsvDialog() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select Products CSV File");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Spreadsheet (*.csv)", "*.csv"));
        File file = chooser.showOpenDialog(workspace.getScene().getWindow());
        if (file == null) return;
        run(() -> {
            List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
            if (lines.isEmpty()) throw new IllegalArgumentException("The selected CSV file is empty.");
            List<ProductDraft> drafts = new ArrayList<>();
            Set<String> seenBarcodes = new HashSet<>();
            int rowNumber = 0;
            for (String raw : lines) {
                rowNumber++;
                String line = raw.strip();
                if (line.isEmpty() || line.startsWith("#")) continue;
                if (rowNumber == 1 && line.startsWith("\uFEFF")) line = line.substring(1).strip();
                String[] cols = parseCsvLine(line);
                if (cols.length < 2) continue;
                if (rowNumber == 1 && (cols[0].equalsIgnoreCase("name") || cols[0].equalsIgnoreCase("product") || cols[0].equalsIgnoreCase("item"))) {
                    continue;
                }
                String name = cols[0].strip();
                if (name.isEmpty()) continue;
                String barcode = cols.length > 1 ? cols[1].strip() : "";
                String category = cols.length > 2 && !cols[2].isBlank() ? cols[2].strip() : "General";
                String unitStr = cols.length > 3 ? cols[3].strip() : "PIECE";
                Unit unit = unitStr.equalsIgnoreCase("kg") || unitStr.equalsIgnoreCase("kilogram") ? Unit.KILOGRAM : Unit.PIECE;
                long cost = cols.length > 4 && !cols[4].isBlank() ? Money.parse(cols[4].strip()) : 0;
                long sale = cols.length > 5 && !cols[5].isBlank() ? Money.parse(cols[5].strip()) : 0;
                long opening = cols.length > 6 && !cols[6].isBlank() ? unit.toBase(cols[6].strip()) : 0;
                long min = cols.length > 7 && !cols[7].isBlank() ? unit.toBase(cols[7].strip()) : 0;

                if (!barcode.isBlank()) {
                    if (!seenBarcodes.add(barcode)) {
                        throw new IllegalArgumentException("Duplicate barcode '" + barcode + "' at row " + rowNumber + " (" + name + ")");
                    }
                }
                drafts.add(new ProductDraft(name, barcode, category, unit, cost, sale, opening, min));
            }
            if (drafts.isEmpty()) throw new IllegalArgumentException("No valid product records found in CSV.");
            return service.importProducts(drafts);
        }, updated -> {
            accept(updated);
            status("Successfully imported " + products.size() + " products.");
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.initOwner(workspace.getScene().getWindow());
            alert.setTitle("Import Complete");
            alert.setHeaderText("Products Imported Successfully");
            alert.setContentText(products.size() + " total products are active, ordered in the FIFO Queue, and ready for instant barcode scanning.");
            style(alert);
            if (!Boolean.getBoolean("shop.uiTests")) alert.showAndWait();
        }, message -> status("Import failed: " + message));
    }

    private String[] parseCsvLine(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                tokens.add(sb.toString().trim());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        tokens.add(sb.toString().trim());
        return tokens.toArray(new String[0]);
    }

    public void close() { executor.shutdown(); externalExecutor.shutdownNow(); }
}
