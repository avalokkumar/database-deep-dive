import redis.clients.jedis.*;
import java.util.*;

/**
 * Cache Invalidation Strategies
 * TTL, event-based, and version-based invalidation
 */
public class CacheInvalidation {
    
    private static final String REDIS_HOST = "localhost";
    
    /**
     * 🟢 BASIC: TTL-based invalidation
     */
    static class TTLInvalidation {
        private final Jedis jedis;
        
        public TTLInvalidation() {
            this.jedis = new Jedis(REDIS_HOST, 6379);
        }
        
        public void setWithTTL(String key, String value, int ttlSeconds) {
            jedis.setex(key, ttlSeconds, value);
            System.out.println("✅ Set " + key + " with TTL=" + ttlSeconds + "s");
        }
        
        public long getTTL(String key) {
            return jedis.ttl(key);
        }
        
        public void demonstrateTTL() throws InterruptedException {
            System.out.println("\n=== TTL-Based Invalidation ===");
            
            setWithTTL("temp_key", "temp_value", 5);
            
            for (int i = 0; i < 6; i++) {
                Thread.sleep(1000);
                String value = jedis.get("temp_key");
                long ttl = getTTL("temp_key");
                
                if (value != null) {
                    System.out.println("After " + (i+1) + "s: value exists, TTL=" + ttl + "s");
                } else {
                    System.out.println("After " + (i+1) + "s: ❌ value expired");
                    break;
                }
            }
        }
        
        public void close() {
            jedis.close();
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Event-based invalidation with Pub/Sub
     */
    static class EventBasedInvalidation {
        private final Jedis publisher;
        private final Jedis subscriber;
        private final Map<String, String> localCache;
        
        public EventBasedInvalidation() {
            this.publisher = new Jedis(REDIS_HOST, 6379);
            this.subscriber = new Jedis(REDIS_HOST, 6379);
            this.localCache = new HashMap<>();
        }
        
        public void startSubscriber() {
            Thread subscriberThread = new Thread(() -> {
                subscriber.subscribe(new JedisPubSub() {
                    @Override
                    public void onMessage(String channel, String message) {
                        System.out.println("📢 Received invalidation: " + message);
                        localCache.remove(message);
                        System.out.println("🗑️ Invalidated local cache: " + message);
                    }
                }, "cache:invalidate");
            });
            
            subscriberThread.setDaemon(true);
            subscriberThread.start();
            
            System.out.println("👂 Subscriber started");
        }
        
        public void updateAndInvalidate(String key, String value) {
            // Update cache
            localCache.put(key, value);
            System.out.println("💾 Updated cache: " + key);
            
            // Publish invalidation event
            publisher.publish("cache:invalidate", key);
            System.out.println("📤 Published invalidation event for: " + key);
        }
        
        public void close() {
            publisher.close();
            subscriber.close();
        }
    }
    
    /**
     * 🔴 ADVANCED: Version-based invalidation
     */
    static class VersionBasedInvalidation {
        private final Jedis jedis;
        private final Map<String, Integer> versions;
        
        public VersionBasedInvalidation() {
            this.jedis = new Jedis(REDIS_HOST, 6379);
            this.versions = new HashMap<>();
        }
        
        public void set(String key, String value) {
            int version = versions.getOrDefault(key, 0) + 1;
            versions.put(key, version);
            
            String versionedKey = key + ":v" + version;
            jedis.setex(versionedKey, 300, value);
            
            // Store current version
            jedis.set(key + ":version", String.valueOf(version));
            
            System.out.println("✅ Set " + versionedKey);
        }
        
        public String get(String key) {
            // Get current version
            String versionStr = jedis.get(key + ":version");
            if (versionStr == null) {
                return null;
            }
            
            int version = Integer.parseInt(versionStr);
            String versionedKey = key + ":v" + version;
            
            String value = jedis.get(versionedKey);
            if (value != null) {
                System.out.println("✅ Retrieved " + versionedKey);
            }
            
            return value;
        }
        
        public void demonstrateVersioning() {
            System.out.println("\n=== Version-Based Invalidation ===");
            
            set("user:1", "Alice v1");
            System.out.println("Read: " + get("user:1"));
            
            set("user:1", "Alice v2");
            System.out.println("Read: " + get("user:1"));
            
            set("user:1", "Alice v3");
            System.out.println("Read: " + get("user:1"));
            
            System.out.println("\nNote: Old versions still exist but are not accessed");
        }
        
        public void close() {
            jedis.close();
        }
    }
    
    /**
     * 🔴 ADVANCED: Pattern-based invalidation
     */
    static class PatternBasedInvalidation {
        private final Jedis jedis;
        
        public PatternBasedInvalidation() {
            this.jedis = new Jedis(REDIS_HOST, 6379);
        }
        
        public void invalidatePattern(String pattern) {
            Set<String> keys = jedis.keys(pattern);
            
            if (!keys.isEmpty()) {
                jedis.del(keys.toArray(new String[0]));
                System.out.println("🗑️ Invalidated " + keys.size() + " keys matching: " + pattern);
            } else {
                System.out.println("No keys found matching: " + pattern);
            }
        }
        
        public void demonstratePatternInvalidation() {
            System.out.println("\n=== Pattern-Based Invalidation ===");
            
            // Set multiple keys
            jedis.set("user:1:profile", "data1");
            jedis.set("user:1:settings", "data2");
            jedis.set("user:1:preferences", "data3");
            jedis.set("user:2:profile", "data4");
            
            System.out.println("Created 4 cache entries");
            
            // Invalidate all user:1 keys
            invalidatePattern("user:1:*");
            
            // Verify
            System.out.println("\nVerification:");
            System.out.println("user:1:profile exists: " + jedis.exists("user:1:profile"));
            System.out.println("user:2:profile exists: " + jedis.exists("user:2:profile"));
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
        System.out.println("║  Cache Invalidation Examples           ║");
        System.out.println("╚════════════════════════════════════════╝");
        
        try {
            // TTL-based
            TTLInvalidation ttl = new TTLInvalidation();
            ttl.demonstrateTTL();
            ttl.close();
            
            // Version-based
            VersionBasedInvalidation version = new VersionBasedInvalidation();
            version.demonstrateVersioning();
            version.close();
            
            // Pattern-based
            PatternBasedInvalidation pattern = new PatternBasedInvalidation();
            pattern.demonstratePatternInvalidation();
            pattern.close();
            
            System.out.println("\n✅ All cache invalidation examples completed!");
            
        } catch (Exception e) {
            System.err.println("❌ Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
