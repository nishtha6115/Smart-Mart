import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Scanner;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * Main Class: ShoppingCartApplication
 *
 * 100% Console-based Core Java E-Commerce Shopping Cart System integrated with
 * MySQL via JDBC, atomic transactions, Scan & Pay console checkout, PIN-protected
 * Admin Panel, Collections, Stream API, Multithreading, and CSV File I/O.
 */
public class Main {

    private static final String ADMIN_PIN = "2502";
    private static final Pattern UPI_PATTERN = Pattern.compile("^[a-zA-Z0-9._-]{2,}@[a-zA-Z0-9.-]{2,}$");
    private static final Pattern CARD_LAST4_PATTERN = Pattern.compile("^\\d{4}$");
    private static final DateTimeFormatter TXN_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final InventoryManager inventoryManager;
    private final ShoppingCart cart;
    private final OrderManager orderManager;
    private final Scanner scanner;

    public Main() {
        ProductRepository productRepo = new ProductRepository();
        this.inventoryManager = new InventoryManager(productRepo);
        this.cart = new ShoppingCart();
        OrderRepository orderRepo = new OrderRepository();
        this.orderManager = new OrderManager(orderRepo, this.inventoryManager);
        this.scanner = new Scanner(System.in);
    }

    public static void main(String[] args) {
        try {
            Main app = new Main();
            app.run();
        } catch (DataAccessException e) {
            System.err.println("========================================================================");
            System.err.println("[Database Connection Error] Unable to connect to MySQL.");
            System.err.println("Details : " + e.getMessage());
            System.err.println("URL     : " + DBConnection.getUrl());
            System.err.println("User    : " + DBConnection.getUser());
            System.err.println("Please ensure MySQL is running, sql/smart_mart_schema.sql has been executed,");
            System.err.println("and db.properties contains valid credentials.");
            System.err.println("========================================================================");
        }
    }

    public void run() {
        printWelcomeBanner();

        boolean running = true;
        while (running) {
            displayMenu();
            int choice = readInt("Enter your choice (1-9): ", 1, 9);
            System.out.println();

            switch (choice) {
                case 1:
                    displayAvailableProducts();
                    break;
                case 2:
                    addProductToCart();
                    break;
                case 3:
                    removeProductFromCart();
                    break;
                case 4:
                    updateProductQuantity();
                    break;
                case 5:
                    viewShoppingCart();
                    break;
                case 6:
                    openAdminPanel();
                    break;
                case 7:
                    generateFinalBill();
                    break;
                case 8:
                    viewOrderHistory();
                    break;
                case 9:
                    exitApplication();
                    running = false;
                    break;
                default:
                    System.out.println("[Notice] Invalid choice. Please select between 1 and 9.");
            }

            if (running) {
                System.out.println("\nPress ENTER to return to the main menu...");
                scanner.nextLine();
            }
        }
    }

    // =========================================================================
    // MENU DISPLAY & PROMPTS
    // =========================================================================

    private void printWelcomeBanner() {
        System.out.println("========================================================================");
        System.out.println("         WELCOME TO SMART MART - CONSOLE SHOPPING CART SYSTEM           ");
        System.out.println("        Core Java + JDBC + MySQL (25CSE0202 Final Project Edition)      ");
        System.out.println("========================================================================");
    }

    private void displayMenu() {
        System.out.println("------------------------------------------------------------------------");
        System.out.println("                            MAIN MENU                                   ");
        System.out.println("------------------------------------------------------------------------");
        System.out.println("  1. Display Available Products (Browse / Sort / Search / Paginate)");
        System.out.println("  2. Add Product to Cart");
        System.out.println("  3. Remove Product from Cart");
        System.out.println("  4. Update Product Quantity");
        System.out.println("  5. View Shopping Cart (" + cart.getTotalUnits() + " items)");
        System.out.println("  6. Admin Panel (PIN Protected)");
        System.out.println("  7. Generate Final Bill (Checkout & Scan & Pay)");
        System.out.println("  8. View Order History & Analytics");
        System.out.println("  9. Exit");
        System.out.println("------------------------------------------------------------------------");
    }

    // =========================================================================
    // FEATURE 1: DISPLAY AVAILABLE PRODUCTS (+ SORT / SEARCH / TREE-MAP / PAGE)
    // =========================================================================

