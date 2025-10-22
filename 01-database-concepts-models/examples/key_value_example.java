import redis.clients.jedis.*;
import java.util.*;
import java.time.Duration;

/**
 * ============================================
 * Key-Value Store Example (Redis)
 * Demonstrates Redis operations and patterns
 * ============================================
 */
public class KeyValueExample {
    
    private static final String REDIS_HOST = "localhost";
    private static final int REDIS_PORT = 6379;
    
    /**
     * 🟢 BASIC: Simple key-value operations
     */
    static class BasicOperations {
        private final Jedis jedis;
        
        public BasicOperations() {
            this.jedis = new Jedis(REDIS_HOST, REDIS_PORT);
        }
        
        public void demonstrateBasicOps() {
            System.out.println("=== Basic Key-Value Operations ===\n");
            
            // SET and GET
            jedis.set("user:1:name", "Alice Johnson");
            String name = jedis.get("user:1:name");
            System.out.println("✅ GET user:1:name = " + name);
            
            // SET with expiration (TTL)
            jedis.setex("session:abc123", 3600, "user_data");
            System.out.println("✅ Session set with 3600s TTL");
            
            // Check TTL
            Long ttl = jedis.ttl("session:abc123");
            System.out.println("✅ TTL remaining: " + ttl + " seconds");
            
            // Multiple SET/GET
            jedis.mset(
                "user:1:email", "alice@example.com",
                "user:1:phone", "555-0101"
            );
            List<String> values = jedis.mget("user:1:name", "user:1:email", "user:1:phone");
            System.out.println("✅ MGET result: " + values);
            
            // DELETE
            jedis.del("session:abc123");
            System.out.println("✅ Session deleted");
            
            // EXISTS
            boolean exists = jedis.exists("user:1:name");
            System.out.println("✅ Key exists: " + exists);
            
            // INCREMENT/DECREMENT
            jedis.set("page:views", "0");
            jedis.incr("page:views");
            jedis.incrBy("page:views", 10);
            String views = jedis.get("page:views");
            System.out.println("✅ Page views: " + views);
        }
        
