import java.sql.Connection;
import java.sql.SQLException;

/**
 * Runnable Task 2: OrderSavingTask (Consumer)
 *
 * Waits on the shared CheckoutCoordinator monitor (via synchronized + wait()) until
 * OrderProcessingTask verifies payment, then executes the atomic JDBC checkout transaction:
 * 1. conn.setAutoCommit(false)
 * 2. Locks and deducts stock for every CartItem (SELECT ... FOR UPDATE)
 * 3. Inserts the Order record into `orders`
 * 4. Batch-inserts all CartItems into `order_items`
 * 5. conn.commit() on success or conn.rollback() on any error, restoring setAutoCommit(true) in finally
 *
 * Demonstrates:
 * - Runnable interface (Java CHO #2)
 * - Multithreading & wait()/notifyAll() coordination
 * - Atomic JDBC Transactions
 */
public class OrderSavingTask implements Runnable {

    private final Order order;
    private final OrderRepository orderRepository;
    private final InventoryManager inventoryManager;
    private final boolean deductStockInTransaction;
    private final OrderManager.CheckoutCoordinator coordinator;
    private volatile Exception failure;

    public OrderSavingTask(Order order, OrderRepository orderRepository,
                           InventoryManager inventoryManager, boolean deductStockInTransaction) {
        this(order, orderRepository, inventoryManager, deductStockInTransaction, null);
    }

    public OrderSavingTask(Order order, OrderRepository orderRepository,
                           InventoryManager inventoryManager, boolean deductStockInTransaction,
                           OrderManager.CheckoutCoordinator coordinator) {
        this.order = order;
        this.orderRepository = orderRepository;
        this.inventoryManager = inventoryManager;
        this.deductStockInTransaction = deductStockInTransaction;
        this.coordinator = coordinator;
    }

    public Exception getFailure() {
        return failure;
    }

    public boolean isSucceeded() {
        return failure == null;
    }

    @Override
    public void run() {
        Thread current = Thread.currentThread();
        String threadName = current.getName();
        System.out.printf("[%s] (State: %s) Save worker ready for Order '%s'; awaiting verification signal...\n",
                threadName, current.getState(), order.getOrderId());

        try {
            if (coordinator != null) {
                boolean verified = coordinator.awaitPaymentVerification();
                if (!verified) {
                    this.failure = new IllegalStateException(
                            coordinator.getFailureReason() != null
                                    ? coordinator.getFailureReason()
                                    : "Payment verification was aborted.");
                    System.err.printf("[%s] Aborting DB transaction for '%s': %s\n",
                            threadName, order.getOrderId(), this.failure.getMessage());
                    return;
                }
            }

            Thread.sleep(250);
            executeTransactionalSave();

            System.out.printf("[%s] Transaction committed: saved order '%s' and updated stock in MySQL.\n",
                    threadName, order.getOrderId());

        } catch (InterruptedException e) {
            this.failure = e;
            System.err.printf("[%s] Save task was interrupted: %s\n", threadName, e.getMessage());
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            this.failure = e;
            System.err.printf("[%s] Transaction rolled back for order '%s': %s\n",
                    threadName, order.getOrderId(), e.getMessage());
        } finally {
            if (coordinator != null) {
                coordinator.markPersistenceFinished();
            }
        }
    }

    private void executeTransactionalSave()
            throws SQLException, ProductNotFoundException, InsufficientStockException {
        try (Connection conn = DBConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                if (deductStockInTransaction && inventoryManager != null) {
                    for (CartItem item : order.getPurchasedItems()) {
                        inventoryManager.deductStock(conn, item.getProduct().getId(), item.getQuantity());
                    }
                }
                orderRepository.saveInTransaction(conn, order);
                conn.commit();
            } catch (Exception e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    e.addSuppressed(rollbackEx);
                }
                throw e;
            } finally {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                }
            }
        }
    }
}
