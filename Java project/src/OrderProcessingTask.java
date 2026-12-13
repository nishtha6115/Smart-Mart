/**
 * Runnable Task 1: OrderProcessingTask (Producer)
 *
 * Simulates background payment verification and fraud/order checks, then signals
 * OrderSavingTask via a synchronized monitor using notifyAll().
 *
 * Demonstrates:
 * - Runnable interface (Java CHO #2)
 * - Multithreading (Java CHO #3)
 * - Thread control using Thread.sleep() (Java CHO #4)
 * - Inter-thread communication using synchronized + wait()/notifyAll()
 */
public class OrderProcessingTask implements Runnable {

    private final Order order;
    private final OrderManager.CheckoutCoordinator coordinator;

    public OrderProcessingTask(Order order) {
        this(order, null);
    }

    public OrderProcessingTask(Order order, OrderManager.CheckoutCoordinator coordinator) {
        this.order = order;
        this.coordinator = coordinator;
    }

    @Override
    public void run() {
        Thread current = Thread.currentThread();
        String threadName = current.getName();
        System.out.printf("[%s] (State: %s) Processing %s payment & validating items for Order '%s'...\n",
                threadName, current.getState(), order.getPaymentMethod(), order.getOrderId());

        try {
            // Simulate payment gateway latency
            Thread.sleep(450);

            if (order.getFinalAmount() < 0) {
                String reason = "Invalid negative payable amount detected during payment check.";
                if (coordinator != null) {
                    coordinator.abort(reason);
                }
                return;
            }

            System.out.printf("[%s] Payment of ₹%.2f (%s | Ref: %s) verified for '%s'. Notifying persistence worker...\n",
                    threadName, order.getFinalAmount(), order.getPaymentMethod(),
                    order.getPaymentReference(), order.getCustomerName());

            if (coordinator != null) {
                coordinator.markPaymentVerified();
            }
        } catch (InterruptedException e) {
            if (coordinator != null) {
                coordinator.abort("Payment processing interrupted: " + e.getMessage());
            }
            System.err.printf("[%s] Order processing interrupted: %s\n", threadName, e.getMessage());
            Thread.currentThread().interrupt();
        }
    }
}
