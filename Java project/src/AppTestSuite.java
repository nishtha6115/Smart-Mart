import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.TreeMap;

/**
 * Automated Verification Suite: AppTestSuite
 *
 * Tests both:
 * - Offline core Java logic (OOPS, Collections, Comparators, Iterator.remove(), Generics wildcards,
 *   Stream pipelines, DiscountPolicy, Scan & Pay / CSV validation, wait/notifyAll coordination)
 *   so the suite runs gracefully even when MySQL is offline.
 * - Live MySQL JDBC integration (PreparedStatement CRUD, atomic checkout commit,
 *   rollback consistency, order cancellation stock restoration, and CSV import/export)
 *   whenever MySQL is reachable.
 */
public class AppTestSuite {

    @FunctionalInterface
    interface TestTask {
        void execute() throws Exception;
    }

    private static int passedTests = 0;
    private static int totalTests = 0;
    private static int skippedTests = 0;

    public static void main(String[] args) {
        System.out.println("========================================================================");
        System.out.println("      STARTING SMART MART FINAL EVALUATION AUTOMATED TEST SUITE         ");
        System.out.println("========================================================================");

        // =====================================================================
        // PART A: OFFLINE CORE JAVA, COLLECTIONS, VALIDATION & CONCURRENCY TESTS
        // =====================================================================
        runOfflineTests();

        // =====================================================================
        // PART B: LIVE MYSQL JDBC INTEGRATION & TRANSACTION TESTS
        // =====================================================================
        if (!DBConnection.testConnection()) {
            System.out.println("\n[Notice] MySQL is currently offline or db.properties is not configured.");
            System.out.println("[Notice] Skipping live MySQL JDBC tests gracefully; offline core tests completed.");
            skippedTests += 7;
        } else {
            runLiveJdbcTests();
        }

        System.out.println("========================================================================");
        System.out.printf("TEST SUITE SUMMARY: %d / %d EXECUTED TESTS PASSED (Skipped DB tests: %d)\n",
                passedTests, totalTests, skippedTests);
        System.out.println("========================================================================");
    }