    private void displayAvailableProducts() {
        System.out.println("========================================================================");
        System.out.println("                         AVAILABLE PRODUCTS                             ");
        System.out.println("========================================================================");
        List<Product> products = inventoryManager.getAllProducts();
        printProductTable(products);

        if (products.isEmpty()) {
            return;
        }

        long inStockCount = products.stream().filter(p -> p.getStock() > 0).count();
        double totalAssetValue = inventoryManager.getTotalInventoryValue();
        System.out.printf("Total Products: %d | In-Stock: %d | Categories: %s | Warehouse Value: ₹%.2f\n",
                products.size(), inStockCount,
                String.join(", ", inventoryManager.getDistinctCategories()),
                totalAssetValue);

        System.out.print("\nFilter/Sort Options (1=Price Low-High, 2=Price High-Low, 3=By Name, 4=By Category, 5=Search, 6=Page View, 0=Done): ");
        String opt = scanner.nextLine().trim();
        switch (opt) {
            case "1":
                List<Product> asc = products.stream().sorted(Product.BY_PRICE_ASC).toList();
                System.out.println("\n--- Sorted by Price (Low to High) ---");
                printProductTable(asc);
                break;
            case "2":
                List<Product> desc = products.stream().sorted(Product.BY_PRICE_DESC).toList();
                System.out.println("\n--- Sorted by Price (High to Low) ---");
                printProductTable(desc);
                break;
            case "3":
                List<Product> byName = products.stream().sorted(Product.BY_NAME_ASC).toList();
                System.out.println("\n--- Sorted by Product Name (A-Z) ---");
                printProductTable(byName);
                break;
            case "4":
                displayCatalogGroupedByCategory();
                break;
            case "5":
                String keyword = readString("Enter search keyword (ID, Name, or Category): ");
                List<Product> matches = inventoryManager.searchProducts(keyword);
                System.out.println("\n--- Search Results for '" + keyword + "' ---");
                printProductTable(matches);
                break;
            case "6":
                int pageSize = readInt("Items per page (1-20): ", 1, 20);
                int totalPages = (int) Math.ceil((double) products.size() / pageSize);
                int pageNum = readInt("Page number (1-" + totalPages + "): ", 1, totalPages);
                List<Product> page = inventoryManager.getProductsPage(pageNum, pageSize, Product.BY_ID_ASC);
                System.out.printf("\n--- Catalog Page %d of %d ---\n", pageNum, totalPages);
                printProductTable(page);
                break;
            default:
                break;
        }
    }

    private void displayCatalogGroupedByCategory() {
        TreeMap<String, List<Product>> grouped = inventoryManager.getProductsGroupedByCategory();
        System.out.println("\n--- Catalog Grouped by Category (TreeMap Alphabetical) ---");
        for (Map.Entry<String, List<Product>> entry : grouped.entrySet()) {
            System.out.println("\n[" + entry.getKey().toUpperCase() + "] (" + entry.getValue().size() + " items)");
            printProductTable(entry.getValue());
        }
    }

    private void printProductTable(List<Product> products) {
        if (products.isEmpty()) {
            System.out.println("No products found matching your criteria.");
            return;
        }
        System.out.printf("%-6s | %-26s | %-12s | %-10s | %-7s | %-28s\n",
                "ID", "Product Name", "Category", "Price (₹)", "Stock", "Specifications");
        System.out.println("--------------------------------------------------------------------------------------------------------");
        for (Product p : products) {
            String stockDisplay = (p.getStock() == 0) ? "[OUT]" : String.valueOf(p.getStock());
            System.out.printf("%-6s | %-26s | %-12s | ₹%-9.2f | %-7s | %-28s\n",
                    p.getId(),
                    truncate(p.getName(), 26),
                    truncate(p.getCategory(), 12),
                    p.getPrice(),
                    stockDisplay,
                    truncate(p.getDetails(), 28));
        }
        System.out.println("--------------------------------------------------------------------------------------------------------");
    }

    // =========================================================================
    // FEATURE 2: ADD PRODUCT TO CART
    // =========================================================================

    private void addProductToCart() {
        System.out.println("========================================================================");
        System.out.println("                         ADD PRODUCT TO CART                            ");
        System.out.println("========================================================================");

        String productId = readString("Enter Product ID to add: ");
        try {
            Product product = inventoryManager.getProductById(productId);
            System.out.printf("Selected: %s | Price: ₹%.2f | Available Stock: %d\n",
                    product.getName(), product.getPrice(), product.getStock());

            if (product.getStock() <= 0) {
                System.out.println("[Error] Sorry, this product is currently OUT OF STOCK.");
                return;
            }

            int quantity = readInt("Enter required quantity: ", 1, product.getStock());
            cart.addItem(product, quantity);
            System.out.printf("[Success] Added %d unit(s) of '%s' to your shopping cart.\n",
                    quantity, product.getName());
            System.out.printf("Current Cart Subtotal: ₹%.2f\n", cart.calculateSubtotal());

        } catch (ProductNotFoundException | InvalidQuantityException | InsufficientStockException e) {
            System.err.println("[Error] " + e.getMessage());
        } catch (Exception e) {
            System.err.println("[Error] An unexpected error occurred: " + e.getMessage());
        }
    }

    // =========================================================================
    // FEATURE 3: REMOVE PRODUCT FROM CART
    // =========================================================================

