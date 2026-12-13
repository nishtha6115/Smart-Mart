/**
 * Abstract Class: DiscountPolicy
 * 
 * Defines the contract for different discount computation strategies.
 * Demonstrates:
 * - Abstraction using Abstract Class (OOPS CHO #7)
 * - Method Overloading (OOPS CHO #5)
 * - Foundation for Runtime Polymorphism (OOPS CHO #6)
 */
public abstract class DiscountPolicy {
    
    protected String policyName;

    public DiscountPolicy(String policyName) {
        this.policyName = policyName;
    }

    public String getPolicyName() {
        return policyName;
    }

    /**
     * Abstract method that must be implemented by concrete discount policies.
     * 
     * @param subtotal Cart subtotal before discount
     * @return Discount amount in Rupees
     */
    public abstract double calculateDiscount(double subtotal);

    /**
     * Method Overloading: calculate discount with an optional flat promo coupon.
     * Demonstrates Method Overloading (OOPS CHO #5).
     * 
     * @param subtotal Cart subtotal before discount
     * @param promoCodeDiscount Additional flat promotional amount
     * @return Total discount amount
     */
    public double calculateDiscount(double subtotal, double promoCodeDiscount) {
        double baseDiscount = calculateDiscount(subtotal);
        return baseDiscount + Math.max(0.0, promoCodeDiscount);
    }
}

