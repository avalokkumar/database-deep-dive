import redis.clients.jedis.*;
import java.sql.*;

/**
 * Cache-Aside Pattern Implementation
 * Read-through and write-through caching
 */
public class CacheAside {
    
    private static final String REDIS_HOST = "localhost";
    private static final String DB_URL = "jdbc:postgresql://localhost:5432/mydb";
    private static final String USER = "postgres";
    private static final String PASS = "postgres";
    
    private final Jedis jedis;
    
    public CacheAside() {
        this.jedis = new Jedis(REDIS_HOST, 6379);
    }
    
    /**
     * Read operation with cache-aside
     */
    public String getUser(int userId) throws SQLException {
        String cacheKey = "user:" + userId;
        
        // Step 1: Check cache
        String cachedData = jedis.get(cacheKey);
        if (cachedData != null) {
            System.out.println("✅ Cache HIT: " + cacheKey);
            return cachedData;
        }
        
        // Step 2: Cache miss - query database
        System.out.println("❌ Cache MISS: " + cacheKey);
        
        try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
            PreparedStatement pstmt = conn.prepareStatement(
                "SELECT user_id, name, email FROM users WHERE user_id = ?"
            );
            pstmt.setInt(1, userId);
            ResultSet rs = pstmt.executeQuery();
            
            if (rs.next()) {
                String userData = String.format(
                    "{\"id\":%d,\"name\":\"%s\",\"email\":\"%s\"}",
                    rs.getInt("user_id"),
                    rs.getString("name"),
                    rs.getString("email")
                );
                
                // Step 3: Store in cache
                jedis.setex(cacheKey, 300, userData); // 5 min TTL
                System.out.println("💾 Cached: " + cacheKey);
                
                return userData;
            }
        }
        
        return null;
    }
    
    /**
     * Write operation with cache invalidation
     */
    public void updateUser(int userId, String name, String email) throws SQLException {
        String cacheKey = "user:" + userId;
        
        // Step 1: Update database
        try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
            PreparedStatement pstmt = conn.prepareStatement(
                "UPDATE users SET name = ?, email = ? WHERE user_id = ?"
            );
            pstmt.setString(1, name);
            pstmt.setString(2, email);
            pstmt.setInt(3, userId);
            pstmt.executeUpdate();
            
            System.out.println("💾 Updated database: user " + userId);
        }
        
        // Step 2: Invalidate cache
        jedis.del(cacheKey);
        System.out.println("🗑️ Invalidated cache: " + cacheKey);
    }
    
    /**
     * Batch read with cache
     */
    public Map<Integer, String> getUsersBatch(List<Integer> userIds) throws SQLException {
        Map<Integer, String> results = new HashMap<>();
        List<Integer> cacheMisses = new ArrayList<>();
        
        // Check cache for all IDs
        for (int userId : userIds) {
            String cacheKey = "user:" + userId;
            String cachedData = jedis.get(cacheKey);
            
            if (cachedData != null) {
                results.put(userId, cachedData);
            } else {
                cacheMisses.add(userId);
            }
        }
        
        System.out.println("Cache hits: " + results.size() + ", misses: " + cacheMisses.size());
        
        // Fetch cache misses from database
        if (!cacheMisses.isEmpty()) {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                String placeholders = String.join(",", Collections.nCopies(cacheMisses.size(), "?"));
                PreparedStatement pstmt = conn.prepareStatement(
                    "SELECT user_id, name, email FROM users WHERE user_id IN (" + placeholders + ")"
                );
                
                for (int i = 0; i < cacheMisses.size(); i++) {
                    pstmt.setInt(i + 1, cacheMisses.get(i));
                }
                
                ResultSet rs = pstmt.executeQuery();
                
                while (rs.next()) {
                    int userId = rs.getInt("user_id");
                    String userData = String.format(
                        "{\"id\":%d,\"name\":\"%s\",\"email\":\"%s\"}",
                        userId,
                        rs.getString("name"),
                        rs.getString("email")
                    );
                    
                    results.put(userId, userData);
                    
                    // Cache the result
                    jedis.setex("user:" + userId, 300, userData);
                }
            }
        }
        
        return results;
    }
    
    public void close() {
        jedis.close();
    }
    
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Cache-Aside Pattern Example          ║");
        System.out.println("╚════════════════════════════════════════╝\n");
        
        CacheAside cache = new CacheAside();
        
        try {
            // Read operations
            System.out.println("=== Read Operations ===");
            cache.getUser(1); // Cache miss
            cache.getUser(1); // Cache hit
            cache.getUser(2); // Cache miss
            
            // Write operation
            System.out.println("\n=== Write Operation ===");
            cache.updateUser(1, "Alice Updated", "alice.new@example.com");
            
            // Read after write
            System.out.println("\n=== Read After Write ===");
            cache.getUser(1); // Cache miss (invalidated)
            
            System.out.println("\n✅ Cache-aside pattern completed!");
            
        } catch (SQLException e) {
            System.err.println("❌ Error: " + e.getMessage());
        } finally {
            cache.close();
        }
    }
}