    private void removeProductFromCart() {
        System.out.println("========================================================================");
        System.out.println("                       REMOVE PRODUCT FROM CART                         ");
        System.out.println("========================================================================");

        if (cart.isEmpty()) {
            System.out.println("[Notice] Your cart is currently empty. Nothing to remove.");
            return;
        }

        printCartSummaryShort();
        String productId = readString("Enter Product ID to remove from cart: ");
        try {
            cart.removeItem(productId);
            System.out.println("[Success] Product '" + productId.toUpperCase() + "' removed from cart.");
            System.out.printf("Updated Cart Subtotal: ₹%.2f\n", cart.calculateSubtotal());
        } catch (EmptyCartException | ProductNotFoundException e) {
            System.err.println("[Error] " + e.getMessage());
        }
    }

    // =========================================================================
    // FEATURE 4: UPDATE PRODUCT QUANTITY
    // =========================================================================

    private void updateProductQuantity() {
        System.out.println("========================================================================");
        System.out.println("                        UPDATE PRODUCT QUANTITY                         ");
        System.out.println("========================================================================");

        if (cart.isEmpty()) {
            System.out.println("[Notice] Your cart is currently empty.");
            return;
        }

        printCartSummaryShort();
        String productId = readString("Enter Product ID to update quantity: ");
        try {
            Product product = inventoryManager.getProductById(productId);
            int newQuantity = readInt("Enter new quantity (Enter 0 to remove): ", 0, product.getStock());

            if (newQuantity == 0) {
                cart.removeItem(productId);
                System.out.println("[Success] Item removed from cart.");
            } else {
                cart.updateQuantity(productId, newQuantity, product.getStock());
                System.out.printf("[Success] Quantity updated to %d for '%s'.\n", newQuantity, product.getName());
            }
            System.out.printf("Updated Cart Subtotal: ₹%.2f\n", cart.calculateSubtotal());

        } catch (ProductNotFoundException | EmptyCartException | InvalidQuantityException | InsufficientStockException e) {
            System.err.println("[Error] " + e.getMessage());
        }
    }

    // =========================================================================
    // FEATURE 5: VIEW SHOPPING CART
    // =========================================================================

    private void viewShoppingCart() {
        System.out.println("========================================================================");
        System.out.println("                          YOUR SHOPPING CART                            ");
        System.out.println("========================================================================");

        if (cart.isEmpty()) {
            System.out.println("Your cart is empty. Browse available products (Option 1) to add items!");
            return;
        }

        System.out.printf("%-4s | %-8s | %-22s | %-10s | %-6s | %-12s\n",
                "#", "ID", "Product Name", "Price (₹)", "Qty", "Total (₹)");
        System.out.println("------------------------------------------------------------------------");

        int index = 1;
        for (CartItem item : cart.getItems()) {
            System.out.printf("%-4d | %-8s | %-22s | ₹%-9.2f | %-6d | ₹%-11.2f\n",
                    index++,
                    item.getProduct().getId(),
                    truncate(item.getProduct().getName(), 22),
                    item.getProduct().getPrice(),
                    item.getQuantity(),
                    item.getTotalPrice());
        }

        System.out.println("------------------------------------------------------------------------");
        double subtotal = cart.calculateSubtotal();
        double discount = cart.calculateDiscount();
        double finalAmount = cart.calculateFinalAmount();

        System.out.printf("Total Units in Cart          : %d\n", cart.getTotalUnits());
        System.out.printf("Cart Subtotal                : ₹%.2f\n", subtotal);
        System.out.printf("Applied Discount             : -₹%.2f (%s)\n",
                discount, cart.getDiscountPolicy().getPolicyName());
        System.out.printf("Estimated Final Payable      : ₹%.2f\n", finalAmount);
        System.out.println("========================================================================");
    }

    // =========================================================================
    // FEATURE 6: WORKING CONSOLE ADMIN PANEL (PIN PROTECTED)
    // =========================================================================

    private void openAdminPanel() {
        System.out.println("========================================================================");
        System.out.println("                     ADMIN PANEL (PIN PROTECTED)                        ");
        System.out.println("========================================================================");

        boolean authenticated = false;
        for (int attempt = 1; attempt <= 3; attempt++) {
            String enteredPin = readString("Enter Admin PIN (or type CANCEL to exit): ");
            if ("CANCEL".equalsIgnoreCase(enteredPin)) {
                System.out.println("[Notice] Admin login cancelled.");
                return;
            }
            if (ADMIN_PIN.equals(enteredPin)) {
                authenticated = true;
                break;
            }
            System.out.printf("[Access Denied] Invalid PIN. Attempts remaining: %d\n", 3 - attempt);
        }

        if (!authenticated) {
            System.out.println("[Security] Too many failed attempts. Returning to main menu.");
            return;
        }

        boolean inAdmin = true;
        while (inAdmin) {
            System.out.println("\n------------------------------------------------------------------------");
            System.out.println("                        SMART MART ADMIN MENU                           ");
            System.out.println("------------------------------------------------------------------------");
            System.out.println("  1. Add New Product (Electronics / Clothing / General)");
            System.out.println("  2. Update Product Price (Direct or % Adjustment)");
            System.out.println("  3. Update / Restock Product Stock");
            System.out.println("  4. Remove / Discontinue Product");
            System.out.println("  5. Low-Stock Alerts (PriorityQueue), Category View & Top-3 Expensive");
            System.out.println("  6. View All Orders & Update Order Status (Cancel Restores Stock)");
            System.out.println("  7. Store & Sales Analytics Summary");
            System.out.println("  8. Export Inventory & Orders to CSV (data/)");
            System.out.println("  9. Import & Validate Products from CSV");
            System.out.println("  0. Return to Main Menu");
            System.out.println("------------------------------------------------------------------------");

            int adminChoice = readInt("Admin choice (0-9): ", 0, 9);
            System.out.println();

            switch (adminChoice) {
                case 1:
                    adminAddProduct();
                    break;
                case 2:
                    adminUpdatePrice();
                    break;
                case 3:
                    adminUpdateStock();
                    break;
                case 4:
                    adminRemoveProduct();
                    break;
                case 5:
                    adminInventoryReports();
                    break;
                case 6:
                    adminManageOrders();
                    break;
                case 7:
                    adminSalesSummary();
                    break;
                case 8:
                    adminExportCsv();
                    break;
                case 9:
                    adminImportCsv();
                    break;
                case 0:
                    inAdmin = false;
                    System.out.println("[Admin] Exiting Admin Panel.");
                    break;
                default:
                    break;
            }
        }
    }

