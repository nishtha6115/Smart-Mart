import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Class: OrderManager
 *
 * Manages transactional order checkout workflow, MySQL persistence via OrderRepository,
 * coordinated multithreading (wait/notifyAll + join), order status lifecycle, CSV export,
 * and Stream API business analytics.
 */
public class OrderManager {

    /**
     * Shared synchronization monitor coordinating producer (OrderProcessingTask)
     * and consumer (OrderSavingTask) via guarded blocks with wait() and notifyAll().
     */
    public static class CheckoutCoordinator {
        private boolean paymentVerified = false;
        private boolean aborted = false;
        private boolean persistenceFinished = false;
        private String failureReason;

        public synchronized void markPaymentVerified() {
            this.paymentVerified = true;
            notifyAll();
        }

        public synchronized void abort(String reason) {
            this.aborted = true;
            this.failureReason = reason;
            notifyAll();
        }

        public synchronized boolean awaitPaymentVerification() throws InterruptedException {
            while (!paymentVerified && !aborted) {
                wait();
            }
            return paymentVerified && !aborted;
        }

        public synchronized void markPersistenceFinished() {
            this.persistenceFinished = true;
            notifyAll();
        }

        public synchronized boolean isPersistenceFinished() {
            return persistenceFinished;
        }

        public synchronized String getFailureReason() {
            return failureReason;
        }
    }

    private final List<Order> orderHistory;
    private final OrderRepository orderRepository;
    private final InventoryManager inventoryManager;
    private final ExecutorService executorService;
    private int orderCounter = 1000;

    public OrderManager(OrderRepository orderRepository, InventoryManager inventoryManager) {
        this.orderRepository = orderRepository;
        this.inventoryManager = inventoryManager;
        this.orderHistory = new ArrayList<>();
        this.executorService = Executors.newFixedThreadPool(2);
        loadOrderHistoryFromDatabase();
    }

    public OrderManager(InventoryManager inventoryManager) {
        this(new OrderRepository(), inventoryManager);
    }

    /**
     * Compatibility constructor for callers without an explicit InventoryManager.
     */
    public OrderManager(String ignoredTextPath, String ignoredBinaryPath) {
        this(new OrderRepository(), null);
    }

    /**
     * Loads past orders from MySQL (`orders` + `order_items`) via OrderRepository.
     */
    public synchronized void loadOrderHistoryFromDatabase() {
        List<Order> persistedOrders = orderRepository.findAll();
        orderHistory.clear();
        orderHistory.addAll(persistedOrders);
        orderCounter = Math.max(1000, orderRepository.getMaxOrderSequenceNumber());
        System.out.printf("[Info] Loaded %d historical orders from MySQL.\n", orderHistory.size());
    }

    /**
     * Generates a unique sequential order ID.
     */
    public synchronized String generateNextOrderId() {
        int dbMax = orderRepository.getMaxOrderSequenceNumber();
        if (dbMax > orderCounter) {
            orderCounter = dbMax;
        }
        orderCounter++;
        return "ORD-" + orderCounter;
    }

    /**
     * Method Overloading 1: Checkout with default CASH payment.
     */
    public synchronized Order processCheckout(String customerName, ShoppingCart cart)
            throws EmptyCartException, ProductNotFoundException, InsufficientStockException {
        return processCheckout(customerName, cart, "CASH", "COUNTER-CASH");
    }

