/**
 * Custom Exception: ProductNotFoundException
 * 
 * Thrown when a requested product ID cannot be found in the product catalog.
 * Demonstrates: Custom Exceptions (OOPS CHO #9, Java CHO #7).
 */
public class ProductNotFoundException extends Exception {
    
    // Constructor accepting custom error message
    public ProductNotFoundException(String message) {
        super(message);
    }
}