    private void adminAddProduct() {
        System.out.println("--- Add New Product ---");
        String id;
        while (true) {
            id = readString("Enter new Product ID (e.g. P111): ").toUpperCase();
            if (!InventoryManager.isValidProductId(id)) {
                System.out.println("[Invalid Input] ID must start with 'P' followed by 2-10 letters/digits (e.g. P111).");
                continue;
            }
            if (inventoryManager.getRepository().existsById(id)) {
                System.out.println("[Duplicate] Product ID '" + id + "' already exists. Choose another.");
                continue;
            }
            break;
        }

        String name = readString("Enter Product Name: ");
        double price = readDouble("Enter Unit Price (₹ > 0): ", 0.01);
        int stock = readInt("Enter Initial Stock (>= 0): ", 0, 100000);

        System.out.println("Select Product Type: 1 = Electronics, 2 = Clothing, 3 = General/Other");
        int type = readInt("Type (1-3): ", 1, 3);

        try {
            Product product;
            if (type == 1) {
                int warranty = readInt("Enter Warranty (months): ", 0, 120);
                product = new ElectronicsProduct(id, name, price, stock, warranty);
            } else if (type == 2) {
                String size = readString("Enter Apparel Size (e.g. S, M, L, XL, 32): ");
                product = new ClothingProduct(id, name, price, stock, size);
            } else {
                String category = readString("Enter Category (e.g. Accessories, Groceries): ");
                product = new Product(id, name, price, stock, category);
            }
            inventoryManager.addProduct(product);
            System.out.println("[Success] Added product to MySQL: " + product);
        } catch (Exception e) {
            System.err.println("[Error] Could not add product: " + e.getMessage());
        }
    }

    private void adminUpdatePrice() {
        System.out.println("--- Update Product Price ---");
        String productId = readString("Enter Product ID to modify price: ");
        try {
            Product product = inventoryManager.getProductById(productId);
            System.out.printf("Found: %s | Current Price: ₹%.2f | Stock: %d\n",
                    product.getName(), product.getPrice(), product.getStock());

            int mode = readInt("Choose update mode (1 = Direct Price, 2 = % Adjustment): ", 1, 2);
            if (mode == 1) {
                double newPrice = readDouble("Enter new price in ₹ (> 0): ", 0.01);
                inventoryManager.updatePrice(productId, newPrice);
            } else {
                double pct = readDoubleRange("Enter percentage adjustment (e.g. 10 for +10%, -15 for -15%): ", -95.0, 500.0);
                inventoryManager.updatePrice(productId, pct, true);
            }
            Product updated = inventoryManager.getProductById(productId);
            System.out.printf("[Success] Updated price for '%s' (%s) to ₹%.2f in MySQL.\n",
                    updated.getName(), updated.getId(), updated.getPrice());
        } catch (ProductNotFoundException | InvalidPriceException | DataAccessException e) {
            System.err.println("[Error] " + e.getMessage());
        }
    }

    private void adminUpdateStock() {
        System.out.println("--- Update / Restock Product Stock ---");
        String productId = readString("Enter Product ID to update stock: ");
        try {
            Product product = inventoryManager.getProductById(productId);
            System.out.printf("Found: %s | Current Stock: %d\n", product.getName(), product.getStock());
            int newStock = readInt("Enter new total stock quantity (>= 0): ", 0, 1000000);
            inventoryManager.updateStock(productId, newStock);
            System.out.printf("[Success] Stock for '%s' (%s) updated to %d in MySQL.\n",
                    product.getName(), product.getId(), newStock);
        } catch (ProductNotFoundException | InvalidQuantityException | DataAccessException e) {
            System.err.println("[Error] " + e.getMessage());
        }
    }

