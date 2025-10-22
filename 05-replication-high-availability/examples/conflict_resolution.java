import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Multi-Master Conflict Resolution
 * Strategies for handling write conflicts
 */
public class ConflictResolution {
    
    /**
     * Last Write Wins (LWW) strategy
     */
    static class LastWriteWins {
        
        static class VersionedData {
            String value;
            long timestamp;
            String nodeId;
            
            VersionedData(String value, long timestamp, String nodeId) {
                this.value = value;
                this.timestamp = timestamp;
                this.nodeId = nodeId;
            }
        }
        
        public VersionedData resolve(VersionedData v1, VersionedData v2) {
            System.out.println("\n=== Last Write Wins Resolution ===");
            System.out.println("Version 1: " + v1.value + " (timestamp: " + v1.timestamp + ", node: " + v1.nodeId + ")");
            System.out.println("Version 2: " + v2.value + " (timestamp: " + v2.timestamp + ", node: " + v2.nodeId + ")");
            
            VersionedData winner;
            if (v1.timestamp > v2.timestamp) {
                winner = v1;
            } else if (v2.timestamp > v1.timestamp) {
                winner = v2;
            } else {
                // Timestamps equal, use node ID as tiebreaker
                winner = v1.nodeId.compareTo(v2.nodeId) > 0 ? v1 : v2;
            }
            
            System.out.println("✅ Winner: " + winner.value + " from " + winner.nodeId);
            return winner;
        }
        
        public void demonstrate() {
            VersionedData v1 = new VersionedData("Alice", 1000, "node1");
            VersionedData v2 = new VersionedData("Alicia", 1001, "node2");
            
            resolve(v1, v2);
        }
    }
    
    /**
     * Version Vector strategy
     */
    static class VersionVector {
        
        static class VectorClock {
            Map<String, Integer> versions = new HashMap<>();
            
            public VectorClock(Map<String, Integer> versions) {
                this.versions = new HashMap<>(versions);
            }
            
            public void increment(String nodeId) {
                versions.put(nodeId, versions.getOrDefault(nodeId, 0) + 1);
            }
            
            public boolean happensBefore(VectorClock other) {
                boolean allLessOrEqual = true;
                boolean atLeastOneLess = false;
                
                for (String node : versions.keySet()) {
                    int thisVersion = versions.get(node);
                    int otherVersion = other.versions.getOrDefault(node, 0);
                    
                    if (thisVersion > otherVersion) {
                        allLessOrEqual = false;
                        break;
                    }
                    if (thisVersion < otherVersion) {
                        atLeastOneLess = true;
                    }
                }
                
                return allLessOrEqual && atLeastOneLess;
            }
            
            public boolean isConcurrent(VectorClock other) {
                return !happensBefore(other) && !other.happensBefore(this);
            }
            
            @Override
            public String toString() {
                return versions.toString();
            }
        }
        
        static class VersionedValue {
            String value;
            VectorClock clock;
            
            VersionedValue(String value, VectorClock clock) {
                this.value = value;
                this.clock = clock;
            }
        }
        
        public void resolve(VersionedValue v1, VersionedValue v2) {
            System.out.println("\n=== Version Vector Resolution ===");
            System.out.println("Version 1: " + v1.value + " " + v1.clock);
            System.out.println("Version 2: " + v2.value + " " + v2.clock);
            
            if (v1.clock.happensBefore(v2.clock)) {
                System.out.println("✅ Version 2 is newer (causally after Version 1)");
                System.out.println("Winner: " + v2.value);
            } else if (v2.clock.happensBefore(v1.clock)) {
                System.out.println("✅ Version 1 is newer (causally after Version 2)");
                System.out.println("Winner: " + v1.value);
            } else if (v1.clock.isConcurrent(v2.clock)) {
                System.out.println("⚠️ CONFLICT DETECTED: Versions are concurrent");
                System.out.println("Need application-level resolution or merge");
            }
        }
        
