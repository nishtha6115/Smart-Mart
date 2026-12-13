/**
 * Concrete Class: PercentageDiscount
 * 
 * Applies a flat user-defined percentage discount (e.g. 15% festival offer).
 * Demonstrates:
 * - Inheritance (OOPS CHO #4)
 * - Constructor and 'this' keyword (OOPS CHO #2)
 * - Method Overriding (OOPS CHO #5)
 * - Runtime Polymorphism (OOPS CHO #6)
 */
public class PercentageDiscount extends DiscountPolicy {
    
    private double percentage;

    public PercentageDiscount(double percentage) {
        super("Flat " + percentage + "% Promotional Discount");
        this.percentage = Math.max(0.0, Math.min(100.0, percentage));
    }

    public double getPercentage() {
        return percentage;
    }

    public void setPercentage(double percentage) {
        this.percentage = Math.max(0.0, Math.min(100.0, percentage));
    }

    @Override
    public double calculateDiscount(double subtotal) {
        if (subtotal <= 0) {
            return 0.0;
        }
        return subtotal * (this.percentage / 100.0);
    }
}