    private void adminRemoveProduct() {
        System.out.println("--- Remove / Discontinue Product ---");
        String productId = readString("Enter Product ID to remove: ");
        try {
            Product product = inventoryManager.getProductById(productId);
            System.out.println("Target Product: " + product);
            String confirm = readString("Are you sure you want to delete this product? (Y/N): ");
            if (!"Y".equalsIgnoreCase(confirm)) {
                System.out.println("[Notice] Deletion cancelled.");
                return;
            }
            boolean deleted = inventoryManager.removeProduct(productId);
            if (deleted) {
                System.out.println("[Success] Product '" + product.getId() + "' deleted from MySQL.");
            } else {
                System.out.println("[Notice] Product could not be removed.");
            }
        } catch (ProductNotFoundException | DataAccessException e) {
            System.err.println("[Error] " + e.getMessage());
        }
    }

    private void adminInventoryReports() {
        int threshold = readInt("Enter low-stock alert threshold (e.g. 15): ", 0, 1000);
        PriorityQueue<Product> lowStockQueue = inventoryManager.getLowStockPriorityQueue(threshold);
        System.out.println("\n--- Low-Stock Alerts (PriorityQueue Min-Heap by Stock) ---");
        if (lowStockQueue.isEmpty()) {
            System.out.println("All products have stock above " + threshold + ".");
        } else {
            while (!lowStockQueue.isEmpty()) {
                Product p = lowStockQueue.poll();
                System.out.printf("  [ALERT Stock=%-3d] %-6s | %-24s | ₹%.2f\n",
                        p.getStock(), p.getId(), p.getName(), p.getPrice());
            }
        }

        System.out.println("\n--- Top-3 Most Expensive Products (Stream sorted + limit) ---");
        List<Product> top3 = inventoryManager.getTopExpensiveProducts(3);
        top3.forEach(p -> System.out.println("  " + p));

        displayCatalogGroupedByCategory();
    }

    private void adminManageOrders() {
        List<Order> orders = orderManager.refreshOrderHistory();
        if (orders.isEmpty()) {
            System.out.println("No orders found in MySQL.");
            return;
        }
        printOrdersTable(orders);

        String choice = readString("Do you want to update an Order Status? (Y/N): ");
        if (!"Y".equalsIgnoreCase(choice)) {
            return;
        }
        String orderId = readString("Enter Order ID (e.g. ORD-1001): ");
        Optional<Order> existing = orderManager.findOrderById(orderId);
        if (existing.isEmpty()) {
            System.out.println("[Notice] Order '" + orderId + "' not found.");
            return;
        }

        Order order = existing.get();
        System.out.printf("Current Order: %s | Customer: %s | Status: %s | Amount: ₹%.2f\n",
                order.getOrderId(), order.getCustomerName(), order.getOrderStatus(), order.getFinalAmount());
        System.out.println("Select New Status: 1=CONFIRMED, 2=SHIPPED, 3=DELIVERED, 4=CANCELLED (restores stock)");
        int statusOpt = readInt("Choice (1-4): ", 1, 4);

        String newStatus;
        switch (statusOpt) {
            case 1:
                newStatus = Order.STATUS_CONFIRMED;
                break;
            case 2:
                newStatus = Order.STATUS_SHIPPED;
                break;
            case 3:
                newStatus = Order.STATUS_DELIVERED;
                break;
            default:
                newStatus = Order.STATUS_CANCELLED;
                break;
        }

        try {
            boolean updated = orderManager.updateOrderStatus(order.getOrderId(), newStatus);
            if (updated) {
                System.out.println("[Success] Order '" + order.getOrderId() + "' status updated to " + newStatus + ".");
                if (Order.STATUS_CANCELLED.equals(newStatus)) {
                    System.out.println("[Transaction] Stock for all items in '" + order.getOrderId() + "' has been restored in MySQL.");
                }
            } else {
                System.out.println("[Notice] Could not update order status.");
            }
        } catch (IllegalStateException | DataAccessException e) {
            System.err.println("[Error] " + e.getMessage());
        }
    }

    private void adminSalesSummary() {
        List<Order> orders = orderManager.refreshOrderHistory();
        System.out.println("--- STORE & SALES ANALYTICS SUMMARY ---");
        System.out.printf("Catalog Products        : %d\n", inventoryManager.getAllProducts().size());
        System.out.printf("Total Warehouse Value   : ₹%.2f\n", inventoryManager.getTotalInventoryValue());
        System.out.printf("Total Orders Placed     : %d (Cancelled: %d)\n",
                orders.size(), orderManager.getCancelledOrderCount());
        System.out.printf("Active Sales Revenue    : ₹%.2f\n", orderManager.getTotalRevenue());
        System.out.printf("Average Active Order    : ₹%.2f\n", orderManager.getAverageOrderValue());
        System.out.printf("Active Units Sold       : %d\n", orderManager.getTotalUnitsSold());
        orderManager.getHighestValueOrder().ifPresent(o ->
                System.out.printf("Highest Active Order    : ₹%.2f (%s by %s)\n",
                        o.getFinalAmount(), o.getOrderId(), o.getCustomerName()));
    }

