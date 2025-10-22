import java.sql.*;
import java.util.*;

/**
 * Shard Router Implementation
 * Routes queries to appropriate shards
 */
public class ShardRouter {
    
    /**
     * Shard configuration
     */
    static class ShardConfig {
        String name;
        String url;
        int minId;
        int maxId;
        
        ShardConfig(String name, String url, int minId, int maxId) {
            this.name = name;
            this.url = url;
            this.minId = minId;
            this.maxId = maxId;
        }
        
        boolean contains(int id) {
            return id >= minId && id <= maxId;
        }
    }
    
    /**
     * 🟢 BASIC: Range-based shard router
     */
    static class RangeShardRouter {
        private List<ShardConfig> shards = new ArrayList<>();
        private static final String USER = "postgres";
        private static final String PASS = "postgres";
        
        public void addShard(ShardConfig shard) {
            shards.add(shard);
            System.out.println("Added shard: " + shard.name + 
                " (range: " + shard.minId + "-" + shard.maxId + ")");
        }
        
        public ShardConfig getShard(int userId) {
            for (ShardConfig shard : shards) {
                if (shard.contains(userId)) {
                    return shard;
                }
            }
            throw new IllegalArgumentException("No shard found for user_id: " + userId);
        }
        
        public Connection getConnection(int userId) throws SQLException {
            ShardConfig shard = getShard(userId);
            return DriverManager.getConnection(shard.url, USER, PASS);
        }
        
        public void insertUser(int userId, String name, String email) throws SQLException {
            ShardConfig shard = getShard(userId);
            System.out.println("Routing INSERT to " + shard.name);
            
            try (Connection conn = getConnection(userId)) {
                PreparedStatement pstmt = conn.prepareStatement(
                    "INSERT INTO users (user_id, name, email) VALUES (?, ?, ?)"
                );
                pstmt.setInt(1, userId);
                pstmt.setString(2, name);
                pstmt.setString(3, email);
                pstmt.executeUpdate();
            }
        }
        
