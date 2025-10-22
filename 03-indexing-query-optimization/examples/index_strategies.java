import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * ============================================
 * Index Strategy Implementation
 * Java examples for index optimization
 * ============================================
 */
public class IndexStrategies {
    
    private static final String DB_URL = "jdbc:postgresql://localhost:5432/mydb";
    private static final String USER = "postgres";
    private static final String PASS = "postgres";
    
    /**
     * 🟢 BASIC: Query with and without index
     */
    static class BasicIndexUsage {
        
        public void demonstrateIndexImpact() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                
                // Query without index
                System.out.println("=== Without Index ===");
                long start = System.currentTimeMillis();
                
                String query = "SELECT * FROM products WHERE price = 500.00";
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery(query)) {
                    
                    int count = 0;
                    while (rs.next()) {
                        count++;
                    }
                    
                    long duration = System.currentTimeMillis() - start;
                    System.out.println("Found " + count + " products in " + duration + "ms");
                }
                
                // Create index
                System.out.println("\n=== Creating Index ===");
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("CREATE INDEX IF NOT EXISTS idx_products_price ON products(price)");
                    stmt.execute("ANALYZE products");
                }
                System.out.println("Index created");
                
                // Query with index
                System.out.println("\n=== With Index ===");
                start = System.currentTimeMillis();
                
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery(query)) {
                    
                    int count = 0;
                    while (rs.next()) {
                        count++;
                    }
                    
                    long duration = System.currentTimeMillis() - start;
                    System.out.println("Found " + count + " products in " + duration + "ms");
                }
            }
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Composite index strategy
     */
    static class CompositeIndexStrategy {
        
        public void demonstrateCompositeIndex() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                
                // Create composite index
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute(
                        "CREATE INDEX IF NOT EXISTS idx_products_category_price " +
                        "ON products(category, price)"
                    );
                    stmt.execute("ANALYZE products");
                }
                
                // Query using both columns (efficient)
                System.out.println("=== Query with both columns ===");
                String sql1 = "SELECT * FROM products WHERE category = ? AND price > ?";
                
                try (PreparedStatement pstmt = conn.prepareStatement(sql1)) {
                    pstmt.setString(1, "Electronics");
                    pstmt.setDouble(2, 500.0);
                    
                    long start = System.currentTimeMillis();
                    ResultSet rs = pstmt.executeQuery();
                    
                    int count = 0;
                    while (rs.next()) {
                        count++;
                    }
                    
                    long duration = System.currentTimeMillis() - start;
                    System.out.println("Found " + count + " products in " + duration + "ms");
                }
                
                // Query using only first column (efficient)
                System.out.println("\n=== Query with first column only ===");
                String sql2 = "SELECT * FROM products WHERE category = ?";
                
                try (PreparedStatement pstmt = conn.prepareStatement(sql2)) {
                    pstmt.setString(1, "Electronics");
                    
                    long start = System.currentTimeMillis();
                    ResultSet rs = pstmt.executeQuery();
                    
                    int count = 0;
                    while (rs.next()) {
                        count++;
                    }
                    
                    long duration = System.currentTimeMillis() - start;
                    System.out.println("Found " + count + " products in " + duration + "ms");
                }
                
                // Query using only second column (inefficient)
                System.out.println("\n=== Query with second column only ===");
                String sql3 = "SELECT * FROM products WHERE price > ?";
                
                try (PreparedStatement pstmt = conn.prepareStatement(sql3)) {
                    pstmt.setDouble(1, 500.0);
                    
                    long start = System.currentTimeMillis();
                    ResultSet rs = pstmt.executeQuery();
                    
                    int count = 0;
                    while (rs.next()) {
                        count++;
                    }
                    
                    long duration = System.currentTimeMillis() - start;
                    System.out.println("Found " + count + " products in " + duration + "ms");
                    System.out.println("Note: This query cannot use the composite index efficiently");
                }
            }
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Covering index optimization
     */
    static class CoveringIndexOptimization {
        
        public void demonstrateCoveringIndex() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                
                // Regular index
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("DROP INDEX IF EXISTS idx_products_category");
                    stmt.execute("CREATE INDEX idx_products_category ON products(category)");
                    stmt.execute("ANALYZE products");
                }
                
                System.out.println("=== With Regular Index ===");
                String query = "SELECT category, name, price FROM products WHERE category = ?";
                
                try (PreparedStatement pstmt = conn.prepareStatement(query)) {
                    pstmt.setString(1, "Electronics");
                    
                    long start = System.currentTimeMillis();
                    ResultSet rs = pstmt.executeQuery();
                    
                    int count = 0;
                    while (rs.next()) {
                        count++;
                    }
                    
                    long duration = System.currentTimeMillis() - start;
                    System.out.println("Found " + count + " products in " + duration + "ms");
                    System.out.println("Note: Requires table lookup for name and price");
                }
                
                // Covering index
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("DROP INDEX IF EXISTS idx_products_category");
                    stmt.execute(
                        "CREATE INDEX idx_products_category_covering " +
                        "ON products(category) INCLUDE (name, price)"
                    );
                    stmt.execute("ANALYZE products");
                }
                
                System.out.println("\n=== With Covering Index ===");
                
                try (PreparedStatement pstmt = conn.prepareStatement(query)) {
                    pstmt.setString(1, "Electronics");
                    
                    long start = System.currentTimeMillis();
                    ResultSet rs = pstmt.executeQuery();
                    
                    int count = 0;
                    while (rs.next()) {
                        count++;
                    }
                    
                    long duration = System.currentTimeMillis() - start;
                    System.out.println("Found " + count + " products in " + duration + "ms");
                    System.out.println("Note: Index-only scan, no table lookup needed");
                }
            }
        }
    }
    
    /**
     * 🔴 ADVANCED: Index monitoring and maintenance
     */
    static class IndexMonitoring {
        
        public void monitorIndexUsage() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                
                System.out.println("=== Index Usage Statistics ===\n");
                
                String query = 
                    "SELECT " +
                    "    schemaname, " +
                    "    tablename, " +
                    "    indexname, " +
                    "    idx_scan AS scans, " +
                    "    idx_tup_read AS tuples_read, " +
                    "    idx_tup_fetch AS tuples_fetched, " +
                    "    pg_size_pretty(pg_relation_size(indexrelid)) AS size " +
                    "FROM pg_stat_user_indexes " +
                    "WHERE schemaname = 'public' " +
                    "ORDER BY idx_scan DESC";
                
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery(query)) {
                    
                    System.out.printf("%-30s %-15s %10s %15s %15s%n",
                        "Index Name", "Table", "Scans", "Tuples Read", "Size");
                    System.out.println("-".repeat(85));
                    
                    while (rs.next()) {
                        System.out.printf("%-30s %-15s %10d %15d %15s%n",
                            rs.getString("indexname"),
                            rs.getString("tablename"),
                            rs.getLong("scans"),
                            rs.getLong("tuples_read"),
                            rs.getString("size")
                        );
                    }
                }
            }
        }
        
        public void findUnusedIndexes() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                
                System.out.println("\n=== Unused Indexes ===\n");
                
                String query = 
                    "SELECT " +
                    "    schemaname, " +
                    "    tablename, " +
                    "    indexname, " +
                    "    pg_size_pretty(pg_relation_size(indexrelid)) AS size " +
                    "FROM pg_stat_user_indexes " +
                    "WHERE idx_scan = 0 " +
                    "  AND indexrelname NOT LIKE '%_pkey' " +
                    "  AND schemaname = 'public' " +
                    "ORDER BY pg_relation_size(indexrelid) DESC";
                
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery(query)) {
                    
                    System.out.printf("%-30s %-15s %15s%n",
                        "Index Name", "Table", "Size");
                    System.out.println("-".repeat(60));
                    
                    int count = 0;
                    while (rs.next()) {
                        System.out.printf("%-30s %-15s %15s%n",
                            rs.getString("indexname"),
                            rs.getString("tablename"),
                            rs.getString("size")
                        );
                        count++;
                    }
                    
                    if (count == 0) {
                        System.out.println("No unused indexes found");
                    } else {
                        System.out.println("\nConsider dropping unused indexes to save space and improve write performance");
                    }
                }
            }
        }
        
        public void checkIndexBloat() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                
                System.out.println("\n=== Index Bloat Analysis ===\n");
                
                String query = 
                    "SELECT " +
                    "    schemaname, " +
                    "    tablename, " +
                    "    indexname, " +
                    "    pg_size_pretty(pg_relation_size(indexrelid)) AS size, " +
                    "    idx_scan AS scans " +
                    "FROM pg_stat_user_indexes " +
                    "WHERE schemaname = 'public' " +
                    "ORDER BY pg_relation_size(indexrelid) DESC " +
                    "LIMIT 10";
                
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery(query)) {
                    
                    System.out.printf("%-30s %-15s %15s %10s%n",
                        "Index Name", "Table", "Size", "Scans");
                    System.out.println("-".repeat(70));
                    
                    while (rs.next()) {
                        System.out.printf("%-30s %-15s %15s %10d%n",
                            rs.getString("indexname"),
                            rs.getString("tablename"),
                            rs.getString("size"),
                            rs.getLong("scans")
                        );
                    }
                    
                    System.out.println("\nNote: Large indexes with low scan counts may be candidates for removal");
                }
            }
        }
    }
    
    /**
     * 🔴 ADVANCED: Query optimization with EXPLAIN
     */
    static class QueryOptimization {
        
        public void analyzeQuery(String query) throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                
                System.out.println("=== Query Analysis ===");
                System.out.println("Query: " + query);
                System.out.println();
                
                // Get execution plan
                String explainQuery = "EXPLAIN (ANALYZE, BUFFERS) " + query;
                
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery(explainQuery)) {
                    
                    while (rs.next()) {
                        System.out.println(rs.getString(1));
                    }
                }
            }
        }
        
        public void compareQueryStrategies() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                
                System.out.println("=== Comparing Query Strategies ===\n");
                
                // Strategy 1: SELECT *
                System.out.println("Strategy 1: SELECT *");
                long start = System.currentTimeMillis();
                
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery(
                         "SELECT * FROM products WHERE category = 'Electronics'")) {
                    
                    int count = 0;
                    while (rs.next()) {
                        count++;
                    }
                    
                    long duration = System.currentTimeMillis() - start;
                    System.out.println("Time: " + duration + "ms, Rows: " + count);
                }
                
                // Strategy 2: SELECT specific columns
                System.out.println("\nStrategy 2: SELECT specific columns");
                start = System.currentTimeMillis();
                
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery(
                         "SELECT name, price FROM products WHERE category = 'Electronics'")) {
                    
                    int count = 0;
                    while (rs.next()) {
                        count++;
                    }
                    
                    long duration = System.currentTimeMillis() - start;
                    System.out.println("Time: " + duration + "ms, Rows: " + count);
                }
                
                // Strategy 3: EXISTS vs COUNT
                System.out.println("\nStrategy 3: EXISTS vs COUNT");
                
                start = System.currentTimeMillis();
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery(
                         "SELECT COUNT(*) > 0 FROM products WHERE category = 'Electronics'")) {
                    rs.next();
                    long duration = System.currentTimeMillis() - start;
                    System.out.println("COUNT(*) > 0: " + duration + "ms");
                }
                
                start = System.currentTimeMillis();
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery(
                         "SELECT EXISTS(SELECT 1 FROM products WHERE category = 'Electronics')")) {
                    rs.next();
                    long duration = System.currentTimeMillis() - start;
                    System.out.println("EXISTS: " + duration + "ms (faster - stops at first match)");
                }
            }
        }
    }
    
    /**
     * 🔴 ADVANCED: Batch operations for index efficiency
     */
    static class BatchOperations {
        
        public void demonstrateBatchInsert() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                
                // Individual inserts
                System.out.println("=== Individual Inserts ===");
                long start = System.currentTimeMillis();
                
                try (PreparedStatement pstmt = conn.prepareStatement(
                        "INSERT INTO products (name, category, price, stock_quantity, supplier_id) " +
                        "VALUES (?, ?, ?, ?, ?)")) {
                    
                    for (int i = 0; i < 1000; i++) {
                        pstmt.setString(1, "Product_" + i);
                        pstmt.setString(2, "Test");
                        pstmt.setDouble(3, 100.0);
                        pstmt.setInt(4, 50);
                        pstmt.setInt(5, 1);
                        pstmt.executeUpdate();
                    }
                }
                
                long duration = System.currentTimeMillis() - start;
                System.out.println("Time: " + duration + "ms");
                
                // Batch inserts
                System.out.println("\n=== Batch Inserts ===");
                start = System.currentTimeMillis();
                
                try (PreparedStatement pstmt = conn.prepareStatement(
                        "INSERT INTO products (name, category, price, stock_quantity, supplier_id) " +
                        "VALUES (?, ?, ?, ?, ?)")) {
                    
                    for (int i = 0; i < 1000; i++) {
                        pstmt.setString(1, "Product_Batch_" + i);
                        pstmt.setString(2, "Test");
                        pstmt.setDouble(3, 100.0);
                        pstmt.setInt(4, 50);
                        pstmt.setInt(5, 1);
                        pstmt.addBatch();
                        
                        if (i % 100 == 0) {
                            pstmt.executeBatch();
                        }
                    }
                    pstmt.executeBatch();
                }
                
                duration = System.currentTimeMillis() - start;
                System.out.println("Time: " + duration + "ms (much faster!)");
            }
        }
    }
    
    /**
     * Main method to run all examples
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Index Strategy Examples               ║");
        System.out.println("╚════════════════════════════════════════╝\n");
        
        try {
            // Basic index usage
            BasicIndexUsage basic = new BasicIndexUsage();
            basic.demonstrateIndexImpact();
            
            System.out.println("\n" + "=".repeat(50) + "\n");
            
            // Composite index
            CompositeIndexStrategy composite = new CompositeIndexStrategy();
            composite.demonstrateCompositeIndex();
            
            System.out.println("\n" + "=".repeat(50) + "\n");
            
            // Covering index
            CoveringIndexOptimization covering = new CoveringIndexOptimization();
            covering.demonstrateCoveringIndex();
            
            System.out.println("\n" + "=".repeat(50) + "\n");
            
            // Index monitoring
            IndexMonitoring monitoring = new IndexMonitoring();
            monitoring.monitorIndexUsage();
            monitoring.findUnusedIndexes();
            monitoring.checkIndexBloat();
            
            System.out.println("\n" + "=".repeat(50) + "\n");
            
            // Query optimization
            QueryOptimization optimization = new QueryOptimization();
            optimization.compareQueryStrategies();
            
            System.out.println("\n✅ All index strategy examples completed!");
            
        } catch (SQLException e) {
            System.err.println("❌ Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
