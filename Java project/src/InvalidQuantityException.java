/**
 * Custom Exception: InvalidQuantityException
 * 
 * Thrown when an invalid quantity (such as zero or negative number) is entered.
 * Demonstrates: Custom Exceptions (OOPS CHO #9, Java CHO #7).
 */
public class InvalidQuantityException extends Exception {
    
    public InvalidQuantityException(String message) {
        super(message);
    }
}