    private static void runOfflineTests() {
        Product laptop = new ElectronicsProduct("P101", "Gaming Laptop", 65000.0, 8, 24);
        Product mouse = new ElectronicsProduct("P102", "Wireless Mouse", 850.0, 30, 12);
        Product keyboard = new ElectronicsProduct("P103", "Mechanical Keyboard", 2800.0, 15, 12);
        Product shirt = new ClothingProduct("P105", "Cotton Casual Shirt", 1200.0, 25, "L");
        Product bottle = new Product("P108", "Stainless Water Bottle", 650.0, 3, "Accessories");

        // Offline Test 1: Comparable & Comparators
        runTest("Offline 1: Comparable<Product> and Price/Stock/Name Comparators", () -> {
            assertTrue(laptop.compareTo(mouse) < 0, "P101 should sort before P102.");
            List<Product> list = new ArrayList<>(List.of(laptop, mouse, bottle));
            list.sort(Product.BY_PRICE_ASC);
            assertTrue("P108".equals(list.get(0).getId()), "Cheapest item should be P108.");
            list.sort(Product.BY_PRICE_DESC);
            assertTrue("P101".equals(list.get(0).getId()), "Most expensive item should be P101.");
            list.sort(Product.BY_STOCK_ASC);
            assertTrue("P108".equals(list.get(0).getId()), "Lowest stock item should be P108.");
        });

        // Offline Test 2: ShoppingCart LinkedHashMap, Duplicate Handling & Iterator.remove()
        runTest("Offline 2: ShoppingCart Order Preservation, Aggregation & Iterator.remove()", () -> {
            ShoppingCart cart = new ShoppingCart();
            cart.addItem(mouse, 2);
            cart.addItem(shirt, 1);
            cart.addItem(mouse, 1); // Aggregate to 3 mice

            List<CartItem> items = cart.getItems();
            assertTrue(items.size() == 2, "LinkedHashMap should keep 2 distinct line items.");
            assertTrue("P102".equals(items.get(0).getProduct().getId()), "Insertion order should preserve P102 first.");
            assertTrue(cart.getTotalUnits() == 4, "Total units should be 4.");
            assertTrue(Math.abs(cart.calculateSubtotal() - 3750.0) < 0.001, "Expected subtotal 3750.0.");

            cart.removeItem("P102");
            assertTrue(cart.getItemCount() == 1, "Iterator.remove() should remove P102 cleanly.");
            int removedCat = cart.removeItemsByCategory("Clothing");
            assertTrue(removedCat == 1 && cart.isEmpty(), "Category removal via Iterator.remove() should empty cart.");
        });

        // Offline Test 3: Cart & Domain Exception Handling
        runTest("Offline 3: Domain Exceptions (InsufficientStock, InvalidQuantity, EmptyCart)", () -> {
            ShoppingCart cart = new ShoppingCart();
            boolean caughtEmpty = false;
            try {
                cart.removeItem("P101");
            } catch (EmptyCartException e) {
                caughtEmpty = true;
            }
            assertTrue(caughtEmpty, "Expected EmptyCartException.");

            boolean caughtQty = false;
            try {
                cart.addItem(mouse, 0);
            } catch (InvalidQuantityException e) {
                caughtQty = true;
            }
            assertTrue(caughtQty, "Expected InvalidQuantityException.");

            boolean caughtStock = false;
            try {
                cart.addItem(keyboard, 999);
            } catch (InsufficientStockException e) {
                caughtStock = true;
            }
            assertTrue(caughtStock, "Expected InsufficientStockException.");
        });

        // Offline Test 4: Polymorphic DiscountPolicy (Tiered + Percentage)
        runTest("Offline 4: Polymorphic DiscountPolicy (Tiered 0%/5%/10% & Percentage)", () -> {
            DiscountPolicy tiered = new TieredDiscountPolicy();
            assertTrue(tiered.calculateDiscount(800.0) == 0.0, "Expected 0% for 800.");
            assertTrue(Math.abs(tiered.calculateDiscount(2000.0) - 100.0) < 0.001, "Expected 5% for 2000.");
            assertTrue(Math.abs(tiered.calculateDiscount(10000.0) - 1000.0) < 0.001, "Expected 10% for 10000.");

            DiscountPolicy pct15 = new PercentageDiscount(15.0);
            assertTrue(Math.abs(pct15.calculateDiscount(2000.0) - 300.0) < 0.001, "Expected 15% for 2000.");
        });

        // Offline Test 5: GenericRepository Bounded Wildcards, TreeMap, PriorityQueue & Streams
        runTest("Offline 5: Generics (? extends/? super), TreeMap, PriorityQueue & Streams", () -> {
            GenericRepository<Product, String> stubRepo = new InMemoryStubRepository();
            List<ElectronicsProduct> electronicsBatch = List.of(
                    (ElectronicsProduct) laptop,
                    (ElectronicsProduct) mouse,
                    (ElectronicsProduct) keyboard
            );
            stubRepo.saveAll(electronicsBatch); // ? extends Product
            stubRepo.save(shirt);
            stubRepo.save(bottle);

            List<Object> objectSink = new ArrayList<>();
            int copied = stubRepo.collectAllInto(objectSink); // ? super Product
            assertTrue(copied == 5 && objectSink.size() == 5, "Bounded wildcard collectAllInto failed.");

            TreeMap<String, List<Product>> grouped = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            for (Product p : stubRepo.findAll()) {
                grouped.computeIfAbsent(p.getCategory(), k -> new ArrayList<>()).add(p);
            }
            assertTrue("Accessories".equals(grouped.firstKey()), "TreeMap first key should be Accessories.");

            PriorityQueue<Product> lowStockPq = new PriorityQueue<>(Product.BY_STOCK_ASC);
            stubRepo.findAll().stream().filter(p -> p.getStock() <= 10).forEach(lowStockPq::offer);
            assertTrue("P108".equals(lowStockPq.poll().getId()), "PriorityQueue should surface P108 (stock 3) first.");

            List<Product> page2 = stubRepo.findAll().stream()
                    .sorted(Product.BY_ID_ASC)
                    .skip(2)
                    .limit(2)
                    .toList();
            assertTrue(page2.size() == 2 && "P103".equals(page2.get(0).getId()), "Stream skip/limit pagination failed.");
        });

        // Offline Test 6: Scan & Pay / UPI / Card / CSV Regex & Wrapper Validation + Invoice StringBuilder
        runTest("Offline 6: UPI/Card Regex Validation, QR Box, CSV Parsing & StringBuilder Invoice", () -> {
            assertTrue(Main.isValidUpiId("rahul.verma@okaxis"), "Valid UPI should pass.");
            assertTrue(!Main.isValidUpiId("invalid-upi"), "Invalid UPI should fail.");
            assertTrue(Main.isValidCardLast4("4242"), "4 digits should pass.");
            assertTrue(!Main.isValidCardLast4("12ab"), "Non-digits should fail.");

            String qrBox = Main.buildScanAndPayQrBox(2280.0, "UPI-TEST-123");
            assertTrue(qrBox.contains("SCAN & PAY") && qrBox.contains("UPI-TEST-123"), "QR box missing details.");

            Product parsed = InventoryManager.parseAndValidateCsvProduct("P201,USB Hub,799.50,12,Electronics,12");
            assertTrue(parsed instanceof ElectronicsProduct && parsed.getStock() == 12, "CSV Electronics parse failed.");

            Order sampleOrder = new Order("ORD-9999", "Test Buyer", List.of(new CartItem(mouse, 2)),
                    1700.0, 85.0, 1615.0, "Tiered Slab", "SCAN & PAY (UPI)", "UPI-TEST-123");
            String invoice = sampleOrder.generateInvoiceString();
            assertTrue(invoice.contains("ORD-9999") && invoice.contains("UPI-TEST-123"), "Invoice missing metadata.");
        });

        // Offline Test 7: Multithreaded wait()/notifyAll() Coordination
        runTest("Offline 7: Producer/Consumer CheckoutCoordinator wait() & notifyAll()", () -> {
            OrderManager.CheckoutCoordinator coordinator = new OrderManager.CheckoutCoordinator();
            Order order = new Order("ORD-8888", "Thread User", List.of(new CartItem(mouse, 1)),
                    850.0, 0.0, 850.0, "Tiered", "CASH", "CASH-1111");

            Thread producer = new Thread(new OrderProcessingTask(order, coordinator), "Test-Producer");
            final boolean[] consumerProceeded = new boolean[1];
            Thread consumer = new Thread(() -> {
                try {
                    consumerProceeded[0] = coordinator.awaitPaymentVerification();
                    coordinator.markPersistenceFinished();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }, "Test-Consumer");

            consumer.start();
            producer.start();
            producer.join(3000);
            consumer.join(3000);
            assertTrue(consumerProceeded[0] && coordinator.isPersistenceFinished(),
                    "Consumer should wake up via notifyAll() after payment verification.");
        });
    }

    private static void runLiveJdbcTests() {
        ProductRepository productRepo = new ProductRepository();
        InventoryManager inventoryManager = new InventoryManager(productRepo);
        ShoppingCart cart = new ShoppingCart();
        OrderRepository orderRepo = new OrderRepository();
        OrderManager orderManager = new OrderManager(orderRepo, inventoryManager);

        String createdOrderId = null;
        int p105DeductedQty = 0;

        try {
            // Live Test 1: MySQL Catalog Auto-Seeding & Retrieval
            runTest("MySQL 1: Catalog Auto-Seeding & PreparedStatement Retrieval", () -> {
                List<Product> products = inventoryManager.getAllProducts();
                assertTrue(products.size() >= 8, "Expected at least 8 products, found " + products.size());
                Product p101 = inventoryManager.getProductById("P101");
                assertTrue(p101.getName().contains("Laptop"), "Product P101 name mismatch.");
            });

            // Live Test 2: PreparedStatement CRUD
            runTest("MySQL 2: PreparedStatement CRUD (Create/Read/Update/Delete)", () -> {
                String tempId = "PTEST999";
                productRepo.deleteById(tempId);

                Product temp = new ElectronicsProduct(tempId, "Test Smart Watch", 4999.0, 10, 18);
                productRepo.save(temp);
                assertTrue(productRepo.existsById(tempId), "Saved product should exist in MySQL.");

                Optional<Product> loaded = productRepo.findById(tempId);
                assertTrue(loaded.isPresent() && loaded.get() instanceof ElectronicsProduct,
                        "Should reconstruct ElectronicsProduct from MySQL.");

                temp.setPrice(5499.0);
                temp.setStock(7);
                assertTrue(productRepo.update(temp), "Update should return true.");
                assertTrue(Math.abs(productRepo.findById(tempId).get().getPrice() - 5499.0) < 0.001,
                        "Updated price should persist.");

                assertTrue(productRepo.deleteById(tempId), "Delete should return true.");
                assertTrue(!productRepo.existsById(tempId), "Product should no longer exist after delete.");
            });

            // Live Test 3: Price Update Overloads & Validation
            runTest("MySQL 3: Price Update Overloads & Reject Negative Price", () -> {
                Product deskMat = inventoryManager.getProductById("P109");
                double oldPrice = deskMat.getPrice();

                inventoryManager.updatePrice("P109", 599.0);
                assertTrue(Math.abs(inventoryManager.getProductById("P109").getPrice() - 599.0) < 0.001,
                        "Direct price update failed.");

                inventoryManager.updatePrice("P109", 10.0, true);
                assertTrue(inventoryManager.getProductById("P109").getPrice() > 650.0,
                        "Percentage price update failed.");

                boolean invalidPriceCaught = false;
                try {
                    inventoryManager.updatePrice("P109", -50.0);
                } catch (InvalidPriceException e) {
                    invalidPriceCaught = true;
                }
                assertTrue(invalidPriceCaught, "Expected InvalidPriceException for negative price.");

                inventoryManager.updatePrice("P109", oldPrice);
            });

            // Live Test 4: Coordinated Multithreaded Atomic Checkout (Scan & Pay)
            final String[] capturedOrderId = new String[1];
            final int[] capturedQty = new int[1];
            runTest("MySQL 4: Atomic Multithreaded Checkout & Scan & Pay Persistence", () -> {
                Product shirt = inventoryManager.getProductById("P105");
                int initialStock = shirt.getStock();

                cart.addItem(shirt, 2); // 2400 -> 5% off = 2280
                Order order = orderManager.processCheckout("Aditya Sharma", cart,
                        "SCAN & PAY (UPI)", "UPI-TEST-9001 (aditya@okaxis)");

                assertTrue(order != null && order.getOrderId().startsWith("ORD-"), "Invalid order generated.");
                assertTrue(Math.abs(order.getFinalAmount() - 2280.0) < 0.001, "Final amount mismatch.");
                assertTrue("SCAN & PAY (UPI)".equals(order.getPaymentMethod()), "Payment method mismatch.");

                Product updatedShirt = inventoryManager.getProductById("P105");
                assertTrue(updatedShirt.getStock() == initialStock - 2, "Stock was not decremented atomically.");

                capturedOrderId[0] = order.getOrderId();
                capturedQty[0] = 2;
                cart.clear();
            });
            createdOrderId = capturedOrderId[0];
            p105DeductedQty = capturedQty[0];

            // Live Test 5: Order Persistence Across Restart & CSV Export
            final String orderIdToVerify = createdOrderId;
            runTest("MySQL 5: Order Persistence Across Restart, Stream Analytics & CSV Export", () -> {
                OrderManager restored = new OrderManager(new OrderRepository(), inventoryManager);
                try {
                    Optional<Order> found = restored.findOrderById(orderIdToVerify);
                    assertTrue(found.isPresent(), "Persisted order missing in fresh OrderManager.");
                    assertTrue("Aditya Sharma".equals(found.get().getCustomerName()), "Customer mismatch.");
                    assertTrue(restored.getTotalRevenue() >= 2280.0, "Revenue analytics mismatch.");

                    String tempInvCsv = "data/test_inventory_export.csv";
                    String tempOrdCsv = "data/test_orders_export.csv";
                    int exportedProd = inventoryManager.exportInventoryToCsv(tempInvCsv);
                    int exportedOrd = restored.exportOrdersToCsv(tempOrdCsv);
                    assertTrue(exportedProd >= 8 && exportedOrd >= 1, "CSV export counts invalid.");

                    new File(tempInvCsv).delete();
                    new File(tempOrdCsv).delete();
                } finally {
                    restored.shutdown();
                }
            });

            // Live Test 6: Order Cancellation Transaction Restores Stock
            final String orderToCancel = createdOrderId;
            runTest("MySQL 6: Order Cancellation Transaction Atomically Restores Stock", () -> {
                int stockBeforeCancel = inventoryManager.getProductById("P105").getStock();
                boolean cancelled = orderManager.updateOrderStatus(orderToCancel, Order.STATUS_CANCELLED);
                assertTrue(cancelled, "Order status update to CANCELLED should succeed.");

                int stockAfterCancel = inventoryManager.getProductById("P105").getStock();
                assertTrue(stockAfterCancel == stockBeforeCancel + 2,
                        "Cancellation should restore 2 units of P105 in MySQL.");
                assertTrue(Order.STATUS_CANCELLED.equals(
                        orderManager.findOrderById(orderToCancel).get().getOrderStatus()),
                        "Order status should be CANCELLED.");
            });
            p105DeductedQty = 0; // Already restored by cancellation test!

            // Live Test 7: Checkout Transaction Rollback on Mid-Checkout Stock Failure
            runTest("MySQL 7: Checkout Transaction Rollback Consistency on Stock Failure", () -> {
                Product shirt = inventoryManager.getProductById("P105");
                int shirtStockBefore = shirt.getStock();
                int ordersBefore = orderRepo.findAll().size();

                ShoppingCart failingCart = new ShoppingCart();
                failingCart.addItem(shirt, 1);

                // Stale client view of P103 with artificial stock 999 while MySQL has far less
                Product staleKeyboard = new ElectronicsProduct("P103", "Mechanical Keyboard", 2800.0, 999, 12);
                failingCart.addItem(staleKeyboard, 500);

                boolean failedWithInsufficientStock = false;
                try {
                    orderManager.processCheckout("Rollback Tester", failingCart);
                } catch (InsufficientStockException e) {
                    failedWithInsufficientStock = true;
                }

                assertTrue(failedWithInsufficientStock, "Expected InsufficientStockException during checkout.");
                int shirtStockAfter = inventoryManager.getProductById("P105").getStock();
                assertTrue(shirtStockAfter == shirtStockBefore,
                        "P105 stock must roll back to " + shirtStockBefore + ", but was " + shirtStockAfter);
                assertTrue(orderRepo.findAll().size() == ordersBefore,
                        "No orphan order should be saved on rollback.");
            });

        } catch (Exception e) {
            System.err.println("[Live JDBC Test Suite Exception] " + e.getMessage());
            e.printStackTrace();
        } finally {
            if (createdOrderId != null) {
                orderRepo.deleteById(createdOrderId);
            }
            if (p105DeductedQty > 0) {
                try {
                    inventoryManager.restoreStock("P105", p105DeductedQty);
                } catch (ProductNotFoundException ignored) {
                }
            }
            orderManager.shutdown();
        }
    }

    private static void runTest(String testName, TestTask testLogic) {
        totalTests++;
        System.out.print("[RUNNING] " + testName + " ... ");
        try {
            testLogic.execute();
            passedTests++;
            System.out.println("PASSED [OK]");
        } catch (AssertionError e) {
            System.out.println("FAILED [X] -> " + e.getMessage());
        } catch (Exception e) {
            System.out.println("ERROR [!] -> " + e.getMessage());
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    /**
     * Lightweight in-memory GenericRepository implementation used for offline unit tests.
     */
    private static class InMemoryStubRepository implements GenericRepository<Product, String> {
        private final Map<String, Product> store = new HashMap<>();

        @Override
        public void save(Product entity) {
            store.put(entity.getId().toUpperCase(), entity);
        }

        @Override
        public Optional<Product> findById(String id) {
            return Optional.ofNullable(store.get(id.toUpperCase()));
        }

        @Override
        public List<Product> findAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public boolean update(Product entity) {
            if (!store.containsKey(entity.getId().toUpperCase())) return false;
            store.put(entity.getId().toUpperCase(), entity);
            return true;
        }

        @Override
        public boolean deleteById(String id) {
            return store.remove(id.toUpperCase()) != null;
        }

        @Override
        public boolean existsById(String id) {
            return store.containsKey(id.toUpperCase());
        }
    }
}
