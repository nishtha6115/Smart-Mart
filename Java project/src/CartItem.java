import java.io.Serializable;

/**
 * Class: CartItem
 * 
 * Represents an individual line item inside a customer's shopping cart.
 * Links a Product with a requested quantity.
 * 
 * Demonstrates:
 * - Classes and Objects (OOPS CHO #1)
 * - Encapsulation (OOPS CHO #3)
 * - Serialization (OOPS CHO #12)
 */
public class CartItem implements Serializable {
    
    private static final long serialVersionUID = 1L;

    private Product product;
    private int quantity;

    public CartItem(Product product, int quantity) {
        if (product == null) {
            throw new IllegalArgumentException("Product cannot be null.");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero.");
        }
        this.product = product;
        this.quantity = quantity;
    }

    public Product getProduct() {
        return this.product;
    }

    public void setProduct(Product product) {
        if (product == null) {
            throw new IllegalArgumentException("Product cannot be null.");
        }
        this.product = product;
    }

    public int getQuantity() {
        return this.quantity;
    }

    public void setQuantity(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero.");
        }
        this.quantity = quantity;
    }

    /**
     * Calculates the subtotal price for this cart line item.
     * 
     * @return Unit Price * Quantity
     */
    public double getTotalPrice() {
        return this.product.getPrice() * this.quantity;
    }

    @Override
    public String toString() {
        return String.format("%-10s | %-20s | ₹%-9.2f | %-8d | ₹%-10.2f",
                product.getId(),
                product.getName(),
                product.getPrice(),
                quantity,
                getTotalPrice());
    }
}

