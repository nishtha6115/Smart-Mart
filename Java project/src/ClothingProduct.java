/**
 * Subclass: ClothingProduct
 * 
 * Demonstrates:
 * - Inheritance (OOPS CHO #4)
 * - The 'super' keyword
 * - Method Overriding (OOPS CHO #5)
 * - Runtime Polymorphism (OOPS CHO #6)
 */
public class ClothingProduct extends Product {
    
    private static final long serialVersionUID = 1L;
    
    // Additional attribute specific to apparel
    private String size; // e.g., "S", "M", "L", "XL", "32", "34"

    public ClothingProduct(String id, String name, double price, int stock, String size) {
        super(id, name, price, stock, "Clothing");
        this.size = (size == null || size.trim().isEmpty()) ? "Free Size" : size;
    }

    public String getSize() {
        return size;
    }

    public void setSize(String size) {
        this.size = size;
    }

    /**
     * Method overriding: provides specialized details for apparel.
     */
    @Override
    public String getDetails() {
        return "Clothing (Size: " + size + ")";
    }

    @Override
    public String getExtraAttribute() {
        return size;
    }
}

