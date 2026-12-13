import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Class: ProductRepository
 *
 * Implements GenericRepository<Product, String> backed by MySQL via JDBC and PreparedStatement.
 *
 * Demonstrates:
 * - Generics (Java CHO #9)
 * - JDBC CRUD Operations with PreparedStatement & try-with-resources
 * - Transactions (setAutoCommit(false), commit, rollback, finally setAutoCommit(true))
 * - Polymorphic entity reconstruction (OOPS CHO #4, #6)
 * - Exception chaining with DataAccessException (OOPS CHO #8)
 */
public class ProductRepository implements GenericRepository<Product, String> {

    private static final String SQL_INSERT =
            "INSERT INTO products (id, name, price, stock, category, extra_attribute) VALUES (?, ?, ?, ?, ?, ?)";
    private static final String SQL_UPSERT =
            "INSERT INTO products (id, name, price, stock, category, extra_attribute) VALUES (?, ?, ?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE name = VALUES(name), price = VALUES(price), stock = VALUES(stock), "
            + "category = VALUES(category), extra_attribute = VALUES(extra_attribute)";
    private static final String SQL_FIND_BY_ID =
            "SELECT id, name, price, stock, category, extra_attribute FROM products WHERE UPPER(id) = UPPER(?)";
    private static final String SQL_FIND_BY_ID_FOR_UPDATE =
            "SELECT id, name, price, stock, category, extra_attribute FROM products WHERE UPPER(id) = UPPER(?) FOR UPDATE";
    private static final String SQL_FIND_ALL =
            "SELECT id, name, price, stock, category, extra_attribute FROM products ORDER BY id ASC";
    private static final String SQL_UPDATE =
            "UPDATE products SET name = ?, price = ?, stock = ?, category = ?, extra_attribute = ? WHERE UPPER(id) = UPPER(?)";
    private static final String SQL_DEDUCT_STOCK =
            "UPDATE products SET stock = stock - ? WHERE UPPER(id) = UPPER(?) AND stock >= ?";
    private static final String SQL_RESTORE_STOCK =
            "UPDATE products SET stock = stock + ? WHERE UPPER(id) = UPPER(?)";
    private static final String SQL_DELETE_BY_ID =
            "DELETE FROM products WHERE UPPER(id) = UPPER(?)";
    private static final String SQL_EXISTS_BY_ID =
            "SELECT 1 FROM products WHERE UPPER(id) = UPPER(?) LIMIT 1";
    private static final String SQL_COUNT =
            "SELECT COUNT(*) FROM products";

    public ProductRepository() {
        initializeCatalog();
    }

    /**
     * Compatibility constructor preserved for existing callers.
     */
    public ProductRepository(String ignoredSourcePath) {
        initializeCatalog();
    }

    /**
     * Checks the MySQL products table on startup and seeds default products if empty.
     */
    public synchronized void initializeCatalog() {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_COUNT);
             ResultSet rs = ps.executeQuery()) {

            int count = 0;
            if (rs.next()) {
                count = rs.getInt(1);
            }

            if (count == 0) {
                System.out.println("[Info] 'products' table is empty. Seeding default sample products into MySQL...");
                seedDefaultProducts(conn);
                count = findAll().size();
            }
            System.out.println("[Info] Connected to MySQL. Loaded " + count + " products from 'products' table.");
        } catch (SQLException e) {
            throw new DataAccessException("Failed to initialize product catalog from MySQL: " + e.getMessage(), e);
        }
    }

    /**
     * Seeds initial default products into MySQL inside a transaction.
     */
    public synchronized void seedDefaultProducts() {
        try (Connection conn = DBConnection.getConnection()) {
            seedDefaultProducts(conn);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to seed default products into MySQL: " + e.getMessage(), e);
        }
    }

    private void seedDefaultProducts(Connection conn) throws SQLException {
        List<Product> defaults = List.of(
                new ElectronicsProduct("P101", "Gaming Laptop", 65000.0, 8, 24),
                new ElectronicsProduct("P102", "Wireless Mouse", 850.0, 30, 12),
                new ElectronicsProduct("P103", "Mechanical Keyboard", 2800.0, 15, 12),
                new ElectronicsProduct("P104", "Noise-Cancelling Headphones", 4500.0, 12, 12),
                new ClothingProduct("P105", "Cotton Casual Shirt", 1200.0, 25, "L"),
                new ClothingProduct("P106", "Denim Slim Jeans", 1999.0, 20, "32"),
                new ClothingProduct("P107", "Sports Hoodie", 1600.0, 18, "XL"),
                new Product("P108", "Stainless Water Bottle", 650.0, 40, "Accessories"),
                new Product("P109", "Ergonomic Desk Mat", 499.0, 35, "Accessories"),
                new Product("P110", "Laptop Backpack", 1499.0, 22, "Accessories")
        );

        boolean originalAutoCommit = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {
            for (Product p : defaults) {
                ps.setString(1, p.getId().toUpperCase());
                ps.setString(2, p.getName());
                ps.setDouble(3, p.getPrice());
                ps.setInt(4, p.getStock());
                ps.setString(5, p.getCategory());
                ps.setString(6, p.getExtraAttribute());
                ps.addBatch();
            }
            ps.executeBatch();
            conn.commit();
        } catch (SQLException e) {
            try {
                conn.rollback();
            } catch (SQLException rollbackEx) {
                e.addSuppressed(rollbackEx);
            }
            throw e;
        } finally {
            conn.setAutoCommit(originalAutoCommit);
        }
    }

    @Override
    public synchronized void save(Product entity) {
        if (entity == null) {
            return;
        }
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPSERT)) {
            ps.setString(1, entity.getId().toUpperCase());
            ps.setString(2, entity.getName());
            ps.setDouble(3, entity.getPrice());
            ps.setInt(4, entity.getStock());
            ps.setString(5, entity.getCategory());
            ps.setString(6, entity.getExtraAttribute());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save product '" + entity.getId() + "': " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized Optional<Product> findById(String id) {
        if (id == null || id.trim().isEmpty()) {
            return Optional.empty();
        }
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setString(1, id.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapResultSetToProduct(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find product '" + id + "': " + e.getMessage(), e);
        }
    }

    /**
     * Locks and retrieves a product row within an active JDBC transaction (SELECT ... FOR UPDATE).
     */
    public Optional<Product> findByIdForUpdate(Connection conn, String id) throws SQLException {
        if (id == null || id.trim().isEmpty()) {
            return Optional.empty();
        }
        try (PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID_FOR_UPDATE)) {
            ps.setString(1, id.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapResultSetToProduct(rs));
                }
                return Optional.empty();
            }
        }
    }

    @Override
    public synchronized List<Product> findAll() {
        List<Product> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapResultSetToProduct(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to load product catalog: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized boolean update(Product entity) {
        if (entity == null || entity.getId() == null) {
            return false;
        }
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {
            ps.setString(1, entity.getName());
            ps.setDouble(2, entity.getPrice());
            ps.setInt(3, entity.getStock());
            ps.setString(4, entity.getCategory());
            ps.setString(5, entity.getExtraAttribute());
            ps.setString(6, entity.getId().trim());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update product '" + entity.getId() + "': " + e.getMessage(), e);
        }
    }

    /**
     * Atomically deducts stock on the provided transactional Connection.
     */
    public boolean deductStockInTransaction(Connection conn, String productId, int quantity) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_DEDUCT_STOCK)) {
            ps.setInt(1, quantity);
            ps.setString(2, productId.trim());
            ps.setInt(3, quantity);
            return ps.executeUpdate() > 0;
        }
    }

    /**
     * Restores stock on the provided transactional Connection.
     */
    public boolean restoreStockInTransaction(Connection conn, String productId, int quantity) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_RESTORE_STOCK)) {
            ps.setInt(1, quantity);
            ps.setString(2, productId.trim());
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public synchronized boolean deleteById(String id) {
        if (id == null || id.trim().isEmpty()) {
            return false;
        }
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE_BY_ID)) {
            ps.setString(1, id.trim());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Cannot delete product '" + id + "' (it may be referenced by existing orders): " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized boolean existsById(String id) {
        if (id == null || id.trim().isEmpty()) {
            return false;
        }
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_EXISTS_BY_ID)) {
            ps.setString(1, id.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to check existence of product '" + id + "': " + e.getMessage(), e);
        }
    }

    static Product mapResultSetToProduct(ResultSet rs) throws SQLException {
        String id = rs.getString("id");
        String name = rs.getString("name");
        double price = rs.getDouble("price");
        int stock = rs.getInt("stock");
        String category = rs.getString("category");
        String extra = rs.getString("extra_attribute");
        return buildProduct(id, name, price, stock, category, extra);
    }

    static Product buildProduct(String id, String name, double price, int stock, String category, String extra) {
        if ("Electronics".equalsIgnoreCase(category)) {
            int warranty = 12;
            if (extra != null) {
                try {
                    warranty = Integer.parseInt(extra.trim());
                } catch (NumberFormatException ignored) {
                }
            }
            return new ElectronicsProduct(id, name, price, stock, warranty);
        } else if ("Clothing".equalsIgnoreCase(category)) {
            return new ClothingProduct(id, name, price, stock, extra);
        } else {
            return new Product(id, name, price, stock, category);
        }
    }
}
