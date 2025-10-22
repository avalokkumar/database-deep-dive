import java.security.MessageDigest;
import java.util.*;

/**
 * Consistent Hashing Implementation
 * Minimizes data movement when adding/removing nodes
 */
public class ConsistentHashing {
    
    /**
     * 🟢 BASIC: Simple consistent hashing ring
     */
    static class SimpleConsistentHash {
        private TreeMap<Integer, String> ring = new TreeMap<>();
        
        public void addNode(String node) {
            int hash = hash(node);
            ring.put(hash, node);
            System.out.println("Added node: " + node + " at position " + hash);
        }
        
        public void removeNode(String node) {
            int hash = hash(node);
            ring.remove(hash);
            System.out.println("Removed node: " + node + " from position " + hash);
        }
        
        public String getNode(String key) {
            if (ring.isEmpty()) {
                return null;
            }
            
            int hash = hash(key);
            
            // Find first node clockwise from hash
            Map.Entry<Integer, String> entry = ring.ceilingEntry(hash);
            if (entry == null) {
                // Wrap around to first node
                entry = ring.firstEntry();
            }
            
            return entry.getValue();
        }
        
        private int hash(String key) {
            return key.hashCode() & 0x7FFFFFFF; // Positive hash
        }
        
        public void printRing() {
            System.out.println("\n=== Hash Ring ===");
            for (Map.Entry<Integer, String> entry : ring.entrySet()) {
                System.out.println("Position " + entry.getKey() + ": " + entry.getValue());
            }
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Consistent hashing with virtual nodes
     */
    static class VirtualNodeConsistentHash {
        private TreeMap<Integer, String> ring = new TreeMap<>();
        private int virtualNodesPerNode;
        
        public VirtualNodeConsistentHash(int virtualNodesPerNode) {
            this.virtualNodesPerNode = virtualNodesPerNode;
        }
        
        public void addNode(String node) {
            for (int i = 0; i < virtualNodesPerNode; i++) {
                String virtualNode = node + "#" + i;
                int hash = hash(virtualNode);
                ring.put(hash, node);
            }
            System.out.println("Added node: " + node + " with " + virtualNodesPerNode + " virtual nodes");
        }
        
        public void removeNode(String node) {
            for (int i = 0; i < virtualNodesPerNode; i++) {
                String virtualNode = node + "#" + i;
                int hash = hash(virtualNode);
                ring.remove(hash);
            }
            System.out.println("Removed node: " + node);
        }
        
        public String getNode(String key) {
            if (ring.isEmpty()) {
                return null;
            }
            
            int hash = hash(key);
            Map.Entry<Integer, String> entry = ring.ceilingEntry(hash);
            if (entry == null) {
                entry = ring.firstEntry();
            }
            
            return entry.getValue();
        }
        
        private int hash(String key) {
            try {
                MessageDigest md = MessageDigest.getInstance("MD5");
                byte[] digest = md.digest(key.getBytes());
                return Math.abs(
                    ((digest[0] & 0xFF) << 24) |
                    ((digest[1] & 0xFF) << 16) |
                    ((digest[2] & 0xFF) << 8) |
                    (digest[3] & 0xFF)
                );
            } catch (Exception e) {
                return key.hashCode() & 0x7FFFFFFF;
            }
        }
        
        public void analyzeDistribution(int keyCount) {
            Map<String, Integer> distribution = new HashMap<>();
            
            for (int i = 0; i < keyCount; i++) {
                String key = "key_" + i;
                String node = getNode(key);
                distribution.put(node, distribution.getOrDefault(node, 0) + 1);
            }
            
            System.out.println("\n=== Distribution Analysis ===");
            System.out.println("Total keys: " + keyCount);
            for (Map.Entry<String, Integer> entry : distribution.entrySet()) {
                double percentage = (entry.getValue() * 100.0) / keyCount;
                System.out.printf("%s: %d keys (%.2f%%)%n", 
                    entry.getKey(), entry.getValue(), percentage);
            }
        }
    }
    
    /**
     * 🔴 ADVANCED: Consistent hashing with replication
     */
    static class ReplicatedConsistentHash {
        private TreeMap<Integer, String> ring = new TreeMap<>();
        private int virtualNodesPerNode;
        private int replicationFactor;
        
        public ReplicatedConsistentHash(int virtualNodesPerNode, int replicationFactor) {
            this.virtualNodesPerNode = virtualNodesPerNode;
            this.replicationFactor = replicationFactor;
        }
        
        public void addNode(String node) {
            for (int i = 0; i < virtualNodesPerNode; i++) {
                String virtualNode = node + "#" + i;
                int hash = hash(virtualNode);
                ring.put(hash, node);
            }
            System.out.println("Added node: " + node);
        }
        
        public void removeNode(String node) {
            for (int i = 0; i < virtualNodesPerNode; i++) {
                String virtualNode = node + "#" + i;
                int hash = hash(virtualNode);
                ring.remove(hash);
            }
            System.out.println("Removed node: " + node);
        }
        
        public List<String> getNodes(String key) {
            if (ring.isEmpty()) {
                return Collections.emptyList();
            }
            
            Set<String> nodes = new LinkedHashSet<>();
            int hash = hash(key);
            
            // Get primary and replica nodes
            Map.Entry<Integer, String> entry = ring.ceilingEntry(hash);
            if (entry == null) {
                entry = ring.firstEntry();
            }
            
            Iterator<Map.Entry<Integer, String>> iterator = 
                ring.tailMap(entry.getKey()).entrySet().iterator();
            
            while (nodes.size() < replicationFactor && iterator.hasNext()) {
                nodes.add(iterator.next().getValue());
            }
            
            // Wrap around if needed
            if (nodes.size() < replicationFactor) {
                iterator = ring.entrySet().iterator();
                while (nodes.size() < replicationFactor && iterator.hasNext()) {
                    nodes.add(iterator.next().getValue());
                }
            }
            
            return new ArrayList<>(nodes);
        }
        
        private int hash(String key) {
            try {
                MessageDigest md = MessageDigest.getInstance("MD5");
                byte[] digest = md.digest(key.getBytes());
                return Math.abs(
                    ((digest[0] & 0xFF) << 24) |
                    ((digest[1] & 0xFF) << 16) |
                    ((digest[2] & 0xFF) << 8) |
                    (digest[3] & 0xFF)
                );
            } catch (Exception e) {
                return key.hashCode() & 0x7FFFFFFF;
            }
        }
    }
    
    /**
     * 🔴 ADVANCED: Data migration analyzer
     */
    static class MigrationAnalyzer {
        
        public void analyzeAddNode(VirtualNodeConsistentHash hash, String newNode, int keyCount) {
            System.out.println("\n=== Analyzing Node Addition ===");
            
            // Record current distribution
            Map<String, Set<String>> beforeDistribution = new HashMap<>();
            for (int i = 0; i < keyCount; i++) {
                String key = "key_" + i;
                String node = hash.getNode(key);
                beforeDistribution.computeIfAbsent(node, k -> new HashSet<>()).add(key);
            }
            
            // Add new node
            hash.addNode(newNode);
            
            // Record new distribution
            Map<String, Set<String>> afterDistribution = new HashMap<>();
            for (int i = 0; i < keyCount; i++) {
                String key = "key_" + i;
                String node = hash.getNode(key);
                afterDistribution.computeIfAbsent(node, k -> new HashSet<>()).add(key);
            }
            
            // Calculate migrations
            int totalMigrations = 0;
            for (Map.Entry<String, Set<String>> entry : beforeDistribution.entrySet()) {
                String node = entry.getKey();
                Set<String> beforeKeys = entry.getValue();
                Set<String> afterKeys = afterDistribution.getOrDefault(node, new HashSet<>());
                
                Set<String> migratedKeys = new HashSet<>(beforeKeys);
                migratedKeys.removeAll(afterKeys);
                
                if (!migratedKeys.isEmpty()) {
                    System.out.println("From " + node + ": " + migratedKeys.size() + " keys migrated");
                    totalMigrations += migratedKeys.size();
                }
            }
            
            double migrationPercentage = (totalMigrations * 100.0) / keyCount;
            System.out.printf("Total migrations: %d (%.2f%%)%n", totalMigrations, migrationPercentage);
            System.out.printf("Ideal migration: %.2f%% (1/n)%n", 
                100.0 / (beforeDistribution.size() + 1));
        }
        
        public void analyzeRemoveNode(VirtualNodeConsistentHash hash, String nodeToRemove, int keyCount) {
            System.out.println("\n=== Analyzing Node Removal ===");
            
            // Record keys on node to remove
            Set<String> keysToMigrate = new HashSet<>();
            for (int i = 0; i < keyCount; i++) {
                String key = "key_" + i;
                if (nodeToRemove.equals(hash.getNode(key))) {
                    keysToMigrate.add(key);
                }
            }
            
            System.out.println("Keys on " + nodeToRemove + ": " + keysToMigrate.size());
            
            // Remove node
            hash.removeNode(nodeToRemove);
            
            // Show redistribution
            Map<String, Integer> redistribution = new HashMap<>();
            for (String key : keysToMigrate) {
                String newNode = hash.getNode(key);
                redistribution.put(newNode, redistribution.getOrDefault(newNode, 0) + 1);
            }
            
            System.out.println("Redistribution:");
            for (Map.Entry<String, Integer> entry : redistribution.entrySet()) {
                System.out.println("  To " + entry.getKey() + ": " + entry.getValue() + " keys");
            }
        }
    }
    
    /**
     * Main demonstration
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Consistent Hashing Examples           ║");
        System.out.println("╚════════════════════════════════════════╝\n");
        
        // Simple consistent hashing
        System.out.println("=== Simple Consistent Hashing ===");
        SimpleConsistentHash simple = new SimpleConsistentHash();
        simple.addNode("Server1");
        simple.addNode("Server2");
        simple.addNode("Server3");
        simple.printRing();
        
        System.out.println("\nKey mappings:");
        for (int i = 1; i <= 10; i++) {
            String key = "user_" + i;
            System.out.println(key + " -> " + simple.getNode(key));
        }
        
        // Virtual nodes
        System.out.println("\n\n=== Virtual Nodes (150 vnodes per node) ===");
        VirtualNodeConsistentHash virtual = new VirtualNodeConsistentHash(150);
        virtual.addNode("Server1");
        virtual.addNode("Server2");
        virtual.addNode("Server3");
        virtual.analyzeDistribution(10000);
        
        // Replication
        System.out.println("\n\n=== Replication (RF=3) ===");
        ReplicatedConsistentHash replicated = new ReplicatedConsistentHash(150, 3);
        replicated.addNode("Server1");
        replicated.addNode("Server2");
        replicated.addNode("Server3");
        replicated.addNode("Server4");
        
        System.out.println("\nKey replicas:");
        for (int i = 1; i <= 5; i++) {
            String key = "user_" + i;
            List<String> nodes = replicated.getNodes(key);
            System.out.println(key + " -> " + nodes);
        }
        
        // Migration analysis
        System.out.println("\n\n=== Migration Analysis ===");
        VirtualNodeConsistentHash migrationHash = new VirtualNodeConsistentHash(150);
        migrationHash.addNode("Server1");
        migrationHash.addNode("Server2");
        migrationHash.addNode("Server3");
        
        MigrationAnalyzer analyzer = new MigrationAnalyzer();
        analyzer.analyzeAddNode(migrationHash, "Server4", 10000);
        analyzer.analyzeRemoveNode(migrationHash, "Server2", 10000);
        
        System.out.println("\n✅ All consistent hashing examples completed!");
    }
}
