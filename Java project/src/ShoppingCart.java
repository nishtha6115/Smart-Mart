import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Class: ShoppingCart
 *
 * Represents a customer's active shopping cart session.
 *
 * Demonstrates:
 * - Collections: LinkedHashMap (preserves insertion order) and ArrayList (Java CHO #1, OOPS CHO #10)
 * - Safe removal via Iterator.remove()
 * - Method Overloading (OOPS CHO #5)
 * - Custom Exceptions (OOPS CHO #9)
 * - Stream API and Lambda Expressions (Java CHO #10)
 * - Runtime Polymorphism with DiscountPolicy (OOPS CHO #6)
 */
public class ShoppingCart {

    // Preserves item insertion order and prevents duplicate entries using product ID as key
    private final Map<String, CartItem> items;
    private DiscountPolicy discountPolicy;

    public ShoppingCart() {
        this.items = new LinkedHashMap<>();
        this.discountPolicy = new TieredDiscountPolicy();
    }

    public DiscountPolicy getDiscountPolicy() {
        return discountPolicy;
    }

    public void setDiscountPolicy(DiscountPolicy discountPolicy) {
        if (discountPolicy != null) {
            this.discountPolicy = discountPolicy;
        }
    }

    /**
     * Method Overloading 1: Adds a product with a specified quantity.
     * Prevents duplicate entries: updates existing item quantity instead.
     */
    public void addItem(Product product, int quantity)
            throws InvalidQuantityException, InsufficientStockException {

        if (product == null) {
            throw new IllegalArgumentException("Product cannot be null.");
        }
        if (quantity <= 0) {
            throw new InvalidQuantityException("Quantity must be a positive integer greater than zero.");
        }

        String id = product.getId().toUpperCase();
        int currentQtyInCart = items.containsKey(id) ? items.get(id).getQuantity() : 0;
        int totalRequestedQty = currentQtyInCart + quantity;

        if (totalRequestedQty > product.getStock()) {
            throw new InsufficientStockException(String.format(
                    "Cannot add %d units. Available stock: %d (Already in cart: %d)",
                    quantity, product.getStock(), currentQtyInCart));
        }

        if (items.containsKey(id)) {
            items.get(id).setQuantity(totalRequestedQty);
        } else {
            items.put(id, new CartItem(product, quantity));
        }
    }

    /**
     * Method Overloading 2: Adds a single unit of the product.
     */
    public void addItem(Product product)
            throws InvalidQuantityException, InsufficientStockException {
        addItem(product, 1);
    }

    /**
     * Removes a product safely using Iterator.remove() so concurrent modification is prevented.
     */
    public boolean removeItem(String productId) throws EmptyCartException, ProductNotFoundException {
        if (items.isEmpty()) {
            throw new EmptyCartException("Shopping cart is empty. Nothing to remove.");
        }
        if (productId == null || productId.trim().isEmpty()) {
            throw new ProductNotFoundException("Product ID cannot be empty.");
        }
        String targetId = productId.trim().toUpperCase();
        Iterator<Map.Entry<String, CartItem>> iterator = items.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, CartItem> entry = iterator.next();
            if (entry.getKey().equalsIgnoreCase(targetId)) {
                iterator.remove();
                return true;
            }
        }
        throw new ProductNotFoundException("Product ID '" + productId + "' is not present in your cart.");
    }

    /**
     * Removes all items matching a category safely using Iterator.remove().
     */
    public int removeItemsByCategory(String category) {
        if (category == null || category.trim().isEmpty() || items.isEmpty()) {
            return 0;
        }
        int removed = 0;
        Iterator<Map.Entry<String, CartItem>> iterator = items.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, CartItem> entry = iterator.next();
            if (entry.getValue().getProduct().getCategory().equalsIgnoreCase(category.trim())) {
                iterator.remove();
                removed++;
            }
        }
        return removed;
    }

    /**
     * Updates the exact quantity of an existing cart item.
     */
    public void updateQuantity(String productId, int newQuantity, int availableStock)
            throws EmptyCartException, ProductNotFoundException, InvalidQuantityException, InsufficientStockException {

        if (items.isEmpty()) {
            throw new EmptyCartException("Shopping cart is empty.");
        }
        String id = productId.trim().toUpperCase();
        if (!items.containsKey(id)) {
            throw new ProductNotFoundException("Product ID '" + productId + "' was not found in your cart.");
        }
        if (newQuantity <= 0) {
            throw new InvalidQuantityException("Quantity must be greater than zero. To remove, use menu option 3.");
        }
        if (newQuantity > availableStock) {
            throw new InsufficientStockException(String.format(
                    "Cannot set quantity to %d. Only %d units available in stock.", newQuantity, availableStock));
        }

        items.get(id).setQuantity(newQuantity);
    }

    /**
     * Returns a copy of all cart items as an ArrayList (preserving insertion order).
     */
    public List<CartItem> getItems() {
        return new ArrayList<>(items.values());
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public int getItemCount() {
        return items.size();
    }

    /**
     * Clears all items in the cart (e.g. after successful checkout).
     */
    public void clear() {
        items.clear();
    }

    /**
     * Calculates subtotal using Stream API and Method References.
     */
    public double calculateSubtotal() {
        return items.values().stream()
                .mapToDouble(CartItem::getTotalPrice)
                .sum();
    }

    /**
     * Computes the total quantity of items using Stream API.
     */
    public int getTotalUnits() {
        return items.values().stream()
                .mapToInt(CartItem::getQuantity)
                .sum();
    }

    /**
     * Calculates discount based on active polymorphic DiscountPolicy.
     */
    public double calculateDiscount() {
        double subtotal = calculateSubtotal();
        return discountPolicy.calculateDiscount(subtotal);
    }

    /**
     * Calculates final payable amount = Subtotal - Discount.
     */
    public double calculateFinalAmount() {
        double subtotal = calculateSubtotal();
        double discount = calculateDiscount();
        return Math.max(0.0, subtotal - discount);
    }
}