    private void adminExportCsv() {
        String invPath = "data/inventory_export.csv";
        String ordPath = "data/orders_export.csv";
        try {
            int prodCount = inventoryManager.exportInventoryToCsv(invPath);
            int ordCount = orderManager.exportOrdersToCsv(ordPath);
            System.out.printf("[Success] Exported %d products to '%s'.\n", prodCount, invPath);
            System.out.printf("[Success] Exported %d orders to '%s'.\n", ordCount, ordPath);
        } catch (IOException e) {
            System.err.println("[File I/O Error] Failed to export CSV: " + e.getMessage());
        }
    }

    private void adminImportCsv() {
        String defaultPath = "data/products.txt";
        System.out.print("Enter CSV file path to import (press ENTER for '" + defaultPath + "'): ");
        String path = scanner.nextLine().trim();
        if (path.isEmpty()) {
            path = defaultPath;
        }
        try {
            int[] result = inventoryManager.importProductsFromCsv(path);
            System.out.printf("[Success] Imported/updated %d valid product(s) into MySQL (Skipped invalid rows: %d).\n",
                    result[0], result[1]);
        } catch (IOException e) {
            System.err.println("[File I/O Error] Could not read '" + path + "': " + e.getMessage());
        } catch (DataAccessException e) {
            System.err.println("[Database Error] Failed saving imported products: " + e.getMessage());
        }
    }

    // =========================================================================
    // FEATURE 7: CONSOLE CHECKOUT + DISCOUNT POLICY + SCAN & PAY FLOW
    // =========================================================================