        public Map<String, Object> getUser(int userId) throws SQLException {
            ShardConfig shard = getShard(userId);
            System.out.println("Routing SELECT to " + shard.name);
            
            try (Connection conn = getConnection(userId)) {
                PreparedStatement pstmt = conn.prepareStatement(
                    "SELECT user_id, name, email FROM users WHERE user_id = ?"
                );
                pstmt.setInt(1, userId);
                ResultSet rs = pstmt.executeQuery();
                
                if (rs.next()) {
                    Map<String, Object> user = new HashMap<>();
                    user.put("user_id", rs.getInt("user_id"));
                    user.put("name", rs.getString("name"));
                    user.put("email", rs.getString("email"));
                    return user;
                }
            }
            return null;
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Hash-based shard router
     */
    static class HashShardRouter {
        private List<ShardConfig> shards = new ArrayList<>();
        private static final String USER = "postgres";
        private static final String PASS = "postgres";
        
        public void addShard(ShardConfig shard) {
            shards.add(shard);
        }
        
        public ShardConfig getShard(int userId) {
            int shardIndex = Math.abs(userId % shards.size());
            return shards.get(shardIndex);
        }
        
        public List<Map<String, Object>> queryAllShards(String query) throws SQLException {
            List<Map<String, Object>> results = new ArrayList<>();
            
            System.out.println("Broadcasting query to all shards...");
            
            for (ShardConfig shard : shards) {
                System.out.println("  Querying " + shard.name);
                
                try (Connection conn = DriverManager.getConnection(shard.url, USER, PASS)) {
                    Statement stmt = conn.createStatement();
                    ResultSet rs = stmt.executeQuery(query);
                    
                    while (rs.next()) {
                        Map<String, Object> row = new HashMap<>();
                        ResultSetMetaData meta = rs.getMetaData();
                        for (int i = 1; i <= meta.getColumnCount(); i++) {
                            row.put(meta.getColumnName(i), rs.getObject(i));
                        }
                        results.add(row);
                    }
                }
            }
            
            System.out.println("Total results: " + results.size());
            return results;
        }
        
        public int aggregateCount() throws SQLException {
            int total = 0;
            
            for (ShardConfig shard : shards) {
                try (Connection conn = DriverManager.getConnection(shard.url, USER, PASS)) {
                    Statement stmt = conn.createStatement();
                    ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM users");
                    
                    if (rs.next()) {
                        int count = rs.getInt(1);
                        System.out.println(shard.name + ": " + count + " users");
                        total += count;
                    }
                }
            }
            
            return total;
        }
    }
    
    /**
     * 🔴 ADVANCED: Smart shard router with caching
     */
    static class SmartShardRouter {
        private List<ShardConfig> shards = new ArrayList<>();
        private Map<Integer, ShardConfig> shardCache = new HashMap<>();
        private static final String USER = "postgres";
        private static final String PASS = "postgres";
        
        public void addShard(ShardConfig shard) {
            shards.add(shard);
        }
        
        public ShardConfig getShard(int userId) {
            // Check cache first
            if (shardCache.containsKey(userId)) {
                return shardCache.get(userId);
            }
            
            // Calculate shard
            int shardIndex = Math.abs(userId % shards.size());
            ShardConfig shard = shards.get(shardIndex);
            
            // Cache result
            shardCache.put(userId, shard);
            
            return shard;
        }
        
        public void executeWithRetry(int userId, String sql, int maxRetries) {
            int attempts = 0;
            
            while (attempts < maxRetries) {
                try {
                    ShardConfig shard = getShard(userId);
                    
                    try (Connection conn = DriverManager.getConnection(shard.url, USER, PASS)) {
                        Statement stmt = conn.createStatement();
                        stmt.execute(sql);
                        System.out.println("✅ Query executed on " + shard.name);
                        return;
                    }
                    
                } catch (SQLException e) {
                    attempts++;
                    System.err.println("❌ Attempt " + attempts + " failed: " + e.getMessage());
                    
                    if (attempts >= maxRetries) {
                        System.err.println("Max retries reached");
                        throw new RuntimeException(e);
                    }
                    
                    try {
                        Thread.sleep(1000 * attempts); // Exponential backoff
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }
        
        public List<Map<String, Object>> parallelQuery(String query) throws Exception {
            List<Map<String, Object>> results = new ArrayList<>();
            List<Thread> threads = new ArrayList<>();
            List<Exception> exceptions = new ArrayList<>();
            
            for (ShardConfig shard : shards) {
                Thread thread = new Thread(() -> {
                    try (Connection conn = DriverManager.getConnection(shard.url, USER, PASS)) {
                        Statement stmt = conn.createStatement();
                        ResultSet rs = stmt.executeQuery(query);
                        
                        synchronized (results) {
                            while (rs.next()) {
                                Map<String, Object> row = new HashMap<>();
                                ResultSetMetaData meta = rs.getMetaData();
                                for (int i = 1; i <= meta.getColumnCount(); i++) {
                                    row.put(meta.getColumnName(i), rs.getObject(i));
                                }
                                results.add(row);
                            }
                        }
                    } catch (SQLException e) {
                        synchronized (exceptions) {
                            exceptions.add(e);
                        }
                    }
                });
                
                threads.add(thread);
                thread.start();
            }
            
            // Wait for all threads
            for (Thread thread : threads) {
                thread.join();
            }
            
            if (!exceptions.isEmpty()) {
                throw exceptions.get(0);
            }
            
            return results;
        }
    }
    
    /**
     * 🔴 ADVANCED: Cross-shard join handler
     */
    static class CrossShardJoinHandler {
        private HashShardRouter router;
        
        public CrossShardJoinHandler(HashShardRouter router) {
            this.router = router;
        }
        
        public List<Map<String, Object>> joinUsersAndOrders() throws SQLException {
            System.out.println("\n=== Cross-Shard Join ===");
            
            // Step 1: Get all users from all shards
            List<Map<String, Object>> users = router.queryAllShards(
                "SELECT user_id, name, email FROM users"
            );
            
            // Step 2: Get all orders from all shards
            List<Map<String, Object>> orders = router.queryAllShards(
                "SELECT order_id, user_id, total_amount FROM orders"
            );
            
            // Step 3: Join in application
            List<Map<String, Object>> results = new ArrayList<>();
            
            for (Map<String, Object> user : users) {
                int userId = (Integer) user.get("user_id");
                
                for (Map<String, Object> order : orders) {
                    int orderUserId = (Integer) order.get("user_id");
                    
                    if (userId == orderUserId) {
                        Map<String, Object> joined = new HashMap<>();
                        joined.putAll(user);
                        joined.putAll(order);
                        results.add(joined);
                    }
                }
            }
            
            System.out.println("Joined " + results.size() + " records");
            return results;
        }
    }
    
    /**
     * Shard monitoring
     */
    static class ShardMonitor {
        
        public void monitorShards(List<ShardConfig> shards) {
            System.out.println("\n=== Shard Health Monitor ===");
            
            for (ShardConfig shard : shards) {
                try (Connection conn = DriverManager.getConnection(shard.url, "postgres", "postgres")) {
                    Statement stmt = conn.createStatement();
                    
                    // Check connection
                    ResultSet rs = stmt.executeQuery("SELECT 1");
                    boolean healthy = rs.next();
                    
                    // Get stats
                    rs = stmt.executeQuery(
                        "SELECT COUNT(*) as count, " +
                        "pg_size_pretty(pg_database_size(current_database())) as size " +
                        "FROM users"
                    );
                    
                    if (rs.next()) {
                        System.out.println(shard.name + ":");
                        System.out.println("  Status: " + (healthy ? "✅ Healthy" : "❌ Down"));
                        System.out.println("  Records: " + rs.getInt("count"));
                        System.out.println("  Size: " + rs.getString("size"));
                    }
                    
                } catch (SQLException e) {
                    System.out.println(shard.name + ": ❌ Unhealthy - " + e.getMessage());
                }
            }
        }
    }
    
    /**
     * Main demonstration
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Shard Router Examples                 ║");
        System.out.println("╚════════════════════════════════════════╝\n");
        
        try {
            // Setup shards
            System.out.println("=== Range-Based Routing ===");
            RangeShardRouter rangeRouter = new RangeShardRouter();
            rangeRouter.addShard(new ShardConfig("Shard1", "jdbc:postgresql://localhost:5432/shard1", 1, 1000000));
            rangeRouter.addShard(new ShardConfig("Shard2", "jdbc:postgresql://localhost:5432/shard2", 1000001, 2000000));
            rangeRouter.addShard(new ShardConfig("Shard3", "jdbc:postgresql://localhost:5432/shard3", 2000001, 3000000));
            
            // Route queries
            System.out.println("\nRouting examples:");
            System.out.println("user_id 500000 -> " + rangeRouter.getShard(500000).name);
            System.out.println("user_id 1500000 -> " + rangeRouter.getShard(1500000).name);
            System.out.println("user_id 2500000 -> " + rangeRouter.getShard(2500000).name);
            
            // Hash-based routing
            System.out.println("\n\n=== Hash-Based Routing ===");
            HashShardRouter hashRouter = new HashShardRouter();
            hashRouter.addShard(new ShardConfig("Shard1", "jdbc:postgresql://localhost:5432/shard1", 0, 0));
            hashRouter.addShard(new ShardConfig("Shard2", "jdbc:postgresql://localhost:5432/shard2", 0, 0));
            hashRouter.addShard(new ShardConfig("Shard3", "jdbc:postgresql://localhost:5432/shard3", 0, 0));
            
            System.out.println("\nHash distribution:");
            for (int i = 1; i <= 10; i++) {
                System.out.println("user_id " + i + " -> " + hashRouter.getShard(i).name);
            }
            
            System.out.println("\n✅ Shard router examples completed!");
            
        } catch (Exception e) {
            System.err.println("❌ Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
