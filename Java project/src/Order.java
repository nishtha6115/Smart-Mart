import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Class: Order
 *
 * Represents a customer purchase order with payment method, reference ID,
 * and lifecycle status (PAID, CONFIRMED, SHIPPED, DELIVERED, CANCELLED).
 *
 * Demonstrates:
 * - Classes and Objects (OOPS CHO #1)
 * - Encapsulation (OOPS CHO #3)
 * - Constructor Overloading (OOPS CHO #5)
 * - StringBuilder for structured console invoice formatting
 * - Object Serialization (OOPS CHO #12)
 * - Collections: ArrayList of CartItems (OOPS CHO #10)
 */
public class Order implements Serializable {

    private static final long serialVersionUID = 2L;
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static final String STATUS_PAID = "PAID";
    public static final String STATUS_CONFIRMED = "CONFIRMED";
    public static final String STATUS_SHIPPED = "SHIPPED";
    public static final String STATUS_DELIVERED = "DELIVERED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    private final String orderId;
    private final String customerName;
    private final String orderDate;
    private final List<CartItem> purchasedItems;
    private final double subtotal;
    private final double discountAmount;
    private final double finalAmount;
    private final String discountPolicyApplied;
    private final String paymentMethod;
    private final String paymentReference;
    private String orderStatus;

    public Order(String orderId, String customerName, List<CartItem> items,
                 double subtotal, double discountAmount, double finalAmount, String discountPolicyApplied) {
        this(orderId, customerName, LocalDateTime.now().format(FORMATTER), items,
                subtotal, discountAmount, finalAmount, discountPolicyApplied,
                "CASH", "N/A", STATUS_PAID);
    }

    public Order(String orderId, String customerName, List<CartItem> items,
                 double subtotal, double discountAmount, double finalAmount, String discountPolicyApplied,
                 String paymentMethod, String paymentReference) {
        this(orderId, customerName, LocalDateTime.now().format(FORMATTER), items,
                subtotal, discountAmount, finalAmount, discountPolicyApplied,
                paymentMethod, paymentReference, STATUS_PAID);
    }

    /**
     * Overloaded constructor allowing reconstruction of persisted orders with full metadata.
     */
    public Order(String orderId, String customerName, String orderDate, List<CartItem> items,
                 double subtotal, double discountAmount, double finalAmount, String discountPolicyApplied) {
        this(orderId, customerName, orderDate, items, subtotal, discountAmount, finalAmount,
                discountPolicyApplied, "CASH", "N/A", STATUS_PAID);
    }

    public Order(String orderId, String customerName, String orderDate, List<CartItem> items,
                 double subtotal, double discountAmount, double finalAmount, String discountPolicyApplied,
                 String paymentMethod, String paymentReference, String orderStatus) {
        this.orderId = orderId;
        this.customerName = (customerName == null || customerName.trim().isEmpty())
                ? "Valued Customer"
                : customerName.trim();
        this.orderDate = (orderDate == null || orderDate.trim().isEmpty())
                ? LocalDateTime.now().format(FORMATTER)
                : orderDate.trim();
        this.purchasedItems = new ArrayList<>(items);
        this.subtotal = subtotal;
        this.discountAmount = discountAmount;
        this.finalAmount = finalAmount;
        this.discountPolicyApplied = (discountPolicyApplied == null || discountPolicyApplied.trim().isEmpty())
                ? "Standard"
                : discountPolicyApplied.trim();
        this.paymentMethod = (paymentMethod == null || paymentMethod.trim().isEmpty())
                ? "CASH"
                : paymentMethod.trim();
        this.paymentReference = (paymentReference == null || paymentReference.trim().isEmpty())
                ? "N/A"
                : paymentReference.trim();
        this.orderStatus = (orderStatus == null || orderStatus.trim().isEmpty())
                ? STATUS_PAID
                : orderStatus.trim().toUpperCase();
    }

    public String getOrderId() {
        return orderId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getOrderDate() {
        return orderDate;
    }

    public List<CartItem> getPurchasedItems() {
        return new ArrayList<>(purchasedItems);
    }

    public double getSubtotal() {
        return subtotal;
    }

    public double getDiscountAmount() {
        return discountAmount;
    }

    public double getFinalAmount() {
        return finalAmount;
    }

    public String getDiscountPolicyApplied() {
        return discountPolicyApplied;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public String getOrderStatus() {
        return orderStatus;
    }

    public void setOrderStatus(String orderStatus) {
        if (orderStatus != null && !orderStatus.trim().isEmpty()) {
            this.orderStatus = orderStatus.trim().toUpperCase();
        }
    }

    /**
     * Generates a formatted console tax invoice / receipt using StringBuilder.
     */
    public String generateInvoiceString() {
        StringBuilder sb = new StringBuilder();
        sb.append("========================================================================\n");
        sb.append("                      OFFICIAL TAX INVOICE / RECEIPT                    \n");
        sb.append("========================================================================\n");
        sb.append(String.format("Order ID   : %-25s Date   : %s\n", orderId, orderDate));
        sb.append(String.format("Customer   : %-25s Status : %s\n", customerName, orderStatus));
        sb.append(String.format("Payment    : %-25s Ref ID : %s\n", paymentMethod, paymentReference));
        sb.append("------------------------------------------------------------------------\n");
        sb.append(String.format("%-8s | %-22s | %-10s | %-6s | %-12s\n",
                "ID", "Product Name", "Price (₹)", "Qty", "Total (₹)"));
        sb.append("------------------------------------------------------------------------\n");

        for (CartItem item : purchasedItems) {
            sb.append(String.format("%-8s | %-22s | ₹%-9.2f | %-6d | ₹%-11.2f\n",
                    item.getProduct().getId(),
                    item.getProduct().getName(),
                    item.getProduct().getPrice(),
                    item.getQuantity(),
                    item.getTotalPrice()));
        }

        sb.append("------------------------------------------------------------------------\n");
        sb.append(String.format("Subtotal                     : ₹%.2f\n", subtotal));
        sb.append(String.format("Discount (%-18s): -₹%.2f\n", discountPolicyApplied, discountAmount));
        sb.append("------------------------------------------------------------------------\n");
        sb.append(String.format("FINAL PAYABLE AMOUNT         : ₹%.2f\n", finalAmount));
        sb.append("========================================================================\n");
        sb.append("            Thank you for shopping with us! Please visit again.         \n");
        sb.append("========================================================================\n");
        return sb.toString();
    }

    public String toCsvString() {
        return String.format("%s,%s,%s,%.2f,%.2f,%.2f,%s,%s,%s,%s",
                orderId,
                customerName.replace(",", " "),
                orderDate,
                subtotal,
                discountAmount,
                finalAmount,
                discountPolicyApplied.replace(",", " "),
                paymentMethod.replace(",", " "),
                paymentReference.replace(",", " "),
                orderStatus);
    }

    @Override
    public String toString() {
        return String.format("[%s] %s | Customer: %-15s | Status: %-9s | Items: %2d | Final: ₹%.2f",
                orderId, orderDate, customerName, orderStatus, purchasedItems.size(), finalAmount);
    }
}
