/**
 * Custom Exception: EmptyCartException
 * 
 * Thrown when attempting an operation (checkout, removal, update) on an empty cart.
 * Demonstrates: Custom Exceptions (OOPS CHO #9, Java CHO #7).
 */
public class EmptyCartException extends Exception {
    
    public EmptyCartException(String message) {
        super(message);
    }
}