        public void demonstrate() {
            // Scenario 1: Clear causality
            Map<String, Integer> clock1 = new HashMap<>();
            clock1.put("A", 1);
            clock1.put("B", 0);
            
            Map<String, Integer> clock2 = new HashMap<>();
            clock2.put("A", 1);
            clock2.put("B", 1);
            
            VersionedValue v1 = new VersionedValue("value1", new VectorClock(clock1));
            VersionedValue v2 = new VersionedValue("value2", new VectorClock(clock2));
            
            resolve(v1, v2);
            
            // Scenario 2: Concurrent writes
            Map<String, Integer> clock3 = new HashMap<>();
            clock3.put("A", 2);
            clock3.put("B", 0);
            
            Map<String, Integer> clock4 = new HashMap<>();
            clock4.put("A", 1);
            clock4.put("B", 1);
            
            VersionedValue v3 = new VersionedValue("value3", new VectorClock(clock3));
            VersionedValue v4 = new VersionedValue("value4", new VectorClock(clock4));
            
            resolve(v3, v4);
        }
    }
    
    /**
     * Application-level merge strategy
     */
    static class ApplicationMerge {
        
        static class ShoppingCart {
            Set<String> items;
            long timestamp;
            String nodeId;
            
            ShoppingCart(Set<String> items, long timestamp, String nodeId) {
                this.items = new HashSet<>(items);
                this.timestamp = timestamp;
                this.nodeId = nodeId;
            }
            
            @Override
            public String toString() {
                return "Cart(" + items + ", " + timestamp + ", " + nodeId + ")";
            }
        }
        
        public ShoppingCart merge(ShoppingCart cart1, ShoppingCart cart2) {
            System.out.println("\n=== Application-Level Merge ===");
            System.out.println("Cart 1: " + cart1);
            System.out.println("Cart 2: " + cart2);
            
            // Merge strategy: Union of items
            Set<String> mergedItems = new HashSet<>();
            mergedItems.addAll(cart1.items);
            mergedItems.addAll(cart2.items);
            
            long latestTimestamp = Math.max(cart1.timestamp, cart2.timestamp);
            String nodeId = "merged";
            
            ShoppingCart merged = new ShoppingCart(mergedItems, latestTimestamp, nodeId);
            System.out.println("✅ Merged: " + merged);
            
            return merged;
        }
        
        public void demonstrate() {
            Set<String> items1 = new HashSet<>(Arrays.asList("laptop", "mouse"));
            Set<String> items2 = new HashSet<>(Arrays.asList("laptop", "keyboard"));
            
            ShoppingCart cart1 = new ShoppingCart(items1, 1000, "node1");
            ShoppingCart cart2 = new ShoppingCart(items2, 1001, "node2");
            
            merge(cart1, cart2);
        }
    }
    
    /**
     * CRDT (Conflict-free Replicated Data Type)
     */
    static class CRDTCounter {
        
        static class GCounter {
            Map<String, Integer> counts = new HashMap<>();
            
            public void increment(String nodeId) {
                counts.put(nodeId, counts.getOrDefault(nodeId, 0) + 1);
            }
            
            public int getValue() {
                return counts.values().stream().mapToInt(Integer::intValue).sum();
            }
            
            public void merge(GCounter other) {
                for (Map.Entry<String, Integer> entry : other.counts.entrySet()) {
                    String node = entry.getKey();
                    int otherCount = entry.getValue();
                    int thisCount = counts.getOrDefault(node, 0);
                    counts.put(node, Math.max(thisCount, otherCount));
                }
            }
            
            @Override
            public String toString() {
                return "GCounter(value=" + getValue() + ", counts=" + counts + ")";
            }
        }
        
