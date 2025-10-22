import redis.clients.jedis.*;
import java.util.*;

/**
 * Redis Caching Implementation
 * Comprehensive caching patterns
 */
public class RedisCaching {
    
    private static final String REDIS_HOST = "localhost";
    private static final int REDIS_PORT = 6379;
    
    /**
     * 🟢 BASIC: Cache-aside pattern
     */
    static class CacheAsidePattern {
        private final Jedis jedis;
        
        public CacheAsidePattern() {
            this.jedis = new Jedis(REDIS_HOST, REDIS_PORT);
        }
        
        public String getUser(int userId) {
            String cacheKey = "user:" + userId;
            
            // Check cache first
            String cachedData = jedis.get(cacheKey);
            
            if (cachedData != null) {
                System.out.println("✅ Cache HIT for " + cacheKey);
                return cachedData;
            }
            
            // Cache miss - query database
            System.out.println("❌ Cache MISS for " + cacheKey);
            String userData = queryDatabase(userId);
            
            // Store in cache with TTL
            jedis.setex(cacheKey, 300, userData); // 5 minutes TTL
            
            return userData;
        }
        
        public void updateUser(int userId, String newData) {
            // Update database
            updateDatabase(userId, newData);
            
            // Invalidate cache
            String cacheKey = "user:" + userId;
            jedis.del(cacheKey);
            System.out.println("🗑️ Invalidated cache for " + cacheKey);
        }
        
        private String queryDatabase(int userId) {
            // Simulate database query
            return "{\"id\":" + userId + ",\"name\":\"User" + userId + "\"}";
        }
        
        private void updateDatabase(int userId, String data) {
            // Simulate database update
            System.out.println("💾 Updated database for user " + userId);
        }
        
