/**
 * Custom Exception: InvalidPriceException
 * 
 * Thrown when an invalid price (such as <= 0) is specified for a product.
 * Demonstrates: Custom Exceptions (OOPS CHO #9, Java CHO #7).
 */
public class InvalidPriceException extends Exception {
    
    public InvalidPriceException(String message) {
        super(message);
    }
}

