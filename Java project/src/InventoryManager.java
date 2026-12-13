import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Class: InventoryManager
 *
 * Manages product stock, catalog CRUD/queries, price updates, CSV import/export,
 * and Stream/Collection analytics backed by ProductRepository (MySQL).
 *
 * Demonstrates:
 * - Synchronization & intrinsic locks (Java CHO #5)
 * - Custom Exceptions (OOPS CHO #9)
 * - Method Overloading (OOPS CHO #5)
 * - Collections: TreeMap, PriorityQueue, Comparators, List
 * - Lambda expressions, Method References & Stream API (Java CHO #10)
 * - File I/O with BufferedReader / BufferedWriter & Regex validation
 */
public class InventoryManager {

    private static final Pattern PRODUCT_ID_PATTERN = Pattern.compile("^P[A-Z0-9]{2,10}$");

    private final ProductRepository repository;
    private final Object inventoryLock = new Object();

    public InventoryManager(ProductRepository repository) {
        this.repository = repository;
    }

    public ProductRepository getRepository() {
        return repository;
    }

    public List<Product> getAllProducts() {
        return repository.findAll();
    }

    public Product getProductById(String id) throws ProductNotFoundException {
        return repository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException("Product with ID '" + id + "' was not found."));
    }

    public boolean isStockAvailable(String id, int quantity) throws ProductNotFoundException {
        Product product = getProductById(id);
        return product.getStock() >= quantity;
    }

    /**
     * Adds a new product to the MySQL catalog after validating ID format and uniqueness.
     */
    public synchronized void addProduct(Product product) throws InvalidPriceException, InvalidQuantityException {
        if (product == null || !isValidProductId(product.getId())) {
            throw new IllegalArgumentException("Product ID must match pattern P followed by 2-10 alphanumeric characters (e.g. P111).");
        }
        if (product.getName() == null || product.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Product name cannot be empty.");
        }
        if (product.getPrice() <= 0) {
            throw new InvalidPriceException("Price must be greater than zero.");
        }
        if (product.getStock() < 0) {
            throw new InvalidQuantityException("Initial stock cannot be negative.");
        }
        if (repository.existsById(product.getId())) {
            throw new IllegalArgumentException("Product ID '" + product.getId() + "' already exists in catalog.");
        }
        repository.save(product);
    }

    /**
     * Updates absolute stock level for an existing product.
     */
    public synchronized void updateStock(String productId, int newStock)
            throws ProductNotFoundException, InvalidQuantityException {
        if (newStock < 0) {
            throw new InvalidQuantityException("Stock cannot be negative.");
        }
        Product product = getProductById(productId);
        product.setStock(newStock);
        repository.update(product);
    }

    /**
     * Removes a product from the catalog if not protected by order history FK.
     */
    public synchronized boolean removeProduct(String productId) throws ProductNotFoundException {
        if (!repository.existsById(productId)) {
            throw new ProductNotFoundException("Product with ID '" + productId + "' was not found.");
        }
        return repository.deleteById(productId);
    }

    /**
     * Thread-safe standalone stock deduction using a JDBC transaction.
     */
    public synchronized boolean deductStock(String productId, int quantity)
            throws ProductNotFoundException, InsufficientStockException {

        synchronized (inventoryLock) {
            try (Connection conn = DBConnection.getConnection()) {
                boolean originalAutoCommit = conn.getAutoCommit();
                conn.setAutoCommit(false);
                try {
                    boolean result = deductStock(conn, productId, quantity);
                    conn.commit();
                    return result;
                } catch (ProductNotFoundException | InsufficientStockException | SQLException e) {
                    try {
                        conn.rollback();
                    } catch (SQLException rollbackEx) {
                        e.addSuppressed(rollbackEx);
                    }
                    throw e;
                } finally {
                    conn.setAutoCommit(originalAutoCommit);
                }
            } catch (SQLException e) {
                throw new DataAccessException("Failed to deduct stock for '" + productId + "': " + e.getMessage(), e);
            }
        }
    }

    /**
     * Method Overloading: Deducts stock inside an existing caller-managed JDBC transaction.
     */
    public boolean deductStock(Connection conn, String productId, int quantity)
            throws ProductNotFoundException, InsufficientStockException, SQLException {

        synchronized (inventoryLock) {
            Product product = repository.findByIdForUpdate(conn, productId)
                    .orElseThrow(() -> new ProductNotFoundException("Product with ID '" + productId + "' was not found."));

            if (product.getStock() < quantity) {
                throw new InsufficientStockException(String.format(
                        "Insufficient stock for %s (%s). Available: %d, Requested: %d",
                        product.getName(), productId, product.getStock(), quantity));
            }

            boolean updated = repository.deductStockInTransaction(conn, productId, quantity);
            if (!updated) {
                throw new InsufficientStockException(String.format(
                        "Insufficient stock for %s (%s) during concurrent update.",
                        product.getName(), productId));
            }
            return true;
        }
    }

    /**
     * Restores stock atomically in MySQL.
     */
    public synchronized void restoreStock(String productId, int quantity) throws ProductNotFoundException {
        synchronized (inventoryLock) {
            try (Connection conn = DBConnection.getConnection()) {
                boolean originalAutoCommit = conn.getAutoCommit();
                conn.setAutoCommit(false);
                try {
                    repository.findByIdForUpdate(conn, productId)
                            .orElseThrow(() -> new ProductNotFoundException("Product with ID '" + productId + "' was not found."));
                    repository.restoreStockInTransaction(conn, productId, quantity);
                    conn.commit();
                } catch (ProductNotFoundException | SQLException e) {
                    try {
                        conn.rollback();
                    } catch (SQLException rollbackEx) {
                        e.addSuppressed(rollbackEx);
                    }
                    throw e;
                } finally {
                    conn.setAutoCommit(originalAutoCommit);
                }
            } catch (SQLException e) {
                throw new DataAccessException("Failed to restore stock for '" + productId + "': " + e.getMessage(), e);
            }
        }
    }

    /**
     * Method Overloading 1: Updates product price directly in MySQL.
     */
    public synchronized void updatePrice(String productId, double newPrice)
            throws ProductNotFoundException, InvalidPriceException {

        if (newPrice <= 0) {
            throw new InvalidPriceException("Invalid price: ₹" + newPrice + ". Product price must be greater than zero.");
        }
        Product product = getProductById(productId);
        product.setPrice(newPrice);
        repository.update(product);
    }

    /**
     * Method Overloading 2: Updates product price by percentage adjustment.
     */
    public synchronized void updatePrice(String productId, double percentageAdjustment, boolean isPercentage)
            throws ProductNotFoundException, InvalidPriceException {

        Product product = getProductById(productId);
        double calculatedPrice = product.getPrice() * (1.0 + (percentageAdjustment / 100.0));
        updatePrice(productId, Math.round(calculatedPrice * 100.0) / 100.0);
    }

    // =========================================================
    // Collections (TreeMap, PriorityQueue) & Stream Pipelines
    // =========================================================

    /**
     * Groups products alphabetically by category using TreeMap and Stream Collectors.
     */
    public TreeMap<String, List<Product>> getProductsGroupedByCategory() {
        return repository.findAll().stream()
                .collect(Collectors.groupingBy(
                        Product::getCategory,
                        () -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER),
                        Collectors.toList()
                ));
    }

    /**
     * Builds a min-heap PriorityQueue ordered by lowest stock first for admin restock alerts.
     */
    public PriorityQueue<Product> getLowStockPriorityQueue(int threshold) {
        PriorityQueue<Product> pq = new PriorityQueue<>(Product.BY_STOCK_ASC);
        repository.findAll().stream()
                .filter(p -> p.getStock() <= threshold)
                .forEach(pq::offer);
        return pq;
    }

    public List<Product> getLowStockProducts(int threshold) {
        return repository.findAll().stream()
                .filter(p -> p.getStock() <= threshold)
                .sorted(Product.BY_STOCK_ASC)
                .collect(Collectors.toList());
    }

    public double getTotalInventoryValue() {
        return repository.findAll().stream()
                .mapToDouble(p -> p.getPrice() * p.getStock())
                .sum();
    }

    public List<Product> getProductsByCategory(String category) {
        return repository.findAll().stream()
                .filter(p -> p.getCategory().equalsIgnoreCase(category))
                .sorted(Product.BY_ID_ASC)
                .collect(Collectors.toList());
    }

    /**
     * Distinct sorted category names using Stream map, distinct, sorted.
     */
    public List<String> getDistinctCategories() {
        return repository.findAll().stream()
                .map(Product::getCategory)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
    }

    /**
     * Searches catalog by keyword in name, ID, or category via Stream filter.
     */
    public List<Product> searchProducts(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return getAllProducts();
        }
        String query = keyword.trim().toLowerCase();
        return repository.findAll().stream()
                .filter(p -> p.getId().toLowerCase().contains(query)
                        || p.getName().toLowerCase().contains(query)
                        || p.getCategory().toLowerCase().contains(query))
                .sorted(Product.BY_NAME_ASC)
                .collect(Collectors.toList());
    }

    /**
     * Paginates sorted products using Stream sorted, skip, and limit.
     */
    public List<Product> getProductsPage(int pageNumber, int pageSize, Comparator<Product> comparator) {
        int safePage = Math.max(1, pageNumber);
        int safeSize = Math.max(1, pageSize);
        Comparator<Product> sortOrder = (comparator != null) ? comparator : Product.BY_ID_ASC;
        return repository.findAll().stream()
                .sorted(sortOrder)
                .skip((long) (safePage - 1) * safeSize)
                .limit(safeSize)
                .collect(Collectors.toList());
    }

    /**
     * Top-N most expensive products using Stream sorted and limit.
     */
    public List<Product> getTopExpensiveProducts(int limit) {
        return repository.findAll().stream()
                .sorted(Product.BY_PRICE_DESC)
                .limit(Math.max(1, limit))
                .collect(Collectors.toList());
    }

    // =========================================================
    // File I/O: CSV Export & Import with Validation
    // =========================================================

    /**
     * Exports current MySQL product inventory to a CSV file using BufferedWriter / FileWriter.
     */
    public int exportInventoryToCsv(String filePath) throws IOException {
        List<Product> products = getAllProducts();
        File file = new File(filePath);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            writer.write("# Product Catalog Export: ID,Name,Price,Stock,Category,ExtraAttribute");
            writer.newLine();
            for (Product p : products) {
                writer.write(p.toCsvString());
                writer.newLine();
            }
        }
        return products.size();
    }

    /**
     * Imports & validates products from a CSV file using BufferedReader / FileReader
     * and persists valid records to MySQL via ProductRepository.
     *
     * @return int[2] -> [0] = importedCount, [1] = skippedInvalidCount
     */
    public int[] importProductsFromCsv(String filePath) throws IOException {
        List<Product> validProducts = new ArrayList<>();
        int skipped = 0;

        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.toLowerCase().startsWith("id,")) {
                    continue;
                }
                try {
                    Product parsed = parseAndValidateCsvProduct(trimmed);
                    validProducts.add(parsed);
                } catch (IllegalArgumentException e) {
                    skipped++;
                }
            }
        }

        if (!validProducts.isEmpty()) {
            repository.saveAll(validProducts);
        }
        return new int[]{validProducts.size(), skipped};
    }

    /**
     * Parses and validates a single CSV product line using regex & wrapper parsing.
     */
    public static Product parseAndValidateCsvProduct(String csvLine) {
        if (csvLine == null || csvLine.trim().isEmpty()) {
            throw new IllegalArgumentException("Empty CSV row.");
        }
        String[] parts = csvLine.split(",");
        if (parts.length < 5) {
            throw new IllegalArgumentException("Expected at least 5 CSV columns: ID,Name,Price,Stock,Category[,Extra]");
        }
        String id = parts[0].trim().toUpperCase();
        String name = parts[1].trim();
        String priceStr = parts[2].trim();
        String stockStr = parts[3].trim();
        String category = parts[4].trim();
        String extra = (parts.length > 5) ? parts[5].trim() : "N/A";

        if (!isValidProductId(id)) {
            throw new IllegalArgumentException("Invalid product ID format: " + id);
        }
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Product name cannot be empty.");
        }
        double price;
        int stock;
        try {
            price = Double.parseDouble(priceStr);
            stock = Integer.parseInt(stockStr);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid numeric price or stock in row: " + csvLine, e);
        }
        if (price <= 0 || stock < 0) {
            throw new IllegalArgumentException("Price must be > 0 and stock >= 0.");
        }
        return ProductRepository.buildProduct(id, name, price, stock, category, extra);
    }

    public static boolean isValidProductId(String id) {
        return id != null && PRODUCT_ID_PATTERN.matcher(id.trim().toUpperCase()).matches();
    }
}