        public void close() {
            jedis.close();
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Write-through caching
     */
    static class WriteThroughCache {
        private final Jedis jedis;
        
        public WriteThroughCache() {
            this.jedis = new Jedis(REDIS_HOST, REDIS_PORT);
        }
        
        public void setUser(int userId, String userData) {
            String cacheKey = "user:" + userId;
            
            // Write to cache
            jedis.setex(cacheKey, 300, userData);
            System.out.println("📝 Written to cache: " + cacheKey);
            
            // Write to database
            writeToDatabase(userId, userData);
            System.out.println("💾 Written to database: user " + userId);
        }
        
        private void writeToDatabase(int userId, String data) {
            // Simulate database write
        }
        
        public void close() {
            jedis.close();
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Cache stampede prevention
     */
    static class StampedePreventionCache {
        private final Jedis jedis;
        private static final int LOCK_TIMEOUT = 10; // seconds
        
        public StampedePreventionCache() {
            this.jedis = new Jedis(REDIS_HOST, REDIS_PORT);
        }
        
        public String getWithLock(String key) {
            // Try to get from cache
            String cachedValue = jedis.get(key);
            if (cachedValue != null) {
                System.out.println("✅ Cache HIT: " + key);
                return cachedValue;
            }
            
            // Cache miss - acquire lock
            String lockKey = "lock:" + key;
            String lockValue = UUID.randomUUID().toString();
            
            // Try to acquire lock with NX (only set if not exists) and EX (expiry)
            String lockResult = jedis.set(lockKey, lockValue, 
                SetParams.setParams().nx().ex(LOCK_TIMEOUT));
            
            if ("OK".equals(lockResult)) {
                // Got the lock - fetch data
                System.out.println("🔒 Acquired lock for " + key);
                
                try {
                    // Double-check cache
                    cachedValue = jedis.get(key);
                    if (cachedValue != null) {
                        return cachedValue;
                    }
                    
                    // Fetch from database
                    String value = fetchFromDatabase(key);
                    
                    // Store in cache
                    jedis.setex(key, 300, value);
                    System.out.println("💾 Cached value for " + key);
                    
                    return value;
                    
                } finally {
                    // Release lock
                    releaseLock(lockKey, lockValue);
                }
            } else {
                // Couldn't get lock - wait and retry
                System.out.println("⏳ Waiting for lock on " + key);
                
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                
                // Retry getting from cache
                cachedValue = jedis.get(key);
                if (cachedValue != null) {
                    return cachedValue;
                }
                
                // If still not cached, fetch directly
                return fetchFromDatabase(key);
            }
        }
        
        private void releaseLock(String lockKey, String lockValue) {
            // Only release if we own the lock
            String script = 
                "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                "    return redis.call('del', KEYS[1]) " +
                "else " +
                "    return 0 " +
                "end";
            
            jedis.eval(script, Collections.singletonList(lockKey), 
                Collections.singletonList(lockValue));
            
            System.out.println("🔓 Released lock for " + lockKey);
        }
        
        private String fetchFromDatabase(String key) {
            // Simulate slow database query
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return "value_for_" + key;
        }
        
        public void close() {
            jedis.close();
        }
    }
    
    /**
     * 🔴 ADVANCED: Multi-level caching
     */
    static class MultiLevelCache {
        private final Map<String, String> l1Cache; // Local cache
        private final Jedis jedis; // Redis (L2)
        private static final int L1_MAX_SIZE = 100;
        
        public MultiLevelCache() {
            this.l1Cache = new LinkedHashMap<String, String>(L1_MAX_SIZE, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                    return size() > L1_MAX_SIZE;
                }
            };
            this.jedis = new Jedis(REDIS_HOST, REDIS_PORT);
        }
        
        public String get(String key) {
            // L1 cache check
            String value = l1Cache.get(key);
            if (value != null) {
                System.out.println("✅ L1 Cache HIT: " + key);
                return value;
            }
            
            // L2 cache check (Redis)
            value = jedis.get(key);
            if (value != null) {
                System.out.println("✅ L2 Cache HIT: " + key);
                // Promote to L1
                l1Cache.put(key, value);
                return value;
            }
            
            // Cache miss - fetch from database
            System.out.println("❌ Cache MISS: " + key);
            value = fetchFromDatabase(key);
            
            // Store in both levels
            jedis.setex(key, 300, value);
            l1Cache.put(key, value);
            
            return value;
        }
        
        public void invalidate(String key) {
            l1Cache.remove(key);
            jedis.del(key);
            System.out.println("🗑️ Invalidated " + key + " from all levels");
        }
        
        private String fetchFromDatabase(String key) {
            return "db_value_" + key;
        }
        
        public void close() {
            jedis.close();
        }
    }
    
    /**
     * 🔴 ADVANCED: Cache warming
     */
    static class CacheWarmer {
        private final Jedis jedis;
        
        public CacheWarmer() {
            this.jedis = new Jedis(REDIS_HOST, REDIS_PORT);
        }
        
        public void warmCache(List<String> hotKeys) {
            System.out.println("\n=== Cache Warming ===");
            System.out.println("Warming " + hotKeys.size() + " hot keys...");
            
            int warmed = 0;
            for (String key : hotKeys) {
                String value = fetchFromDatabase(key);
                jedis.setex(key, 3600, value); // 1 hour TTL
                warmed++;
                
                if (warmed % 100 == 0) {
                    System.out.println("Progress: " + warmed + "/" + hotKeys.size());
                }
            }
            
            System.out.println("✅ Cache warming completed: " + warmed + " keys");
        }
        
        private String fetchFromDatabase(String key) {
            return "value_" + key;
        }
        
        public void close() {
            jedis.close();
        }
    }
    
    /**
     * 🔴 ADVANCED: Cache statistics
     */
    static class CacheStatistics {
        private final Jedis jedis;
        private long hits = 0;
        private long misses = 0;
        
        public CacheStatistics() {
            this.jedis = new Jedis(REDIS_HOST, REDIS_PORT);
        }
        
        public String get(String key) {
            String value = jedis.get(key);
            
            if (value != null) {
                hits++;
            } else {
                misses++;
            }
            
            return value;
        }
        
        public void printStatistics() {
            long total = hits + misses;
            double hitRatio = total > 0 ? (hits * 100.0) / total : 0;
            
            System.out.println("\n=== Cache Statistics ===");
            System.out.println("Total requests: " + total);
            System.out.println("Hits: " + hits);
            System.out.println("Misses: " + misses);
            System.out.printf("Hit ratio: %.2f%%%n", hitRatio);
            
            if (hitRatio > 90) {
                System.out.println("Status: ✅ Excellent");
            } else if (hitRatio > 80) {
                System.out.println("Status: ✅ Good");
            } else if (hitRatio > 70) {
                System.out.println("Status: ⚠️ Fair - Consider optimization");
            } else {
                System.out.println("Status: ❌ Poor - Review cache strategy");
            }
        }
        
        public void close() {
            jedis.close();
        }
    }
    
    /**
     * Main demonstration
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Redis Caching Examples                ║");
        System.out.println("╚════════════════════════════════════════╝\n");
        
        // Cache-aside pattern
        System.out.println("=== Cache-Aside Pattern ===");
        CacheAsidePattern cacheAside = new CacheAsidePattern();
        cacheAside.getUser(1); // Miss
        cacheAside.getUser(1); // Hit
        cacheAside.updateUser(1, "new data");
        cacheAside.getUser(1); // Miss after invalidation
        cacheAside.close();
        
        // Stampede prevention
        System.out.println("\n=== Stampede Prevention ===");
        StampedePreventionCache stampede = new StampedePreventionCache();
        stampede.getWithLock("popular_key");
        stampede.close();
        
        // Multi-level cache
        System.out.println("\n=== Multi-Level Cache ===");
        MultiLevelCache multiLevel = new MultiLevelCache();
        multiLevel.get("key1"); // Miss both levels
        multiLevel.get("key1"); // L1 hit
        multiLevel.close();
        
        // Cache warming
        System.out.println("\n=== Cache Warming ===");
        CacheWarmer warmer = new CacheWarmer();
        List<String> hotKeys = new ArrayList<>();
        for (int i = 1; i <= 500; i++) {
            hotKeys.add("hot_key_" + i);
        }
        warmer.warmCache(hotKeys);
        warmer.close();
        
        // Statistics
        System.out.println("\n=== Cache Statistics ===");
        CacheStatistics stats = new CacheStatistics();
        for (int i = 0; i < 100; i++) {
            stats.get("key_" + (i % 10)); // 10 unique keys, 100 requests
        }
        stats.printStatistics();
        stats.close();
        
        System.out.println("\n✅ All Redis caching examples completed!");
    }
}