        public void close() {
            jedis.close();
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Hash operations for objects
     */
    static class HashOperations {
        private final Jedis jedis;
        
        public HashOperations() {
            this.jedis = new Jedis(REDIS_HOST, REDIS_PORT);
        }
        
        public void demonstrateHashes() {
            System.out.println("\n=== Hash Operations ===\n");
            
            // Store user as hash
            Map<String, String> user = new HashMap<>();
            user.put("name", "Bob Smith");
            user.put("email", "bob@example.com");
            user.put("age", "30");
            user.put("city", "New York");
            
            jedis.hset("user:2", user);
            System.out.println("✅ User hash created");
            
            // Get single field
            String email = jedis.hget("user:2", "email");
            System.out.println("✅ Email: " + email);
            
            // Get all fields
            Map<String, String> allFields = jedis.hgetAll("user:2");
            System.out.println("✅ All fields: " + allFields);
            
            // Get multiple fields
            List<String> fields = jedis.hmget("user:2", "name", "city");
            System.out.println("✅ Name and City: " + fields);
            
            // Check if field exists
            boolean hasAge = jedis.hexists("user:2", "age");
            System.out.println("✅ Has age field: " + hasAge);
            
            // Increment numeric field
            jedis.hincrBy("user:2", "age", 1);
            System.out.println("✅ Age incremented");
            
            // Delete field
            jedis.hdel("user:2", "city");
            System.out.println("✅ City field deleted");
        }
        
        public void close() {
            jedis.close();
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: List operations for queues
     */
    static class ListOperations {
        private final Jedis jedis;
        
        public ListOperations() {
            this.jedis = new Jedis(REDIS_HOST, REDIS_PORT);
        }
        
        public void demonstrateLists() {
            System.out.println("\n=== List Operations ===\n");
            
            // Push to list (queue)
            jedis.rpush("queue:tasks", "task1", "task2", "task3");
            System.out.println("✅ Tasks added to queue");
            
            // Pop from list
            String task = jedis.lpop("queue:tasks");
            System.out.println("✅ Popped task: " + task);
            
            // Get list length
            Long length = jedis.llen("queue:tasks");
            System.out.println("✅ Queue length: " + length);
            
            // Get range
            List<String> tasks = jedis.lrange("queue:tasks", 0, -1);
            System.out.println("✅ All tasks: " + tasks);
            
            // Blocking pop (wait for item)
            jedis.rpush("queue:tasks", "task4");
            List<String> result = jedis.blpop(5, "queue:tasks");
            System.out.println("✅ Blocking pop result: " + result);
            
            // Use as stack (LIFO)
            jedis.rpush("stack:items", "item1", "item2", "item3");
            String top = jedis.rpop("stack:items");
            System.out.println("✅ Stack pop: " + top);
        }
        
        public void close() {
            jedis.close();
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Set operations
     */
    static class SetOperations {
        private final Jedis jedis;
        
        public SetOperations() {
            this.jedis = new Jedis(REDIS_HOST, REDIS_PORT);
        }
        
        public void demonstrateSets() {
            System.out.println("\n=== Set Operations ===\n");
            
            // Add members to set
            jedis.sadd("tags:post:1", "java", "redis", "database");
            jedis.sadd("tags:post:2", "python", "redis", "cache");
            System.out.println("✅ Tags added to posts");
            
            // Get all members
            Set<String> tags1 = jedis.smembers("tags:post:1");
            System.out.println("✅ Post 1 tags: " + tags1);
            
            // Check membership
            boolean hasRedis = jedis.sismember("tags:post:1", "redis");
            System.out.println("✅ Post 1 has 'redis' tag: " + hasRedis);
            
            // Set intersection (common tags)
            Set<String> common = jedis.sinter("tags:post:1", "tags:post:2");
            System.out.println("✅ Common tags: " + common);
            
            // Set union (all unique tags)
            Set<String> allTags = jedis.sunion("tags:post:1", "tags:post:2");
            System.out.println("✅ All unique tags: " + allTags);
            
            // Set difference
            Set<String> unique = jedis.sdiff("tags:post:1", "tags:post:2");
            System.out.println("✅ Tags only in post 1: " + unique);
            
            // Remove member
            jedis.srem("tags:post:1", "java");
            System.out.println("✅ Removed 'java' tag");
        }
        
        public void close() {
            jedis.close();
        }
    }
    
    /**
     * 🔴 ADVANCED: Sorted set operations for leaderboards
     */
    static class SortedSetOperations {
        private final Jedis jedis;
        
        public SortedSetOperations() {
            this.jedis = new Jedis(REDIS_HOST, REDIS_PORT);
        }
        
        public void demonstrateSortedSets() {
            System.out.println("\n=== Sorted Set Operations ===\n");
            
            // Add scores to leaderboard
            jedis.zadd("leaderboard:game1", 1500, "alice");
            jedis.zadd("leaderboard:game1", 2000, "bob");
            jedis.zadd("leaderboard:game1", 1800, "carol");
            jedis.zadd("leaderboard:game1", 2200, "dave");
            System.out.println("✅ Leaderboard created");
            
            // Get top players (highest scores)
            List<String> topPlayers = jedis.zrevrange("leaderboard:game1", 0, 2);
            System.out.println("✅ Top 3 players: " + topPlayers);
            
            // Get player rank
            Long rank = jedis.zrevrank("leaderboard:game1", "alice");
            System.out.println("✅ Alice's rank: " + (rank + 1));
            
            // Get player score
            Double score = jedis.zscore("leaderboard:game1", "bob");
            System.out.println("✅ Bob's score: " + score);
            
            // Increment score
            jedis.zincrby("leaderboard:game1", 100, "alice");
            System.out.println("✅ Alice's score increased by 100");
            
            // Get players by score range
            List<String> midRange = jedis.zrangeByScore("leaderboard:game1", 1500, 2000);
            System.out.println("✅ Players with scores 1500-2000: " + midRange);
            
            // Get count in range
            Long count = jedis.zcount("leaderboard:game1", 1500, 2000);
            System.out.println("✅ Count in range: " + count);
        }
        
        public void close() {
            jedis.close();
        }
    }
    
    /**
     * 🔴 ADVANCED: Caching pattern with connection pooling
     */
    static class CachingPattern {
        private final JedisPool pool;
        
        public CachingPattern() {
            JedisPoolConfig config = new JedisPoolConfig();
            config.setMaxTotal(50);
            config.setMaxIdle(10);
            config.setMinIdle(5);
            config.setTestOnBorrow(true);
            
            this.pool = new JedisPool(config, REDIS_HOST, REDIS_PORT);
        }
        
        public String getCachedData(String key) {
            try (Jedis jedis = pool.getResource()) {
                // Try cache first
                String cached = jedis.get(key);
                if (cached != null) {
                    System.out.println("✅ Cache HIT: " + key);
                    return cached;
                }
                
                // Cache miss - fetch from database
                System.out.println("❌ Cache MISS: " + key);
                String data = fetchFromDatabase(key);
                
                // Store in cache with TTL
                jedis.setex(key, 300, data);
                System.out.println("✅ Cached with 300s TTL");
                
                return data;
            }
        }
        
        private String fetchFromDatabase(String key) {
            // Simulate database query
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return "Data for " + key;
        }
        
        public void demonstrateCaching() {
            System.out.println("\n=== Caching Pattern ===\n");
            
            String key = "user:profile:123";
            
            // First call - cache miss
            getCachedData(key);
            
            // Second call - cache hit
            getCachedData(key);
            
            // Third call - cache hit
            getCachedData(key);
        }
        
        public void close() {
            pool.close();
        }
    }
    
    /**
     * 🔴 ADVANCED: Pub/Sub pattern
     */
    static class PubSubPattern {
        private final Jedis publisher;
        private final Jedis subscriber;
        
        public PubSubPattern() {
            this.publisher = new Jedis(REDIS_HOST, REDIS_PORT);
            this.subscriber = new Jedis(REDIS_HOST, REDIS_PORT);
        }
        
        public void demonstratePubSub() {
            System.out.println("\n=== Pub/Sub Pattern ===\n");
            
            // Create subscriber in separate thread
            Thread subscriberThread = new Thread(() -> {
                subscriber.subscribe(new JedisPubSub() {
                    @Override
                    public void onMessage(String channel, String message) {
                        System.out.println("✅ Received on " + channel + ": " + message);
                    }
                    
                    @Override
                    public void onSubscribe(String channel, int subscribedChannels) {
                        System.out.println("✅ Subscribed to " + channel);
                    }
                }, "notifications", "alerts");
            });
            
            subscriberThread.start();
            
            // Give subscriber time to connect
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            
            // Publish messages
            publisher.publish("notifications", "New order received");
            publisher.publish("alerts", "Low stock warning");
            publisher.publish("notifications", "Payment processed");
            
            System.out.println("✅ Messages published");
            
            // Wait a bit for messages to be received
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        public void close() {
            publisher.close();
            subscriber.close();
        }
    }
    
    /**
     * 🔴 ADVANCED: Distributed lock pattern
     */
    static class DistributedLock {
        private final Jedis jedis;
        
        public DistributedLock() {
            this.jedis = new Jedis(REDIS_HOST, REDIS_PORT);
        }
        
        public boolean acquireLock(String lockKey, String lockValue, int ttlSeconds) {
            String result = jedis.set(lockKey, lockValue, 
                SetParams.setParams().nx().ex(ttlSeconds));
            return "OK".equals(result);
        }
        
        public void releaseLock(String lockKey, String lockValue) {
            // Use Lua script for atomic check-and-delete
            String script = 
                "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                "    return redis.call('del', KEYS[1]) " +
                "else " +
                "    return 0 " +
                "end";
            
            jedis.eval(script, 1, lockKey, lockValue);
        }
        
        public void demonstrateLock() {
            System.out.println("\n=== Distributed Lock ===\n");
            
            String lockKey = "lock:resource:123";
            String lockValue = UUID.randomUUID().toString();
            
            // Acquire lock
            boolean acquired = acquireLock(lockKey, lockValue, 10);
            System.out.println("✅ Lock acquired: " + acquired);
            
            if (acquired) {
                try {
                    // Critical section
                    System.out.println("✅ Performing critical operation...");
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    // Release lock
                    releaseLock(lockKey, lockValue);
                    System.out.println("✅ Lock released");
                }
            }
        }
        
        public void close() {
            jedis.close();
        }
    }
    
    /**
     * Main method to run all examples
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Redis Key-Value Store Examples       ║");
        System.out.println("╚════════════════════════════════════════╝\n");
        
        // Basic operations
        BasicOperations basic = new BasicOperations();
        basic.demonstrateBasicOps();
        basic.close();
        
        // Hash operations
        HashOperations hash = new HashOperations();
        hash.demonstrateHashes();
        hash.close();
        
        // List operations
        ListOperations list = new ListOperations();
        list.demonstrateLists();
        list.close();
        
        // Set operations
        SetOperations set = new SetOperations();
        set.demonstrateSets();
        set.close();
        
        // Sorted set operations
        SortedSetOperations sortedSet = new SortedSetOperations();
        sortedSet.demonstrateSortedSets();
        sortedSet.close();
        
        // Caching pattern
        CachingPattern cache = new CachingPattern();
        cache.demonstrateCaching();
        cache.close();
        
        // Pub/Sub pattern
        PubSubPattern pubsub = new PubSubPattern();
        pubsub.demonstratePubSub();
        pubsub.close();
        
        // Distributed lock
        DistributedLock lock = new DistributedLock();
        lock.demonstrateLock();
        lock.close();
        
        System.out.println("\n✅ All Redis examples completed!");
    }
}
