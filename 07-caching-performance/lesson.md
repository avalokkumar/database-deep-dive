# Caching & Performance Optimization

## Introduction

Caching stores frequently accessed data in fast-access memory to reduce database load and improve response times. Proper caching can reduce query latency from hundreds of milliseconds to single-digit milliseconds and decrease database load by 80-90%.

**Real-World Relevance**: Facebook uses Memcached to cache billions of objects. Twitter caches timelines in Redis. Amazon reports every 100ms of latency costs 1% in sales.

---

## 🟢 Basic Level

### Cache Types

**1. Application Cache (In-Memory)**:

- Caffeine, Guava (Java)
- Local to application instance
- Fastest access (microseconds)
- Limited by RAM

**2. Distributed Cache**:

- Redis, Memcached
- Shared across application instances
- Fast access (1-5ms)
- Scalable

**3. CDN Cache**:

- CloudFlare, Akamai
- Edge locations worldwide
- Static content
- Lowest latency for users

### Cache-Aside Pattern

**Flow**:

1. Check cache
2. If hit: return cached data
3. If miss: query database
4. Store in cache
5. Return data

```java
public User getUser(int userId) {
    // Check cache
    User user = cache.get("user:" + userId);
    if (user != null) {
        return user; // Cache hit
    }
    
    // Cache miss - query database
    user = database.query("SELECT * FROM users WHERE id = ?", userId);
    
    // Store in cache
    cache.set("user:" + userId, user, 300); // 5 min TTL
    
    return user;
}
```

### Cache Invalidation

**Strategies**:

**1. Time-To-Live (TTL)**:

```
cache.set(key, value, ttl=300)  // Expires after 5 minutes
```

**2. Explicit Invalidation**:

```java
public void updateUser(User user) {
    database.update(user);
    cache.delete("user:" + user.getId());
}
```

**3. Event-Based**:

```java
@EventListener
public void onUserUpdated(UserUpdatedEvent event) {
    cache.delete("user:" + event.getUserId());
}
```

---

## 🟡 Intermediate Level

### Write Strategies

**Write-Through**:

- Write to cache and database simultaneously
- Consistency guaranteed
- Higher write latency

**Write-Behind (Write-Back)**:

- Write to cache immediately
- Async write to database
- Lower write latency
- Risk of data loss

**Write-Around**:

- Write directly to database
- Invalidate cache
- Good for write-heavy workloads

### Cache Stampede Prevention

**Problem**: Cache expires, many requests hit database simultaneously.

**Solution - Locking**:

```java
public User getUser(int userId) {
    String key = "user:" + userId;
    User user = cache.get(key);
    
    if (user == null) {
        synchronized(getLock(key)) {
            user = cache.get(key); // Double-check
            if (user == null) {
                user = database.query(userId);
                cache.set(key, user, 300);
            }
        }
    }
    
    return user;
}
```

### Multi-Level Caching

```
Request → L1 (Local Cache) → L2 (Redis) → Database
          100μs               1-5ms        50-100ms
```

---

## 🔴 Advanced Level

### Cache Coherence

**Problem**: Multiple cache instances with stale data.

**Solutions**:

**1. Pub/Sub Invalidation**:

```java
// On update
database.update(user);
redis.publish("cache:invalidate", "user:" + userId);

// Subscribers
redis.subscribe("cache:invalidate", (channel, message) -> {
    localCache.delete(message);
});
```

**2. Version-Based**:

```java
String key = "user:" + userId + ":v" + version;
cache.set(key, user);
```

### Read/Write Amplification

**Read Amplification**: Multiple cache lookups for single query

- Solution: Batch operations, denormalization

**Write Amplification**: Single write invalidates many cache entries

- Solution: Granular cache keys, lazy invalidation

---

## Best Practices

1. **Cache hot data only** (80/20 rule)
2. **Set appropriate TTLs** (balance freshness vs load)
3. **Monitor cache hit ratio** (target >90%)
4. **Handle cache failures gracefully** (fallback to database)
5. **Use consistent hashing** for distributed caches

---

## Summary

- **Caching** dramatically reduces database load and latency
- **Cache-aside** is most common pattern
- **Invalidation** is the hardest problem
- **Multi-level caching** balances speed and consistency
- **Cache stampede** must be prevented
- **Monitor** hit ratios and adjust strategies

---

**Previous**: [← Sharding](../06-sharding-partitioning/lesson.md) | **Next**: [Backup →](../08-backup-recovery-integrity/lesson.md)
