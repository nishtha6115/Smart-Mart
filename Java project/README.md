# Smart Mart - Console-Based Shopping Cart Application

A robust, menu-driven **Shopping Cart Application** developed in **Core Java**. This project implements and demonstrates all core **Object-Oriented Programming (OOPS) Course Learning Outcomes (CHO)** and **Advanced Java Course Learning Outcomes (CHO)** required for computer science curriculum.

---

## Table of Contents
1. [Project Overview](#project-overview)
2. [Project Architecture & Directory Structure](#project-architecture--directory-structure)
3. [Course Learning Outcomes (CHO) Implementation Matrix](#course-learning-outcomes-cho-implementation-matrix)
   - [A. OOPS CHO Concepts](#a-oops-cho-concepts)
   - [B. Java CHO Concepts](#b-java-cho-concepts)
4. [Application Features & Menu Guide](#application-features--menu-guide)
5. [Compilation & Execution Instructions](#compilation--execution-instructions)
6. [Multithreading & Synchronization Design](#multithreading--synchronization-design)
7. [File Handling & Data Persistence](#file-handling--data-persistence)
8. [Comprehensive Test Cases (12 Test Scenarios)](#comprehensive-test-cases-12-test-scenarios)
9. [Sample Console Output](#sample-console-output)

---

## 1. Project Overview

Smart Mart is a **100% console-based e-commerce shopping cart system** powered by **Core Java, JDBC, and MySQL**. It provides a real-world shopping workflow where customers can browse items, maintain an active cart, receive tiered discounts, place concurrent transactional checkout orders, and review past order histories. All inventory updates, orders, and line items persist reliably in MySQL across restarts (with legacy sample files also preserved in `data/`).

---

## 2. Project Architecture & Directory Structure

```
ShoppingCartApplication/
│
├── src/
│   ├── Main.java                     # Console UI loop, input validation & menu controller
│   ├── Product.java                  # Base entity for products (implements Serializable)
│   ├── ElectronicsProduct.java       # Subclass inheriting Product (adds warranty)
│   ├── ClothingProduct.java          # Subclass inheriting Product (adds size)
│   ├── CartItem.java                 # Cart line item linking Product and quantity
│   ├── ShoppingCart.java             # In-memory cart operations & discount calculation
│   ├── GenericRepository.java        # Generic CRUD interface with type parameters <T, ID>
│   ├── ProductRepository.java        # JDBC Repository implementing GenericRepository<Product, String>
│   ├── OrderRepository.java          # JDBC Repository implementing GenericRepository<Order, String>
│   ├── DBConnection.java             # MySQL JDBC connection utility reading db.properties
│   ├── DataAccessException.java      # Unchecked wrapper exception for JDBC SQLExceptions
│   ├── InventoryManager.java         # Thread-safe stock management & transactional operations
│   ├── DiscountPolicy.java           # Abstract class defining polymorphic discount calculations
│   ├── TieredDiscountPolicy.java     # Concrete policy implementing 0% / 5% / 10% slab logic
│   ├── PercentageDiscount.java       # Concrete policy implementing flat percentage discount
│   ├── Order.java                    # Immutable completed purchase record (implements Serializable)
│   ├── OrderProcessingTask.java      # Runnable task simulating background verification & sleep
│   ├── OrderSavingTask.java          # Runnable task executing transactional checkout in MySQL
│   ├── OrderManager.java             # Manages ExecutorService, Thread join(), and Stream analytics
│   ├── ProductNotFoundException.java # Custom exception when ID is missing from catalog
│   ├── InsufficientStockException.java# Custom exception when requested quantity exceeds stock
│   ├── InvalidQuantityException.java # Custom exception for non-positive quantities
│   ├── EmptyCartException.java       # Custom exception for operations on an empty cart
│   ├── InvalidPriceException.java    # Custom exception for negative or zero prices
│   └── AppTestSuite.java             # Automated test suite testing all 14 core & JDBC scenarios
│
├── lib/
│   └── mysql-connector-j-9.5.0.jar   # MySQL Connector/J JDBC driver (included)
├── sql/
│   └── smart_mart_schema.sql         # MySQL database, tables & default seed script
├── data/
│   ├── products.txt                  # Legacy sample CSV product catalog reference
│   ├── orders.txt                    # Legacy sample formatted invoice text reference
│   └── orders.dat                    # Legacy sample serialized orders reference
├── db.properties.example             # Template JDBC config (copy to db.properties locally)
├── db.properties                     # Local MySQL credentials (git-ignored, never committed)
├── .gitignore                        # Excludes db.properties, bin/, *.class, IDE/OS files
├── bin/                              # Compiled .class bytecode files (generated locally)
└── README.md                         # Detailed project documentation and teammate setup guide
```

---

## 3. Course Learning Outcomes (CHO) Implementation Matrix

### A. OOPS CHO Concepts

| # | OOPS Concept | Implementation Location | Practical Purpose in Project |
|---|---|---|---|
| 1 | **Classes and Objects** | `Product`, `CartItem`, `Order`, `ShoppingCart` | Models real-world retail entities with state and behavior. |
| 2 | **Constructors & `this` Keyword** | All classes (e.g., `Product.java`, `CartItem.java`) | Distinguishes instance fields from constructor parameters (`this.id = id;`) and chains constructors (`this(...)`). |
| 3 | **Encapsulation** | All entity and manager classes | Private fields with public getters/setters enforcing domain rules (e.g., rejecting negative stock or prices). |
| 4 | **Inheritance** | `ElectronicsProduct extends Product`<br>`ClothingProduct extends Product`<br>`TieredDiscountPolicy extends DiscountPolicy` | Reuses code and builds specialized domains (electronics add warranty, clothing adds size). |
| 5 | **Method Overloading & Overriding** | **Overriding:** `@Override getDetails()` in `Product` subclasses, `@Override calculateDiscount()` in discount policies.<br>**Overloading:** `cart.addItem(Product, int)` vs `cart.addItem(Product)` and `inventory.updatePrice(id, double)` vs `inventory.updatePrice(id, double, boolean)`. | Overriding provides specialized subclass behavior; overloading allows multiple intuitive calling signatures. |
| 6 | **Runtime Polymorphism** | `DiscountPolicy policy = new TieredDiscountPolicy();`<br>`policy.calculateDiscount(subtotal);` | Dynamic method dispatch allows changing discount calculation strategies seamlessly at runtime. |
| 7 | **Abstraction (Abstract Class & Interface)** | `abstract class DiscountPolicy`<br>`interface GenericRepository<T, ID>` | Defines behavioral contracts without exposing implementation mechanics. |
| 8 | **Exception Handling (`try`, `catch`, `finally`)** | `Main.java`, `ProductRepository.java`, `OrderManager.java` | Prevents crashes; handles bad user input, missing files, and network/thread interruptions gracefully. |
| 9 | **Custom Exceptions** | `ProductNotFoundException`, `InsufficientStockException`, `InvalidQuantityException`, `EmptyCartException`, `InvalidPriceException` | Expresses explicit business errors with meaningful messages to the customer. |
| 10 | **Collections Framework** | `ArrayList`, `LinkedHashMap` (`ShoppingCart` + `Iterator.remove()`), `TreeMap` (category grouping), `PriorityQueue` (low-stock alerts), `Comparable` & `Comparator` (`Product`) | Preserves cart insertion order, safely removes items via `Iterator.remove()`, groups sorted categories, and prioritizes low-stock alerts. |
| 11 | **File Handling** | `InventoryManager.java` (`exportInventoryToCsv`, `importProductsFromCsv`), `OrderManager.java` (`exportOrdersToCsv`) | Exports catalog/orders with `BufferedWriter`/`FileWriter` and imports/validates CSV products with `BufferedReader`. |
| 12 | **Serialization & Deserialization** | `Order.java`, `CartItem.java`, `Product.java` implements `Serializable`; `orders.dat` handled via `ObjectOutputStream` / `ObjectInputStream` | Persists entire complex in-memory order graphs across system restarts. |

---

### B. Java CHO Concepts

| # | Java Concept | Implementation Location | Practical Purpose in Project |
|---|---|---|---|
| 1 | **Collections (`LinkedHashMap`, `TreeMap`, `PriorityQueue`)** | `ShoppingCart.java`, `InventoryManager.java`, `Product.java` | Insertion-ordered cart with `Iterator.remove()`, alphabetical category grouping (`TreeMap`), and min-heap stock alerts (`PriorityQueue`). |
| 2 | **Thread Class & Runnable Interface** | `OrderProcessingTask implements Runnable`<br>`OrderSavingTask implements Runnable`<br>`Thread auditThread = new Thread(...)` | Producer-consumer checkout processing, persistence, and digital audit signing. |
| 3 | **Multithreading & Coordination** | `OrderManager.CheckoutCoordinator`, `OrderProcessingTask`, `OrderSavingTask` | Coordinates payment verification and transactional persistence with `synchronized`, `wait()`, `notifyAll()`, and `join()`. |
| 4 | **Thread Control (`sleep()`, `join()`)** | `OrderProcessingTask.java` (`Thread.sleep`), `OrderManager.java` (`auditThread.join()`), `Thread.getState()` logs | Logs thread states (`NEW`, `RUNNABLE`, `TERMINATED`) and awaits audit completion before printing invoices. |
| 5 | **Synchronization (`synchronized`)** | `InventoryManager.java`, `OrderManager.CheckoutCoordinator`, `ProductRepository.java`, `OrderRepository.java` | Eliminates race conditions across concurrent inventory updates and checkout monitors. |
| 6 | **ExecutorService & Thread Pools** | `OrderManager.java` (`Executors.newFixedThreadPool(2)`) | Manages pooled reusable worker threads and guarantees clean shutdown via `shutdown()` / `awaitTermination()`. |
| 7 | **Exception Handling & Validation** | Across all manager and UI methods | Validates UPI/Card/CSV/numeric inputs with regex, wrapper parsing, exception chaining, and Scanner retry loops. |
| 8 | **File Handling (`BufferedReader` & `BufferedWriter`)** | `InventoryManager.java`, `OrderManager.java` | Performs CSV catalog import/validation and inventory/order exports under `data/`. |
| 9 | **Generics & Bounded Wildcards** | `GenericRepository<T, ID>` (`saveAll(Iterable<? extends T>)`, `collectAllInto(Collection<? super T>)`) | Type-safe repository contract supporting subtype/supertype bulk operations. |
| 10 | **Lambda Expressions & Stream API** | `ShoppingCart.java`, `InventoryManager.java`, `OrderManager.java` | `filter`, `map`, `sorted`, `distinct`, `skip`, `limit` pagination, Top-3 reports, and revenue analytics. |

---

## 4. Application Features & Menu Guide

The application offers 9 distinct console operations:

1. **Display Available Products**: Shows catalog ID, name, category, price, stock, and specifications, with interactive sorting (`BY_PRICE_ASC`, `BY_PRICE_DESC`, `BY_NAME_ASC`), `TreeMap` category grouping, keyword search, and Stream pagination (`skip`/`limit`).
2. **Add Product to Cart**: Prompts for product ID and quantity, checks stock availability, and automatically aggregates quantities in `LinkedHashMap`.
3. **Remove Product from Cart**: Safely removes an item from the cart using `Iterator.remove()`.
4. **Update Product Quantity**: Modifies the quantity of a cart item with stock boundary verification (entering 0 removes the item).
5. **View Shopping Cart**: Displays all cart line items, line totals, item counts, subtotal, applied discount, and estimated final amount.
6. **Admin Panel (PIN Protected — Default PIN: `2502`)**:
   - Add new products (`ElectronicsProduct`, `ClothingProduct`, or general `Product`)
   - Update product price (direct or % adjustment) & restock inventory
   - Remove / discontinue products
   - View `PriorityQueue` low-stock alerts, `TreeMap` categories, and Top-3 expensive items
   - View all orders & update order status (`CONFIRMED`, `SHIPPED`, `DELIVERED`, `CANCELLED` — cancelling atomically restores stock in MySQL)
   - View store/sales analytics summary
   - Export inventory/orders to CSV (`data/inventory_export.csv`, `data/orders_export.csv`) and import/validate products from CSV (`data/products.txt` or custom file)
7. **Generate Final Bill (Checkout & Scan & Pay)**: Lets customers choose `TieredDiscountPolicy` or promo code (`SMART10`, `SMART15`, `FEST20` via `PercentageDiscount`), select **Scan & Pay (Console ASCII QR + regex-validated UPI ID + reference verification)**, Cash, or Card, confirm or cancel before commit, and execute an atomic JDBC transaction + coordinated multithreaded processing.
8. **View Order History & Analytics**: Displays all historical orders with status and payment reference from MySQL, offers full `StringBuilder` invoice lookup, and computes Stream API metrics.
9. **Exit**: Gracefully shuts down background worker threads and exits cleanly.

---

## 5. Step-by-Step Setup Guide for Teammates (Windows, JDK, MySQL Workbench & JDBC)

Follow these steps in order on a fresh Windows machine to get Smart Mart running locally.

### Prerequisites
- **Java Development Kit (JDK 17 or higher)** (tested with OpenJDK 26; works on JDK 11+).
- **MySQL Server 8.0+** and **MySQL Workbench 8.0+** (or MySQL CLI).
- **MySQL Connector/J JDBC Driver** — already included in this repository at `lib/mysql-connector-j-9.5.0.jar`.

---

### Step 1: Clone or Download the Project
```powershell
git clone <YOUR_GITHUB_REPO_URL>
cd "Java project"
```
*(If your repo root is directly the project folder, just `cd` into the folder containing `src/`, `lib/`, `sql/`, and `db.properties.example`.)*

---

### Step 2: Install & Verify Java JDK on Windows
1. Open **PowerShell** and check if Java is already installed:
   ```powershell
   javac -version
   java -version
   ```
2. **If `javac` is not recognized:**
   - Install **Eclipse Temurin / OpenJDK (JDK 17 or 21+)** from https://adoptium.net/ (during installation, enable **"Add to PATH"** and **"Set JAVA_HOME"**).
   - Or if JDK is already installed via IntelliJ/Android Studio (e.g. `C:\Users\<YourName>\.jdks\openjdk-26.0.1\bin`), add it for your current PowerShell session:
     ```powershell
     $env:PATH = "C:\Users\$env:USERNAME\.jdks\openjdk-26.0.1\bin;" + $env:PATH
     javac -version
     ```

---

### Step 3: Install & Verify MySQL Server & MySQL Workbench on Windows
1. If you don't have MySQL yet, download **MySQL Installer for Windows** from https://dev.mysql.com/downloads/installer/ and install:
   - **MySQL Server 8.0**
   - **MySQL Workbench 8.0**
   - During setup, keep port **`3306`** and set a **`root` password** (write it down—you will need it in Step 5).
2. Confirm the MySQL Windows service is running:
   - Press `Win + R`, type `services.msc`, press Enter.
   - Verify **`MySQL80`** shows Status: **Running** (if not, right-click → **Start**).

---

### Step 4: Create the `smart_mart` Database Using MySQL Workbench
1. Open **MySQL Workbench 8.0**.
2. On the home screen under **MySQL Connections**, click **`Local instance MySQL80`** (`root@localhost:3306`) and enter your MySQL `root` password.
3. Click **File** → **Open SQL Script...** (`Ctrl + Shift + O`).
4. Select `sql/smart_mart_schema.sql` from this project folder and click **Open**.
5. Make sure no text is highlighted, then click the **plain lightning bolt icon (`⚡`)** (or press **`Ctrl + Shift + Enter`**) to run the entire script.
6. Confirm green checkmarks (`✔`) appear in **Action Output** at the bottom.
7. In the left **Navigator** → **Schemas** tab, click the **Refresh (`↻`)** icon and expand **`smart_mart` → `Tables`**. You should see:
   - `products` (seeded with 10 products `P101`–`P110`)
   - `orders`
   - `order_items`

*(Alternative via MySQL CLI: `mysql -u root -p < sql/smart_mart_schema.sql`)*

---

### Step 5: Configure Your Local `db.properties` File
Your repository tracks `db.properties.example` (template) and ignores `db.properties` via `.gitignore` so nobody's password is ever pushed to GitHub.

1. In the project root folder, copy `db.properties.example` to `db.properties`:
   ```powershell
   Copy-Item db.properties.example db.properties
   ```
2. Open `db.properties` in VS Code or Notepad and replace `YOUR_MYSQL_PASSWORD` with your local MySQL password (no quotes, no trailing spaces):
   ```properties
   db.url=jdbc:mysql://localhost:3306/smart_mart?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
   db.user=root
   db.password=your_actual_password
   ```
3. Save `db.properties`.

---

### Step 6: Exact Commands to Compile & Run the Project

#### Windows PowerShell / VS Code Terminal (Recommended)
Run from the project root (`Java project` folder):
```powershell
# 1. Create bin directory if missing and compile all Java sources with the MySQL JDBC driver
if (!(Test-Path bin)) { New-Item -ItemType Directory -Path bin | Out-Null }
javac -cp "lib/*" -d bin src/*.java

# 2. Run the 14-test automated verification suite (tests JDBC connection, CRUD, checkout & rollback)
java -cp "bin;lib/*" AppTestSuite

# 3. Launch the Smart Mart Console Application
java -cp "bin;lib/*" Main
```

#### Windows Command Prompt (`cmd.exe`)
```cmd
if not exist bin mkdir bin
javac -cp "lib\*" -d bin src\*.java
java -cp "bin;lib\*" AppTestSuite
java -cp "bin;lib\*" Main
```

#### Linux / macOS
```bash
mkdir -p bin
javac -cp "lib/*" -d bin src/*.java
java -cp "bin:lib/*" AppTestSuite
java -cp "bin:lib/*" Main
```

---

### Quick Troubleshooting for Teammates
| Error | Cause & Fix |
|---|---|
| `javac is not recognized` | JDK `bin` folder is not in `PATH` (see Step 2). |
| `Access denied for user 'root'@'localhost'` | Wrong or missing password in `db.properties` (ensure you copied `db.properties.example` to `db.properties`). |
| `Unknown database 'smart_mart'` | `sql/smart_mart_schema.sql` has not been executed yet in MySQL Workbench (see Step 4). |
| `Communications link failure` | MySQL service (`MySQL80`) is stopped; start it in `services.msc`. |
| `ClassNotFoundException: com.mysql.cj.jdbc.Driver` | Missing `lib/*` in `-cp`; run exact commands from Step 6 inside the project root. |

---

## 6. Multithreading & Synchronization Design

```mermaid
sequenceDiagram
    autonumber
    actor Customer as Customer (Main Thread)
    participant Cart as ShoppingCart
    participant Inv as InventoryManager (Synchronized)
    participant OM as OrderManager
    participant Pool as ExecutorService (Fixed Pool)
    participant Task1 as OrderProcessingTask (Thread 1)
    participant Task2 as OrderSavingTask (Thread 2)
    participant Audit as Audit-Signer-Thread (Thread Class)

    Customer->>Cart: Request Checkout
    Customer->>OM: processCheckout(name, cart)
    
    OM->>Pool: submit(OrderProcessingTask)
    OM->>Pool: submit(OrderSavingTask)
    OM->>Audit: new Thread().start()

    par Coordinated Execution
        Pool->>Task1: Thread.sleep(450ms) & verify payment
        Task1-->>Pool: coordinator.markPaymentVerified() [notifyAll]
        Pool->>Task2: coordinator.awaitPaymentVerification() [wait]
        Pool->>Task2: JDBC Transaction (Lock & deduct stock + insert order & items)
        Audit->>Audit: Thread.sleep(250ms) & create audit token
    end

    Audit-->>OM: auditThread.join() [TERMINATED]
    Task1-->>OM: future.get()
    Task2-->>OM: future.get() (commit or rollback)

    OM-->>Customer: Return Confirmed Order Object
    Customer->>Customer: Print Official Tax Invoice & Clear Cart
```

- **Thread Safety**: `InventoryManager` guards stock reductions using `synchronized` methods, preventing race conditions.
- **ExecutorService**: Decouples billing output from disk serialization and simulated payment gateway latencies.
- **Thread Diagnostics**: Console logs explicitly display thread names (`[pool-1-thread-1]`, `[Audit-Signer-Thread]`).

---

## 7. MySQL JDBC Data Persistence & Transactions

1. **`products` Table (`ProductRepository.java`)**:
   - Stores catalog records (`id`, `name`, `price`, `stock`, `category`, `extra_attribute`).
   - Full CRUD operations implemented with `PreparedStatement`.
   - Automatically seeded with 10 default products if the table is empty on startup.

2. **`orders` & `order_items` Tables (`OrderRepository.java`)**:
   - `orders` stores header details (`order_id`, `customer_name`, `order_date`, `subtotal`, `discount_amount`, `final_amount`, `discount_policy_applied`).
   - `order_items` stores line items with foreign keys to `orders` and `products`, plus snapshot `product_name` and `unit_price`.

3. **Transactional Checkout (`OrderSavingTask.java` + `InventoryManager.java`)**:
   - Runs inside a single JDBC transaction (`conn.setAutoCommit(false)`).
   - Locks and deducts stock (`SELECT ... FOR UPDATE`), inserts the `orders` row, and batch-inserts `order_items`, calling `conn.commit()` on full success or `conn.rollback()` on any error.

---

## 8. Comprehensive Test Cases (`AppTestSuite.java`)

`AppTestSuite` runs **7 offline core tests** (so it executes gracefully even if MySQL is not started) plus **7 live MySQL JDBC tests** when MySQL is reachable:

| # | Test Scenario | Mode | Expected Behavior | Status |
|---|---|---|---|:---:|
| O1 | `Comparable<Product>` & Comparators | Offline | Price asc/desc, stock asc, and ID ordering work cleanly. | **PASSED** |
| O2 | `ShoppingCart` `LinkedHashMap` & `Iterator.remove()` | Offline | Preserves order, aggregates duplicates, removes safely. | **PASSED** |
| O3 | Domain Exceptions | Offline | Throws `EmptyCartException`, `InvalidQuantityException`, `InsufficientStockException`. | **PASSED** |
| O4 | Polymorphic `DiscountPolicy` | Offline | Validates `TieredDiscountPolicy` (0%/5%/10%) & `PercentageDiscount`. | **PASSED** |
| O5 | Bounded Generics, `TreeMap`, `PriorityQueue`, Streams | Offline | Tests `? extends T`, `? super T`, `TreeMap`, `PriorityQueue`, `skip`/`limit`. | **PASSED** |
| O6 | Scan & Pay Validation, CSV Parse & `StringBuilder` Invoice | Offline | Validates UPI/Card regex, QR box, CSV parser, and invoice output. | **PASSED** |
| O7 | `CheckoutCoordinator` `wait()` / `notifyAll()` | Offline | Verifies guarded producer-consumer signal handoff. | **PASSED** |
| M1 | MySQL Catalog Auto-Seeding & Retrieval | MySQL | Connects via JDBC, auto-seeds if empty, retrieves catalog. | **PASSED** |
| M2 | `PreparedStatement` CRUD | MySQL | Verifies `save`, `findById`, `update`, `existsById`, `deleteById`. | **PASSED** |
| M3 | `updatePrice` Overloads & Validation | MySQL | Persists direct & % price updates; rejects <= 0 price. | **PASSED** |
| M4 | Atomic Checkout & Scan & Pay Persistence | MySQL | Commits order + items + payment ref & deducts stock atomically. | **PASSED** |
| M5 | Persistence Across Restart, Analytics & CSV Export | MySQL | Reloads order in fresh `OrderManager`, checks analytics & CSV export. | **PASSED** |
| M6 | Order Cancellation Stock Restoration | MySQL | Updating status to `CANCELLED` restores product stock in MySQL. | **PASSED** |
| M7 | Checkout Transaction Rollback Consistency | MySQL | Mid-checkout stock failure rolls back all stock & leaves zero orphan orders. | **PASSED** |

---

## 9. Sample Console Output

```text
========================================================================
         WELCOME TO SMART MART - CONSOLE SHOPPING CART SYSTEM          
           Core Java (OOPS CHO & Java CHO Integrated Edition)          
========================================================================
------------------------------------------------------------------------
                            MAIN MENU                                  
------------------------------------------------------------------------
  1. Display Available Products
  2. Add Product to Cart
  3. Remove Product from Cart
  4. Update Product Quantity
  5. View Shopping Cart (2 items)
  6. Manage Product Prices (Admin)
  7. Generate Final Bill (Checkout)
  8. View Order History & Analytics
  9. Exit
------------------------------------------------------------------------
Enter your choice (1-9): 7

========================================================================
                          YOUR SHOPPING CART                            
========================================================================
#    | ID       | Product Name           | Price (₹)  | Qty    | Total (₹)   
------------------------------------------------------------------------
1    | P102     | Wireless Mouse         | ₹850.00    | 2      | ₹1700.00    
2    | P105     | Cotton Casual Shirt    | ₹1200.00   | 1      | ₹1200.00    
------------------------------------------------------------------------
Total Units in Cart          : 3
Cart Subtotal                : ₹2900.00
Estimated Discount           : -₹145.00 (Tiered Slab Discount (0% / 5% / 10%))
Estimated Final Payable      : ₹2755.00
========================================================================
Enter Customer Name: Rahul Verma
Proceed to place this order? (Y/N): Y

--- Initiating Multithreaded Order Processing ---
[pool-1-thread-1] Processing payment & validating items for Order 'ORD-1001'...
[pool-1-thread-2] Background task started: saving order 'ORD-1001' to files...
[Audit-Signer-Thread] Finalizing digital signature and audit token for ORD-1001...
[pool-1-thread-2] Successfully saved order 'ORD-1001' to 'data/orders.txt' and 'data/orders.dat'.
[pool-1-thread-1] Payment of ₹2755.00 successfully verified for customer 'Rahul Verma'.

========================================================================
                      OFFICIAL TAX INVOICE / RECEIPT                   
========================================================================
Order ID   : ORD-1001                  Date: 2026-11-09 22:39:58
Customer   : Rahul Verma               Status: PAID (CONFIRMED)
------------------------------------------------------------------------
ID       | Product Name           | Price (₹)  | Qty    | Total (₹)   
------------------------------------------------------------------------
P102     | Wireless Mouse         | ₹850.00    | 2      | ₹1700.00    
P105     | Cotton Casual Shirt    | ₹1200.00   | 1      | ₹1200.00    
------------------------------------------------------------------------
Subtotal                     : ₹2900.00
Discount (Tiered Slab Discount (0% / 5% / 10%)): -₹145.00
------------------------------------------------------------------------
FINAL PAYABLE AMOUNT         : ₹2755.00
========================================================================
            Thank you for shopping with us! Please visit again.         
========================================================================

[Success] Order confirmed and cart has been cleared!
```

