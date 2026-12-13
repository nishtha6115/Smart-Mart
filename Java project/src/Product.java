import java.io.Serializable;
import java.util.Comparator;
import java.util.Objects;

/**
 * Base Class: Product
 *
 * Represents a generic product in the e-commerce inventory.
 * Demonstrates:
 * - Classes and Objects (OOPS CHO #1)
 * - Constructors and the 'this' keyword (OOPS CHO #2)
 * - Encapsulation with private fields and getters/setters (OOPS CHO #3)
 * - Serialization support (OOPS CHO #12)
 * - Inheritance Base Class (OOPS CHO #4)
 * - Comparable<Product> and Comparator<Product> implementations
 */
public class Product implements Serializable, Comparable<Product> {

    private static final long serialVersionUID = 1L;

    // Reusable Comparators for flexible catalog ordering and PriorityQueue alerts
    public static final Comparator<Product> BY_ID_ASC =
            Comparator.comparing(Product::getId, String.CASE_INSENSITIVE_ORDER);
    public static final Comparator<Product> BY_NAME_ASC =
            Comparator.comparing(Product::getName, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(BY_ID_ASC);
    public static final Comparator<Product> BY_PRICE_ASC =
            Comparator.comparingDouble(Product::getPrice)
                    .thenComparing(BY_ID_ASC);
    public static final Comparator<Product> BY_PRICE_DESC =
            Comparator.comparingDouble(Product::getPrice).reversed()
                    .thenComparing(BY_ID_ASC);
    public static final Comparator<Product> BY_STOCK_ASC =
            Comparator.comparingInt(Product::getStock)
                    .thenComparing(BY_ID_ASC);

    // Encapsulated private attributes
    private String id;
    private String name;
    private double price;
    private int stock;
    private String category;

    /**
     * Default constructor
     */
    public Product() {
        this.id = "";
        this.name = "";
        this.price = 0.01;
        this.stock = 0;
        this.category = "General";
    }

    /**
     * Primary constructor demonstrating the 'this' keyword and constructor initialization.
     */
    public Product(String id, String name, double price, int stock, String category) {
        this.id = (id == null) ? "" : id.trim().toUpperCase();
        this.name = (name == null) ? "" : name.trim();
        setPrice(price);
        setStock(stock);
        this.category = (category == null || category.trim().isEmpty()) ? "General" : category.trim();
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = (id == null) ? "" : id.trim().toUpperCase();
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = (name == null) ? "" : name.trim();
    }

    public double getPrice() {
        return this.price;
    }

    public void setPrice(double price) {
        if (price <= 0) {
            throw new IllegalArgumentException("Price must be greater than zero.");
        }
        this.price = price;
    }

    public int getStock() {
        return this.stock;
    }

    public void setStock(int stock) {
        if (stock < 0) {
            throw new IllegalArgumentException("Stock cannot be negative.");
        }
        this.stock = stock;
    }

    public String getCategory() {
        return this.category;
    }

    public void setCategory(String category) {
        this.category = (category == null || category.trim().isEmpty()) ? "General" : category.trim();
    }

    /**
     * Polymorphic method to be overridden by subclasses.
     */
    public String getDetails() {
        return "Category: " + this.category;
    }

    /**
     * Method to convert Product to CSV line for File I/O export.
     */
    public String toCsvString() {
        return String.format("%s,%s,%.2f,%d,%s,%s",
                id, sanitizeCsv(name), price, stock, sanitizeCsv(category), sanitizeCsv(getExtraAttribute()));
    }

    private String sanitizeCsv(String val) {
        return (val == null) ? "" : val.replace(",", " ").trim();
    }

    /**
     * Returns extra attribute specific to subclass (or N/A for general).
     */
    public String getExtraAttribute() {
        return "N/A";
    }

    @Override
    public int compareTo(Product other) {
        if (other == null) {
            return 1;
        }
        return this.id.compareToIgnoreCase(other.id);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || !(o instanceof Product)) return false;
        Product product = (Product) o;
        return Objects.equals(id == null ? null : id.toUpperCase(),
                product.id == null ? null : product.id.toUpperCase());
    }

    @Override
    public int hashCode() {
        return Objects.hash(id == null ? null : id.toUpperCase());
    }

    @Override
    public String toString() {
        return String.format("[%s] %-22s | ₹%-9.2f | Stock: %-4d | %s",
                id, name, price, stock, getDetails());
    }
}