    /**
     * Method Overloading 2: Atomic transactional checkout with payment method & reference ID.
     * Coordinates OrderProcessingTask (producer), OrderSavingTask (consumer), and
     * Audit-Signer-Thread (Thread.join()) cleanly without race conditions.
     */
    public synchronized Order processCheckout(String customerName, ShoppingCart cart,
                                              String paymentMethod, String paymentReference)
            throws EmptyCartException, ProductNotFoundException, InsufficientStockException {

        if (cart == null || cart.isEmpty()) {
            throw new EmptyCartException("Cannot checkout: your shopping cart is empty.");
        }

        String orderId = generateNextOrderId();
        double subtotal = cart.calculateSubtotal();
        double discount = cart.calculateDiscount();
        double finalAmount = cart.calculateFinalAmount();
        String policyName = cart.getDiscountPolicy().getPolicyName();

        Order order = new Order(orderId, customerName, cart.getItems(), subtotal, discount,
                finalAmount, policyName, paymentMethod, paymentReference);

        CheckoutCoordinator coordinator = new CheckoutCoordinator();
        boolean deductInTransaction = (this.inventoryManager != null);
        OrderSavingTask savingTask = new OrderSavingTask(
                order, orderRepository, inventoryManager, deductInTransaction, coordinator);

        Future<?> processingFuture = executorService.submit(new OrderProcessingTask(order, coordinator));
        Future<?> savingFuture = executorService.submit(savingTask);

        Thread auditThread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Thread t = Thread.currentThread();
                    System.out.printf("[%s] (State: %s) Generating audit signature for %s...\n",
                            t.getName(), t.getState(), order.getOrderId());
                    Thread.sleep(250);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }, "Audit-Signer-Thread");

        System.out.printf("[%s] Lifecycle before start(): %s\n", auditThread.getName(), auditThread.getState());
        auditThread.start();

        try {
            auditThread.join();
            System.out.printf("[%s] Lifecycle after join(): %s\n", auditThread.getName(), auditThread.getState());

            processingFuture.get(10, TimeUnit.SECONDS);
            savingFuture.get(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DataAccessException("Checkout was interrupted while awaiting background tasks.", e);
        } catch (Exception e) {
            throw new DataAccessException("Background task synchronization failed: " + e.getMessage(), e);
        }

        if (!savingTask.isSucceeded()) {
            Exception failure = savingTask.getFailure();
            if (failure instanceof ProductNotFoundException) {
                throw (ProductNotFoundException) failure;
            }
            if (failure instanceof InsufficientStockException) {
                throw (InsufficientStockException) failure;
            }
            if (failure instanceof DataAccessException) {
                throw (DataAccessException) failure;
            }
            throw new DataAccessException("Checkout transaction failed and was rolled back: " + failure.getMessage(), failure);
        }

        orderHistory.add(order);
        return order;
    }

    /**
     * Updates order status atomically in MySQL (restoring stock if set to CANCELLED).
     */
    public synchronized boolean updateOrderStatus(String orderId, String newStatus) {
        if (inventoryManager == null) {
            throw new IllegalStateException("InventoryManager is required to update order status safely.");
        }
        boolean updated = orderRepository.updateOrderStatusTransactionally(
                orderId, newStatus, inventoryManager.getRepository());
        if (updated) {
            loadOrderHistoryFromDatabase();
        }
        return updated;
    }

    public synchronized List<Order> getOrderHistory() {
        return Collections.unmodifiableList(new ArrayList<>(orderHistory));
    }

    public synchronized List<Order> refreshOrderHistory() {
        loadOrderHistoryFromDatabase();
        return getOrderHistory();
    }

    public synchronized Optional<Order> findOrderById(String orderId) {
        if (orderId == null || orderId.trim().isEmpty()) {
            return Optional.empty();
        }
        Optional<Order> inMemory = orderHistory.stream()
                .filter(o -> o.getOrderId().equalsIgnoreCase(orderId.trim()))
                .findFirst();
        if (inMemory.isPresent()) {
            return inMemory;
        }
        return orderRepository.findById(orderId.trim());
    }

    /**
     * Exports all orders to a CSV file using BufferedWriter / FileWriter.
     */
    public synchronized int exportOrdersToCsv(String filePath) throws IOException {
        List<Order> orders = refreshOrderHistory();
        File file = new File(filePath);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            writer.write("# Order History Export: OrderID,CustomerName,OrderDate,Subtotal,Discount,FinalAmount,DiscountPolicy,PaymentMethod,PaymentReference,Status");
            writer.newLine();
            for (Order o : orders) {
                writer.write(o.toCsvString());
                writer.newLine();
            }
        }
        return orders.size();
    }

    // ==========================================
    // Stream API & Lambda Analytics on Orders
    // ==========================================

    /**
     * Calculates total revenue across active (non-cancelled) orders using Stream API.
     */
    public synchronized double getTotalRevenue() {
        return orderHistory.stream()
                .filter(o -> !Order.STATUS_CANCELLED.equalsIgnoreCase(o.getOrderStatus()))
                .mapToDouble(Order::getFinalAmount)
                .sum();
    }

    public synchronized double getAverageOrderValue() {
        return orderHistory.stream()
                .filter(o -> !Order.STATUS_CANCELLED.equalsIgnoreCase(o.getOrderStatus()))
                .mapToDouble(Order::getFinalAmount)
                .average()
                .orElse(0.0);
    }

    public synchronized Optional<Order> getHighestValueOrder() {
        return orderHistory.stream()
                .filter(o -> !Order.STATUS_CANCELLED.equalsIgnoreCase(o.getOrderStatus()))
                .max(Comparator.comparingDouble(Order::getFinalAmount));
    }

    public synchronized int getTotalUnitsSold() {
        return orderHistory.stream()
                .filter(o -> !Order.STATUS_CANCELLED.equalsIgnoreCase(o.getOrderStatus()))
                .flatMap(o -> o.getPurchasedItems().stream())
                .mapToInt(CartItem::getQuantity)
                .sum();
    }

    public synchronized long getCancelledOrderCount() {
        return orderHistory.stream()
                .filter(o -> Order.STATUS_CANCELLED.equalsIgnoreCase(o.getOrderStatus()))
                .count();
    }

    public synchronized List<Order> getHighValueOrders(double threshold) {
        return orderHistory.stream()
                .filter(o -> !Order.STATUS_CANCELLED.equalsIgnoreCase(o.getOrderStatus()))
                .filter(o -> o.getFinalAmount() >= threshold)
                .collect(Collectors.toList());
    }

    public synchronized List<Order> getOrdersByStatus(String status) {
        return orderHistory.stream()
                .filter(o -> o.getOrderStatus().equalsIgnoreCase(status))
                .collect(Collectors.toList());
    }

    public void shutdown() {
        System.out.println("[System] Shutting down background ExecutorService thread pool...");
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(3, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
            System.out.println("[System] Thread pool terminated successfully.");
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
