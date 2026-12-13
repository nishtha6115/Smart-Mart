/**
 * Concrete Class: TieredDiscountPolicy
 * 
 * Implements the standard college requirement discount slabs:
 * - Subtotal below ₹1,000: 0% discount
 * - Subtotal ₹1,000 to ₹4,999: 5% discount
 * - Subtotal ₹5,000 or above: 10% discount
 * 
 * Demonstrates:
 * - Inheritance from abstract class (OOPS CHO #4, #7)
 * - Method Overriding (OOPS CHO #5)
 * - Runtime Polymorphism (OOPS CHO #6)
 */
public class TieredDiscountPolicy extends DiscountPolicy {
    
    public TieredDiscountPolicy() {
        super("Tiered Slab Discount (0% / 5% / 10%)");
    }

    @Override
    public double calculateDiscount(double subtotal) {
        if (subtotal < 0) {
            return 0.0;
        }
        
        if (subtotal < 1000.0) {
            return 0.0; // 0%
        } else if (subtotal < 5000.0) {
            return subtotal * 0.05; // 5%
        } else {
            return subtotal * 0.10; // 10%
        }
    }

    /**
     * Helper to get human-readable slab tier percentage applied.
     */
    public String getTierPercentageString(double subtotal) {
        if (subtotal < 1000.0) {
            return "0%";
        } else if (subtotal < 5000.0) {
            return "5%";
        } else {
            return "10%";
        }
    }
}

