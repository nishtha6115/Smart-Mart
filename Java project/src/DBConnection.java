import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Utility Class: DBConnection
 * 
 * Centralizes JDBC connection management for MySQL.
 * Loads settings from db.properties (with optional environment variable overrides:
 * SMARTMART_DB_URL, SMARTMART_DB_USER, SMARTMART_DB_PASSWORD).
 */
public final class DBConnection {

    private static final String PROPERTIES_FILE = "db.properties";
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/smart_mart?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "";

    private static String url;
    private static String user;
    private static String password;

    static {
        loadConfiguration();
        loadDriver();
    }

    private DBConnection() {
        // Utility class
    }

    private static synchronized void loadConfiguration() {
        Properties props = new Properties();
        try (InputStream in = new FileInputStream(PROPERTIES_FILE)) {
            props.load(in);
        } catch (IOException ignored) {
            // Fall back to classpath or defaults if db.properties is not in working directory
            try (InputStream cpIn = DBConnection.class.getClassLoader().getResourceAsStream(PROPERTIES_FILE)) {
                if (cpIn != null) {
                    props.load(cpIn);
                }
            } catch (IOException alsoIgnored) {
                // Use defaults below
            }
        }

        url = firstNonBlank(System.getenv("SMARTMART_DB_URL"), props.getProperty("db.url"), DEFAULT_URL);
        user = firstNonBlank(System.getenv("SMARTMART_DB_USER"), props.getProperty("db.user"), DEFAULT_USER);
        password = firstNonNull(System.getenv("SMARTMART_DB_PASSWORD"), props.getProperty("db.password"), DEFAULT_PASSWORD);
    }

    private static void loadDriver() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(
                    "MySQL JDBC Driver (com.mysql.cj.jdbc.Driver) not found on classpath. "
                    + "Include lib/mysql-connector-j-9.5.0.jar when compiling and running.", e);
        }
    }

    /**
     * Allows overriding database connection settings programmatically (e.g., for testing).
     */
    public static synchronized void configure(String customUrl, String customUser, String customPassword) {
        if (customUrl != null && !customUrl.trim().isEmpty()) {
            url = customUrl.trim();
        }
        if (customUser != null) {
            user = customUser;
        }
        if (customPassword != null) {
            password = customPassword;
        }
    }

    /**
     * Reloads configuration from db.properties and environment variables.
     */
    public static synchronized void reloadConfiguration() {
        loadConfiguration();
    }

    /**
     * Opens and returns a new JDBC Connection to MySQL.
     * Callers are responsible for closing the connection (e.g., try-with-resources).
     */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    /**
     * Tests connectivity to the configured MySQL database.
     */
    public static boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && conn.isValid(3);
        } catch (SQLException e) {
            return false;
        }
    }

    public static String getUrl() {
        return url;
    }

    public static String getUser() {
        return user;
    }

    private static String firstNonBlank(String a, String b, String fallback) {
        if (a != null && !a.trim().isEmpty()) {
            return a.trim();
        }
        if (b != null && !b.trim().isEmpty()) {
            return b.trim();
        }
        return fallback;
    }

    private static String firstNonNull(String a, String b, String fallback) {
        if (a != null) {
            return a;
        }
        if (b != null) {
            return b;
        }
        return fallback;
    }
}
