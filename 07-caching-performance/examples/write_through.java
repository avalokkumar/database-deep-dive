import redis.clients.jedis.*;
import java.sql.*;

/**
 * Write-Through Cache Pattern
 * Writes go to cache and database simultaneously
 */
public class WriteThrough {
    
    private static final String REDIS_HOST = "localhost";
    private static final String DB_URL = "jdbc:postgresql://localhost:5432/mydb";
    private static final String USER = "postgres";
    private static final String PASS = "postgres";
    
    private final Jedis jedis;
    
    public WriteThrough() {
        this.jedis = new Jedis(REDIS_HOST, 6379);
    }
    
    /**
     * Write-through: Write to cache and database
     */
    public void setUser(int userId, String name, String email) throws SQLException {
        String cacheKey = "user:" + userId;
        String userData = String.format("{\"id\":%d,\"name\":\"%s\",\"email\":\"%s\"}", 
            userId, name, email);
        
        try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
            conn.setAutoCommit(false);
            
            try {
                // Step 1: Write to database
                PreparedStatement pstmt = conn.prepareStatement(
                    "INSERT INTO users (user_id, name, email) VALUES (?, ?, ?) " +
                    "ON CONFLICT (user_id) DO UPDATE SET name = ?, email = ?"
                );
                pstmt.setInt(1, userId);
                pstmt.setString(2, name);
                pstmt.setString(3, email);
                pstmt.setString(4, name);
                pstmt.setString(5, email);
                pstmt.executeUpdate();
                
                System.out.println("💾 Written to database: user " + userId);
                
                // Step 2: Write to cache
                jedis.setex(cacheKey, 300, userData);
                System.out.println("📝 Written to cache: " + cacheKey);
                
                // Commit transaction
                conn.commit();
                System.out.println("✅ Write-through completed");
                
            } catch (Exception e) {
                conn.rollback();
                throw e;
            }
        }
    }
    
    /**
     * Read operation (cache-first)
     */
    public String getUser(int userId) throws SQLException {
        String cacheKey = "user:" + userId;
        
        // Check cache first
        String cachedData = jedis.get(cacheKey);
        if (cachedData != null) {
            System.out.println("✅ Cache HIT: " + cacheKey);
            return cachedData;
        }
        
        // Cache miss - read from database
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
                
                // Populate cache
                jedis.setex(cacheKey, 300, userData);
                
                return userData;
            }
        }
        
        return null;
    }
    
    public void close() {
        jedis.close();
    }
    
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Write-Through Cache Example           ║");
        System.out.println("╚════════════════════════════════════════╝\n");
        
        WriteThrough cache = new WriteThrough();
        
        try {
            // Write operations
            System.out.println("=== Write Operations ===");
            cache.setUser(100, "Alice", "alice@example.com");
            cache.setUser(101, "Bob", "bob@example.com");
            
            // Read operations
            System.out.println("\n=== Read Operations ===");
            cache.getUser(100); // Cache hit
            cache.getUser(101); // Cache hit
            cache.getUser(102); // Cache miss
            
            System.out.println("\n✅ Write-through pattern completed!");
            
        } catch (SQLException e) {
            System.err.println("❌ Error: " + e.getMessage());
        } finally {
            cache.close();
        }
    }
}
