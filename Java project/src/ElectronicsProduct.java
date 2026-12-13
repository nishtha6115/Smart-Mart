/**
 * Subclass: ElectronicsProduct
 * 
 * Demonstrates:
 * - Inheritance (OOPS CHO #4) - inherits common attributes from Product
 * - The 'super' keyword in constructors
 * - Method Overriding (OOPS CHO #5)
 * - Runtime Polymorphism (OOPS CHO #6)
 */
public class ElectronicsProduct extends Product {
    
    private static final long serialVersionUID = 1L;
    
    // Additional attribute specific to electronics
    private int warrantyMonths;

    public ElectronicsProduct(String id, String name, double price, int stock, int warrantyMonths) {
        // Calls the superclass constructor using super keyword
        super(id, name, price, stock, "Electronics");
        this.warrantyMonths = Math.max(0, warrantyMonths);
    }

    public int getWarrantyMonths() {
        return warrantyMonths;
    }

    public void setWarrantyMonths(int warrantyMonths) {
        this.warrantyMonths = Math.max(0, warrantyMonths);
    }

    /**
     * Method overriding: provides specialized details for electronic items.
     */
    @Override
    public String getDetails() {
        return "Electronics (Warranty: " + warrantyMonths + " months)";
    }

    @Override
    public String getExtraAttribute() {
        return String.valueOf(warrantyMonths);
    }
}