    private void generateFinalBill() {
        System.out.println("========================================================================");
        System.out.println("                    CHECKOUT & FINAL BILL GENERATION                    ");
        System.out.println("========================================================================");

        if (cart.isEmpty()) {
            System.out.println("[Error] Cannot checkout: your shopping cart is empty.");
            return;
        }

        // Allow choosing polymorphic DiscountPolicy before checkout summary
        System.out.println("Select Discount Policy:");
        System.out.println("  1. Standard Tiered Slab Discount (0% < ₹1000, 5% ₹1000-₹4999, 10% >= ₹5000)");
        System.out.println("  2. Apply Promo Code (PercentageDiscount)");
        int policyChoice = readInt("Choose policy (1-2): ", 1, 2);
        if (policyChoice == 2) {
            String promo = readString("Enter Promo Code (SMART10 = 10%, SMART15 = 15%, FEST20 = 20%): ").toUpperCase();
            if ("SMART10".equals(promo)) {
                cart.setDiscountPolicy(new PercentageDiscount(10.0));
            } else if ("SMART15".equals(promo)) {
                cart.setDiscountPolicy(new PercentageDiscount(15.0));
            } else if ("FEST20".equals(promo)) {
                cart.setDiscountPolicy(new PercentageDiscount(20.0));
            } else {
                System.out.println("[Notice] Invalid promo code '" + promo + "'. Keeping Tiered Slab Discount.");
                cart.setDiscountPolicy(new TieredDiscountPolicy());
            }
        } else {
            cart.setDiscountPolicy(new TieredDiscountPolicy());
        }

        viewShoppingCart();

        String customerName = readString("Enter Customer Name: ");
        double finalAmount = cart.calculateFinalAmount();

        System.out.println("\nSelect Payment Method:");
        System.out.println("  1. Scan & Pay (Console UPI QR)");
        System.out.println("  2. Cash on Delivery / Counter Cash");
        System.out.println("  3. Card / NetBanking");
        int payChoice = readInt("Choose payment option (1-3): ", 1, 3);

        String paymentMethod;
        String paymentReference;

        if (payChoice == 1) {
            paymentMethod = "SCAN & PAY (UPI)";
            paymentReference = runScanAndPayConsoleFlow(finalAmount);
            if (paymentReference == null) {
                System.out.println("[Notice] Scan & Pay cancelled. Cart items are preserved.");
                return;
            }
        } else if (payChoice == 3) {
            paymentMethod = "CARD / NETBANKING";
            String last4 = readValidatedCardLast4();
            if (last4 == null) {
                System.out.println("[Notice] Card payment cancelled. Cart items are preserved.");
                return;
            }
            paymentReference = "CARD-" + last4 + "-" + ThreadLocalRandom.current().nextInt(1000, 9999);
            System.out.println("[Payment] Card ****" + last4 + " authorized. Ref: " + paymentReference);
        } else {
            paymentMethod = "CASH";
            paymentReference = "CASH-" + ThreadLocalRandom.current().nextInt(1000, 9999);
        }

        String confirm = readString("\nConfirm payment and commit order to MySQL? (Y/N): ");
        if (!"Y".equalsIgnoreCase(confirm)) {
            System.out.println("[Notice] Order checkout cancelled before commit. Cart items are preserved.");
            return;
        }

        try {
            System.out.println("\n--- Initiating Multithreaded Transactional Order Processing ---");
            Order order = orderManager.processCheckout(customerName, cart, paymentMethod, paymentReference);

            System.out.println();
            System.out.println(order.generateInvoiceString());

            cart.clear();
            System.out.println("[Success] Order committed to MySQL and shopping cart has been cleared!");

        } catch (EmptyCartException | InsufficientStockException | ProductNotFoundException e) {
            System.err.println("[Checkout Failed] " + e.getMessage());
            System.err.println("[Notice] All changes rolled back safely. Your cart is preserved.");
        } catch (DataAccessException e) {
            System.err.println("[Database Error] Checkout transaction rolled back: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("[Checkout Error] Failed to complete checkout: " + e.getMessage());
        }
    }

    /**
     * Console ASCII Scan & Pay flow: displays QR box with generated reference ID,
     * validates UPI ID with regex, and returns verified transaction reference (or null if cancelled).
     */
    private String runScanAndPayConsoleFlow(double amount) {
        String txnRef = "UPI-" + LocalDateTime.now().format(TXN_TIME_FORMAT)
                + "-" + ThreadLocalRandom.current().nextInt(100, 999);

        System.out.println();
        System.out.println(buildScanAndPayQrBox(amount, txnRef));

        while (true) {
            String upiId = readString("Enter your UPI ID to pay (e.g. name@okaxis) or type CANCEL: ");
            if ("CANCEL".equalsIgnoreCase(upiId)) {
                return null;
            }
            if (!isValidUpiId(upiId)) {
                System.out.println("[Invalid UPI ID] Format must look like username@bank (e.g. rahul@oksbi). Try again.");
                continue;
            }
            String enteredRef = readString("Enter/Confirm Transaction Reference shown above (" + txnRef + ") or CANCEL: ");
            if ("CANCEL".equalsIgnoreCase(enteredRef)) {
                return null;
            }
            if (!txnRef.equalsIgnoreCase(enteredRef.trim())) {
                System.out.println("[Mismatch] Entered reference did not match '" + txnRef + "'. Please try again.");
                continue;
            }
            System.out.printf("[UPI Verified] Paid ₹%.2f from %s | Ref: %s\n", amount, upiId, txnRef);
            return txnRef + " (" + upiId + ")";
        }
    }

    public static String buildScanAndPayQrBox(double amount, String txnRef) {
        StringBuilder qr = new StringBuilder();
        qr.append("+--------------------------------------------------+\n");
        qr.append("|           SMART MART - SCAN & PAY (UPI)          |\n");
        qr.append("+--------------------------------------------------+\n");
        qr.append("|   +---------+   ##  ##  ##   +---------+         |\n");
        qr.append("|   | ####### |     ##  ##     | ####### |         |\n");
        qr.append("|   | #     # |   ####  ####   | #     # |         |\n");
        qr.append("|   | ####### |   ##  ####     | ####### |         |\n");
        qr.append("|   +---------+     ##  ##     +---------+         |\n");
        qr.append("|     ##  ####  ##  ##  ####  ##  ##  ##           |\n");
        qr.append("|   ####  ##  ####    ##  ##  ####  ####           |\n");
        qr.append("|   +---------+   ####  ##  ##  ##  ##             |\n");
        qr.append("|   | ####### |   ##  ####  ##    ####             |\n");
        qr.append("|   | #     # |     ##  ##  ####  ##               |\n");
        qr.append("|   | ####### |   ##  ####    ##  ####             |\n");
        qr.append("|   +---------+   ####  ##  ##  ##  ##             |\n");
        qr.append("+--------------------------------------------------+\n");
        qr.append(String.format("| Merchant : %-37s |\n", "SMART MART RETAIL (smartmart@upi)"));
        qr.append(String.format("| Amount   : ₹%-36.2f |\n", amount));
        qr.append(String.format("| Ref ID   : %-37s |\n", txnRef));
        qr.append("+--------------------------------------------------+");
        return qr.toString();
    }

    public static boolean isValidUpiId(String upiId) {
        return upiId != null && UPI_PATTERN.matcher(upiId.trim()).matches();
    }

    public static boolean isValidCardLast4(String last4) {
        return last4 != null && CARD_LAST4_PATTERN.matcher(last4.trim()).matches();
    }

    private String readValidatedCardLast4() {
        while (true) {
            String input = readString("Enter last 4 digits of Card (or type CANCEL): ");
            if ("CANCEL".equalsIgnoreCase(input)) {
                return null;
            }
            if (isValidCardLast4(input)) {
                return input.trim();
            }
            System.out.println("[Invalid Card Input] Please enter exactly 4 numeric digits.");
        }
    }

    // =========================================================================
    // FEATURE 8: VIEW ORDER HISTORY & ANALYTICS
    // =========================================================================

    private void viewOrderHistory() {
        System.out.println("========================================================================");
        System.out.println("                      ORDER HISTORY & ANALYTICS                         ");
        System.out.println("========================================================================");

        List<Order> orders = orderManager.refreshOrderHistory();
        if (orders.isEmpty()) {
            System.out.println("No past orders found. Complete a checkout (Option 7) to place an order.");
            return;
        }

        printOrdersTable(orders);

        double totalRevenue = orderManager.getTotalRevenue();
        double avgOrderVal = orderManager.getAverageOrderValue();
        int totalUnits = orderManager.getTotalUnitsSold();
        Optional<Order> highestOrder = orderManager.getHighestValueOrder();

        System.out.println("\n--- STORE ANALYTICS SUMMARY (STREAM API) ---");
        System.out.printf("Total Orders Placed     : %d (Cancelled: %d)\n",
                orders.size(), orderManager.getCancelledOrderCount());
        System.out.printf("Active Revenue          : ₹%.2f\n", totalRevenue);
        System.out.printf("Average Order Value     : ₹%.2f\n", avgOrderVal);
        System.out.printf("Active Units Sold       : %d\n", totalUnits);
        highestOrder.ifPresent(o -> System.out.printf("Highest Active Order    : ₹%.2f (%s by %s)\n",
                o.getFinalAmount(), o.getOrderId(), o.getCustomerName()));
        System.out.println("--------------------------------------------");

        String lookupChoice = readString("Do you want to view a full invoice for an Order ID? (Y/N): ");
        if ("Y".equalsIgnoreCase(lookupChoice)) {
            String targetId = readString("Enter Order ID (e.g. ORD-1001): ");
            Optional<Order> matched = orderManager.findOrderById(targetId);
            if (matched.isPresent()) {
                System.out.println();
                System.out.println(matched.get().generateInvoiceString());
            } else {
                System.out.println("[Notice] Order ID '" + targetId + "' not found in history.");
            }
        }
    }

    private void printOrdersTable(List<Order> orders) {
        System.out.printf("%-10s | %-19s | %-16s | %-10s | %-16s | %-5s | %-11s\n",
                "Order ID", "Date & Time", "Customer Name", "Status", "Payment", "Items", "Final (₹)");
        System.out.println("--------------------------------------------------------------------------------------------------------");
        for (Order o : orders) {
            System.out.printf("%-10s | %-19s | %-16s | %-10s | %-16s | %-5d | ₹%-10.2f\n",
                    o.getOrderId(),
                    o.getOrderDate(),
                    truncate(o.getCustomerName(), 16),
                    o.getOrderStatus(),
                    truncate(o.getPaymentMethod(), 16),
                    o.getPurchasedItems().size(),
                    o.getFinalAmount());
        }
        System.out.println("--------------------------------------------------------------------------------------------------------");
    }

    // =========================================================================
    // FEATURE 9: EXIT APPLICATION
    // =========================================================================

    private void exitApplication() {
        System.out.println("========================================================================");
        System.out.println("             THANK YOU FOR VISITING SMART MART SHOPPING SYSTEM          ");
        System.out.println("========================================================================");
        orderManager.shutdown();
        System.out.println("All data persisted safely in MySQL. Goodbye!");
    }

    // =========================================================================
    // HELPER & ROBUST INPUT METHODS (WITH RETRY LOOPS)
    // =========================================================================

    private void printCartSummaryShort() {
        System.out.println("Current Cart Contents:");
        for (CartItem item : cart.getItems()) {
            System.out.printf("  - [%s] %s | Qty: %d | Unit: ₹%.2f\n",
                    item.getProduct().getId(), item.getProduct().getName(),
                    item.getQuantity(), item.getProduct().getPrice());
        }
        System.out.println();
    }

    private int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                int value = Integer.parseInt(input);
                if (value >= min && value <= max) {
                    return value;
                }
                System.out.printf("[Invalid Input] Please enter an integer between %d and %d.\n", min, max);
            } catch (NumberFormatException e) {
                System.out.println("[Invalid Input] Please enter a valid whole number.");
            }
        }
    }

    private double readDouble(String prompt, double min) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                double value = Double.parseDouble(input);
                if (value >= min) {
                    return value;
                }
                System.out.printf("[Invalid Input] Please enter a number >= %.2f.\n", min);
            } catch (NumberFormatException e) {
                System.out.println("[Invalid Input] Please enter a valid decimal number.");
            }
        }
    }

    private double readDoubleRange(String prompt, double min, double max) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                double value = Double.parseDouble(input);
                if (value >= min && value <= max) {
                    return value;
                }
                System.out.printf("[Invalid Input] Please enter a number between %.2f and %.2f.\n", min, max);
            } catch (NumberFormatException e) {
                System.out.println("[Invalid Input] Please enter a valid decimal number.");
            }
        }
    }

    private String readString(String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            if (!input.isEmpty()) {
                return input;
            }
            System.out.println("[Invalid Input] Input cannot be empty. Please try again.");
        }
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return "";
        }
        if (s.length() <= maxLen) {
            return s;
        }
        return s.substring(0, Math.max(0, maxLen - 2)) + "..";
    }
}