        public void demonstrate() {
            System.out.println("\n=== CRDT G-Counter (Grow-only Counter) ===");
            
            GCounter counter1 = new GCounter();
            GCounter counter2 = new GCounter();
            
            // Node 1 increments
            counter1.increment("node1");
            counter1.increment("node1");
            System.out.println("Counter 1: " + counter1);
            
            // Node 2 increments
            counter2.increment("node2");
            counter2.increment("node2");
            counter2.increment("node2");
            System.out.println("Counter 2: " + counter2);
            
            // Merge (conflict-free!)
            counter1.merge(counter2);
            System.out.println("✅ Merged Counter 1: " + counter1);
            
            counter2.merge(counter1);
            System.out.println("✅ Merged Counter 2: " + counter2);
            
            System.out.println("Both converge to same value: " + counter1.getValue());
        }
    }
    
    /**
     * Database-level conflict resolution
     */
    static class DatabaseConflictResolution {
        
        public void setupConflictResolution(Connection conn) throws SQLException {
            System.out.println("\n=== Database-Level Conflict Resolution ===");
            
            // Create table with version column
            Statement stmt = conn.createStatement();
            stmt.execute(
                "CREATE TABLE IF NOT EXISTS users (" +
                "    user_id INTEGER PRIMARY KEY," +
                "    name VARCHAR(255)," +
                "    email VARCHAR(255)," +
                "    version INTEGER DEFAULT 1," +
                "    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP," +
                "    updated_by VARCHAR(50)" +
                ")"
            );
            
            // Create conflict resolution trigger
            stmt.execute(
                "CREATE OR REPLACE FUNCTION resolve_conflict()" +
                "RETURNS TRIGGER AS $$" +
                "BEGIN" +
                "    IF NEW.version <= OLD.version THEN" +
                "        RAISE EXCEPTION 'Conflict detected: stale version';" +
                "    END IF;" +
                "    RETURN NEW;" +
                "END;" +
                "$$ LANGUAGE plpgsql"
            );
            
            stmt.execute(
                "CREATE TRIGGER conflict_check " +
                "BEFORE UPDATE ON users " +
                "FOR EACH ROW EXECUTE FUNCTION resolve_conflict()"
            );
            
            System.out.println("✅ Conflict resolution setup complete");
        }
        
        public void demonstrateOptimisticLocking(Connection conn) throws SQLException {
            System.out.println("\n=== Optimistic Locking Example ===");
            
            // Insert test data
            PreparedStatement pstmt = conn.prepareStatement(
                "INSERT INTO users (user_id, name, email, version, updated_by) " +
                "VALUES (1, 'Alice', 'alice@example.com', 1, 'node1')" +
                "ON CONFLICT (user_id) DO NOTHING"
            );
            pstmt.executeUpdate();
            
            // Read current version
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(
                "SELECT user_id, name, version FROM users WHERE user_id = 1"
            );
            
            if (rs.next()) {
                int currentVersion = rs.getInt("version");
                System.out.println("Current version: " + currentVersion);
                
                // Update with version check
                pstmt = conn.prepareStatement(
                    "UPDATE users SET name = ?, version = version + 1, updated_by = ? " +
                    "WHERE user_id = ? AND version = ?"
                );
                pstmt.setString(1, "Alice Updated");
                pstmt.setString(2, "node2");
                pstmt.setInt(3, 1);
                pstmt.setInt(4, currentVersion);
                
                int updated = pstmt.executeUpdate();
                
                if (updated > 0) {
                    System.out.println("✅ Update successful");
                } else {
                    System.out.println("❌ Update failed: version conflict");
                }
            }
        }
    }
    
    /**
     * Main demonstration
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Conflict Resolution Strategies        ║");
        System.out.println("╚════════════════════════════════════════╝");
        
        // Last Write Wins
        LastWriteWins lww = new LastWriteWins();
        lww.demonstrate();
        
        // Version Vectors
        VersionVector vv = new VersionVector();
        vv.demonstrate();
        
        // Application Merge
        ApplicationMerge merge = new ApplicationMerge();
        merge.demonstrate();
        
        // CRDT
        CRDTCounter crdt = new CRDTCounter();
        crdt.demonstrate();
        
        System.out.println("\n✅ All conflict resolution examples completed!");
    }
}
