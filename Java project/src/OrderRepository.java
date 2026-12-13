import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Class: OrderRepository
 *
 * Implements GenericRepository<Order, String> backed by MySQL tables
 * `orders` and `order_items` using JDBC PreparedStatement and ACID transactions.
 *
 * Demonstrates:
 * - Generics (Java CHO #9)
 * - JDBC CRUD Operations with PreparedStatement & try-with-resources
 * - Atomic ACID Transactions (setAutoCommit(false), commit, rollback, finally setAutoCommit(true))
 */
public class OrderRepository implements GenericRepository<Order, String> {

    private static final DateTimeFormatter DB_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String SQL_CHECK_COLUMN =
            "SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS "
            + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders' AND COLUMN_NAME = ? LIMIT 1";
    private static final String SQL_INSERT_ORDER =
            "INSERT INTO orders (order_id, customer_name, order_date, subtotal, discount_amount, final_amount, "
            + "discount_policy_applied, payment_method, payment_reference, order_status) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
    private static final String SQL_INSERT_ORDER_ITEM =
            "INSERT INTO order_items (order_id, product_id, product_name, unit_price, quantity, line_total) "
            + "VALUES (?, ?, ?, ?, ?, ?)";
    private static final String SQL_FIND_ORDER_BY_ID =
            "SELECT order_id, customer_name, order_date, subtotal, discount_amount, final_amount, "
            + "discount_policy_applied, payment_method, payment_reference, order_status "
            + "FROM orders WHERE UPPER(order_id) = UPPER(?)";
    private static final String SQL_FIND_ORDER_STATUS_FOR_UPDATE =
            "SELECT order_id, order_status FROM orders WHERE UPPER(order_id) = UPPER(?) FOR UPDATE";
    private static final String SQL_FIND_ITEMS_BY_ORDER_ID =
            "SELECT oi.product_id, oi.product_name, oi.unit_price, oi.quantity, p.category, p.extra_attribute "
            + "FROM order_items oi "
            + "LEFT JOIN products p ON UPPER(oi.product_id) = UPPER(p.id) "
            + "WHERE UPPER(oi.order_id) = UPPER(?) "
            + "ORDER BY oi.item_id ASC";
    private static final String SQL_FIND_ALL_ORDERS =
            "SELECT order_id, customer_name, order_date, subtotal, discount_amount, final_amount, "
            + "discount_policy_applied, payment_method, payment_reference, order_status "
            + "FROM orders ORDER BY order_date ASC, order_id ASC";
    private static final String SQL_FIND_ALL_ITEMS =
            "SELECT oi.order_id, oi.product_id, oi.product_name, oi.unit_price, oi.quantity, p.category, p.extra_attribute "
            + "FROM order_items oi "
            + "LEFT JOIN products p ON UPPER(oi.product_id) = UPPER(p.id) "
            + "ORDER BY oi.item_id ASC";
    private static final String SQL_UPDATE_ORDER =
            "UPDATE orders SET customer_name = ?, subtotal = ?, discount_amount = ?, final_amount = ?, "
            + "discount_policy_applied = ?, payment_method = ?, payment_reference = ?, order_status = ? "
            + "WHERE UPPER(order_id) = UPPER(?)";
    private static final String SQL_UPDATE_STATUS =
            "UPDATE orders SET order_status = ? WHERE UPPER(order_id) = UPPER(?)";
    private static final String SQL_DELETE_ORDER =
            "DELETE FROM orders WHERE UPPER(order_id) = UPPER(?)";
    private static final String SQL_EXISTS_ORDER =
            "SELECT 1 FROM orders WHERE UPPER(order_id) = UPPER(?) LIMIT 1";
    private static final String SQL_MAX_ORDER_NUM =
            "SELECT MAX(CAST(SUBSTRING(order_id, 5) AS UNSIGNED)) AS max_num "
            + "FROM orders WHERE order_id REGEXP '^ORD-[0-9]+$'";

    public OrderRepository() {
        ensureSchemaColumns();
    }

    /**
     * Ensures payment_method, payment_reference, and order_status exist on `orders`
     * if the table was created with an earlier schema version.
     */
    private synchronized void ensureSchemaColumns() {
        try (Connection conn = DBConnection.getConnection()) {
            addColumnIfMissing(conn, "payment_method",
                    "ALTER TABLE orders ADD COLUMN payment_method VARCHAR(40) NOT NULL DEFAULT 'CASH'");
            addColumnIfMissing(conn, "payment_reference",
                    "ALTER TABLE orders ADD COLUMN payment_reference VARCHAR(60) NOT NULL DEFAULT 'N/A'");
            addColumnIfMissing(conn, "order_status",
                    "ALTER TABLE orders ADD COLUMN order_status VARCHAR(20) NOT NULL DEFAULT 'PAID'");
        } catch (SQLException e) {
            throw new DataAccessException("Failed to verify MySQL orders schema: " + e.getMessage(), e);
        }
    }

    private void addColumnIfMissing(Connection conn, String columnName, String alterSql) throws SQLException {
        try (PreparedStatement checkPs = conn.prepareStatement(SQL_CHECK_COLUMN)) {
            checkPs.setString(1, columnName);
            try (ResultSet rs = checkPs.executeQuery()) {
                if (!rs.next()) {
                    try (Statement alterStmt = conn.createStatement()) {
                        alterStmt.executeUpdate(alterSql);
                    }
                }
            }
        }
    }

    @Override
    public synchronized void save(Order entity) {
        if (entity == null) {
            return;
        }
        try (Connection conn = DBConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                saveInTransaction(conn, entity);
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
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save order '" + entity.getOrderId() + "': " + e.getMessage(), e);
        }
    }

    /**
     * Persists an Order and all of its CartItems within an active caller-managed JDBC transaction.
     */
    public void saveInTransaction(Connection conn, Order order) throws SQLException {
        LocalDateTime parsedDate;
        try {
            parsedDate = LocalDateTime.parse(order.getOrderDate(), DB_FORMATTER);
        } catch (Exception e) {
            parsedDate = LocalDateTime.now();
        }

        try (PreparedStatement psOrder = conn.prepareStatement(SQL_INSERT_ORDER)) {
            psOrder.setString(1, order.getOrderId());
            psOrder.setString(2, order.getCustomerName());
            psOrder.setTimestamp(3, Timestamp.valueOf(parsedDate));
            psOrder.setDouble(4, order.getSubtotal());
            psOrder.setDouble(5, order.getDiscountAmount());
            psOrder.setDouble(6, order.getFinalAmount());
            psOrder.setString(7, order.getDiscountPolicyApplied());
            psOrder.setString(8, order.getPaymentMethod());
            psOrder.setString(9, order.getPaymentReference());
            psOrder.setString(10, order.getOrderStatus());
            psOrder.executeUpdate();
        }

        try (PreparedStatement psItem = conn.prepareStatement(SQL_INSERT_ORDER_ITEM)) {
            for (CartItem item : order.getPurchasedItems()) {
                psItem.setString(1, order.getOrderId());
                psItem.setString(2, item.getProduct().getId().toUpperCase());
                psItem.setString(3, item.getProduct().getName());
                psItem.setDouble(4, item.getProduct().getPrice());
                psItem.setInt(5, item.getQuantity());
                psItem.setDouble(6, item.getTotalPrice());
                psItem.addBatch();
            }
            psItem.executeBatch();
        }
    }

    /**
     * Atomically updates an order's status inside a single JDBC transaction.
     * If transitioning from an active status to CANCELLED, restores product stock in MySQL.
     */
    public synchronized boolean updateOrderStatusTransactionally(String orderId, String newStatus,
                                                                 ProductRepository productRepository) {
        if (orderId == null || orderId.trim().isEmpty() || newStatus == null || newStatus.trim().isEmpty()) {
            return false;
        }
        String normalizedStatus = newStatus.trim().toUpperCase();

        try (Connection conn = DBConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                String canonicalOrderId;
                String currentStatus;
                try (PreparedStatement psCheck = conn.prepareStatement(SQL_FIND_ORDER_STATUS_FOR_UPDATE)) {
                    psCheck.setString(1, orderId.trim());
                    try (ResultSet rs = psCheck.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                        canonicalOrderId = rs.getString("order_id");
                        currentStatus = rs.getString("order_status");
                    }
                }

                if (Order.STATUS_CANCELLED.equalsIgnoreCase(currentStatus)
                        && !Order.STATUS_CANCELLED.equalsIgnoreCase(normalizedStatus)) {
                    throw new IllegalStateException("Cancelled orders cannot be reopened.");
                }

                try (PreparedStatement psUpdate = conn.prepareStatement(SQL_UPDATE_STATUS)) {
                    psUpdate.setString(1, normalizedStatus);
                    psUpdate.setString(2, canonicalOrderId);
                    psUpdate.executeUpdate();
                }

                if (Order.STATUS_CANCELLED.equalsIgnoreCase(normalizedStatus)
                        && !Order.STATUS_CANCELLED.equalsIgnoreCase(currentStatus)) {
                    List<CartItem> items = loadItemsForOrder(conn, canonicalOrderId);
                    for (CartItem item : items) {
                        productRepository.restoreStockInTransaction(conn, item.getProduct().getId(), item.getQuantity());
                    }
                }

                conn.commit();
                return true;
            } catch (SQLException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    e.addSuppressed(rollbackEx);
                }
                throw e;
            } catch (RuntimeException e) {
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
            throw new DataAccessException("Failed to update status for order '" + orderId + "': " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized Optional<Order> findById(String id) {
        if (id == null || id.trim().isEmpty()) {
            return Optional.empty();
        }
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_ORDER_BY_ID)) {
            ps.setString(1, id.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                List<CartItem> items = loadItemsForOrder(conn, rs.getString("order_id"));
                return Optional.of(mapResultSetToOrder(rs, items));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find order '" + id + "': " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized List<Order> findAll() {
        try (Connection conn = DBConnection.getConnection()) {
            Map<String, List<CartItem>> itemsByOrderId = new LinkedHashMap<>();
            try (PreparedStatement psItems = conn.prepareStatement(SQL_FIND_ALL_ITEMS);
                 ResultSet rsItems = psItems.executeQuery()) {
                while (rsItems.next()) {
                    String orderId = rsItems.getString("order_id").toUpperCase();
                    CartItem item = mapResultSetToCartItem(rsItems);
                    itemsByOrderId.computeIfAbsent(orderId, k -> new ArrayList<>()).add(item);
                }
            }

            List<Order> orders = new ArrayList<>();
            try (PreparedStatement psOrders = conn.prepareStatement(SQL_FIND_ALL_ORDERS);
                 ResultSet rsOrders = psOrders.executeQuery()) {
                while (rsOrders.next()) {
                    String orderId = rsOrders.getString("order_id");
                    List<CartItem> items = itemsByOrderId.getOrDefault(orderId.toUpperCase(), new ArrayList<>());
                    orders.add(mapResultSetToOrder(rsOrders, items));
                }
            }
            return orders;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to load order history from MySQL: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized boolean update(Order entity) {
        if (entity == null || entity.getOrderId() == null) {
            return false;
        }
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE_ORDER)) {
            ps.setString(1, entity.getCustomerName());
            ps.setDouble(2, entity.getSubtotal());
            ps.setDouble(3, entity.getDiscountAmount());
            ps.setDouble(4, entity.getFinalAmount());
            ps.setString(5, entity.getDiscountPolicyApplied());
            ps.setString(6, entity.getPaymentMethod());
            ps.setString(7, entity.getPaymentReference());
            ps.setString(8, entity.getOrderStatus());
            ps.setString(9, entity.getOrderId().trim());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update order '" + entity.getOrderId() + "': " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized boolean deleteById(String id) {
        if (id == null || id.trim().isEmpty()) {
            return false;
        }
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE_ORDER)) {
            ps.setString(1, id.trim());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete order '" + id + "': " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized boolean existsById(String id) {
        if (id == null || id.trim().isEmpty()) {
            return false;
        }
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_EXISTS_ORDER)) {
            ps.setString(1, id.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to check existence of order '" + id + "': " + e.getMessage(), e);
        }
    }

    /**
     * Returns the highest numeric suffix from existing ORD-XXXX records (or 1000 if none exist).
     */
    public synchronized int getMaxOrderSequenceNumber() {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_MAX_ORDER_NUM);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                int maxNum = rs.getInt("max_num");
                if (!rs.wasNull() && maxNum >= 1000) {
                    return maxNum;
                }
            }
            return 1000;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to query max order sequence number: " + e.getMessage(), e);
        }
    }

    private List<CartItem> loadItemsForOrder(Connection conn, String orderId) throws SQLException {
        List<CartItem> items = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(SQL_FIND_ITEMS_BY_ORDER_ID)) {
            ps.setString(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(mapResultSetToCartItem(rs));
                }
            }
        }
        return items;
    }

    private CartItem mapResultSetToCartItem(ResultSet rs) throws SQLException {
        String productId = rs.getString("product_id");
        String productName = rs.getString("product_name");
        double unitPrice = rs.getDouble("unit_price");
        int quantity = rs.getInt("quantity");
        String category = rs.getString("category");
        String extra = rs.getString("extra_attribute");
        if (category == null) {
            category = "General";
        }
        Product product = ProductRepository.buildProduct(productId, productName, unitPrice, 0, category, extra);
        return new CartItem(product, quantity);
    }

    private Order mapResultSetToOrder(ResultSet rs, List<CartItem> items) throws SQLException {
        String orderId = rs.getString("order_id");
        String customerName = rs.getString("customer_name");
        Timestamp ts = rs.getTimestamp("order_date");
        String formattedDate = (ts != null)
                ? ts.toLocalDateTime().format(DB_FORMATTER)
                : LocalDateTime.now().format(DB_FORMATTER);
        double subtotal = rs.getDouble("subtotal");
        double discountAmount = rs.getDouble("discount_amount");
        double finalAmount = rs.getDouble("final_amount");
        String discountPolicy = rs.getString("discount_policy_applied");
        String paymentMethod = rs.getString("payment_method");
        String paymentReference = rs.getString("payment_reference");
        String orderStatus = rs.getString("order_status");
        return new Order(orderId, customerName, formattedDate, items, subtotal, discountAmount,
                finalAmount, discountPolicy, paymentMethod, paymentReference, orderStatus);
    }
}
