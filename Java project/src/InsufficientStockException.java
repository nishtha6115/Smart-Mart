/**
 * Custom Exception: InsufficientStockException
 * 
 * Thrown when the requested quantity for a product exceeds available inventory.
 * Demonstrates: Custom Exceptions (OOPS CHO #9, Java CHO #7).
 */
public class InsufficientStockException extends Exception {
    
    // Constructor accepting custom error message
    public InsufficientStockException(String message) {
        super(message);
    }
}

