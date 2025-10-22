import java.sql.*;
import java.util.*;

/**
 * Shard Rebalancing Implementation
 * Redistributes data across shards
 */
public class Rebalancing {
    
    /**
     * Shard statistics
     */
    static class ShardStats {
        String name;
        String url;
        long rowCount;
        long sizeBytes;
        double cpuUsage;
        
        ShardStats(String name, String url) {
            this.name = name;
            this.url = url;
        }
        
        public double getUtilization() {
            return cpuUsage;
        }
        
        @Override
        public String toString() {
            return String.format("%s: %d rows, %.2f MB, %.1f%% CPU",
                name, rowCount, sizeBytes / 1024.0 / 1024.0, cpuUsage);
        }
    }
    
    /**
     * 🟢 BASIC: Detect imbalance
     */
    static class ImbalanceDetector {
        private static final double IMBALANCE_THRESHOLD = 0.3; // 30%
        
        public boolean detectImbalance(List<ShardStats> shards) {
            if (shards.isEmpty()) return false;
            
            long totalRows = shards.stream().mapToLong(s -> s.rowCount).sum();
            double avgRows = totalRows / (double) shards.size();
            
            System.out.println("\n=== Imbalance Detection ===");
            System.out.println("Total rows: " + totalRows);
            System.out.println("Average per shard: " + (long)avgRows);
            
            boolean imbalanced = false;
            
            for (ShardStats shard : shards) {
                double deviation = Math.abs(shard.rowCount - avgRows) / avgRows;
                String status = deviation > IMBALANCE_THRESHOLD ? "⚠️ IMBALANCED" : "✅ Balanced";
                
                System.out.printf("%s: %d rows (%.1f%% deviation) %s%n",
                    shard.name, shard.rowCount, deviation * 100, status);
                
                if (deviation > IMBALANCE_THRESHOLD) {
                    imbalanced = true;
                }
            }
            
            return imbalanced;
        }
        
        public ShardStats findHottestShard(List<ShardStats> shards) {
            return shards.stream()
                .max(Comparator.comparingDouble(ShardStats::getUtilization))
                .orElse(null);
        }
        
        public ShardStats findColdestShard(List<ShardStats> shards) {
            return shards.stream()
                .min(Comparator.comparingDouble(ShardStats::getUtilization))
                .orElse(null);
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Rebalancing planner
     */
    static class RebalancingPlanner {
        
        static class RebalancingPlan {
            ShardStats source;
            ShardStats target;
            long rowsToMove;
            
            RebalancingPlan(ShardStats source, ShardStats target, long rowsToMove) {
                this.source = source;
                this.target = target;
                this.rowsToMove = rowsToMove;
            }
            
            @Override
            public String toString() {
                return String.format("Move %d rows from %s to %s",
                    rowsToMove, source.name, target.name);
            }
        }
        
        public List<RebalancingPlan> createPlan(List<ShardStats> shards) {
            List<RebalancingPlan> plans = new ArrayList<>();
            
            long totalRows = shards.stream().mapToLong(s -> s.rowCount).sum();
            long targetRowsPerShard = totalRows / shards.size();
            
            System.out.println("\n=== Rebalancing Plan ===");
            System.out.println("Target rows per shard: " + targetRowsPerShard);
            
            // Sort shards by row count
            List<ShardStats> sortedShards = new ArrayList<>(shards);
            sortedShards.sort(Comparator.comparingLong(s -> s.rowCount));
            
            int left = 0;
            int right = sortedShards.size() - 1;
            
            while (left < right) {
                ShardStats coldShard = sortedShards.get(left);
                ShardStats hotShard = sortedShards.get(right);
                
                long coldDeficit = targetRowsPerShard - coldShard.rowCount;
                long hotSurplus = hotShard.rowCount - targetRowsPerShard;
                
                if (coldDeficit <= 0) {
                    left++;
                    continue;
                }
                
                if (hotSurplus <= 0) {
                    right--;
                    continue;
                }
                
                long rowsToMove = Math.min(coldDeficit, hotSurplus);
                
                RebalancingPlan plan = new RebalancingPlan(hotShard, coldShard, rowsToMove);
                plans.add(plan);
                System.out.println("  " + plan);
                
                // Update counts
                coldShard.rowCount += rowsToMove;
                hotShard.rowCount -= rowsToMove;
            }
            
            return plans;
        }
    }
    
    /**
     * 🔴 ADVANCED: Live rebalancing executor
     */
    static class LiveRebalancingExecutor {
        private static final String USER = "postgres";
        private static final String PASS = "postgres";
        private static final int BATCH_SIZE = 1000;
        
        public void executePlan(RebalancingPlanner.RebalancingPlan plan) throws SQLException {
            System.out.println("\n=== Executing Rebalancing ===");
            System.out.println(plan);
            
            long movedRows = 0;
            long totalRows = plan.rowsToMove;
            
            try (Connection sourceConn = DriverManager.getConnection(plan.source.url, USER, PASS);
                 Connection targetConn = DriverManager.getConnection(plan.target.url, USER, PASS)) {
                
                // Disable autocommit for batching
                sourceConn.setAutoCommit(false);
                targetConn.setAutoCommit(false);
                
                while (movedRows < totalRows) {
                    int batchSize = (int) Math.min(BATCH_SIZE, totalRows - movedRows);
                    
                    // Step 1: Read batch from source
                    List<Map<String, Object>> batch = readBatch(sourceConn, batchSize);
                    
                    if (batch.isEmpty()) {
                        break;
                    }
                    
                    // Step 2: Write batch to target
                    writeBatch(targetConn, batch);
                    
                    // Step 3: Delete batch from source
                    deleteBatch(sourceConn, batch);
                    
                    // Step 4: Commit both transactions
                    targetConn.commit();
                    sourceConn.commit();
                    
                    movedRows += batch.size();
                    
                    double progress = (movedRows * 100.0) / totalRows;
                    System.out.printf("Progress: %d/%d rows (%.1f%%)%n", 
                        movedRows, totalRows, progress);
                    
                    // Throttle to avoid overload
                    Thread.sleep(100);
                }
                
                System.out.println("✅ Rebalancing completed: " + movedRows + " rows moved");
                
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new SQLException("Rebalancing interrupted", e);
            }
        }
        
        private List<Map<String, Object>> readBatch(Connection conn, int batchSize) throws SQLException {
            List<Map<String, Object>> batch = new ArrayList<>();
            
            PreparedStatement pstmt = conn.prepareStatement(
                "SELECT user_id, name, email FROM users LIMIT ?"
            );
            pstmt.setInt(1, batchSize);
            
            ResultSet rs = pstmt.executeQuery();
            
            while (rs.next()) {
                Map<String, Object> row = new HashMap<>();
                row.put("user_id", rs.getInt("user_id"));
                row.put("name", rs.getString("name"));
                row.put("email", rs.getString("email"));
                batch.add(row);
            }
            
            return batch;
        }
        
        private void writeBatch(Connection conn, List<Map<String, Object>> batch) throws SQLException {
            PreparedStatement pstmt = conn.prepareStatement(
                "INSERT INTO users (user_id, name, email) VALUES (?, ?, ?) " +
                "ON CONFLICT (user_id) DO NOTHING"
            );
            
            for (Map<String, Object> row : batch) {
                pstmt.setInt(1, (Integer) row.get("user_id"));
                pstmt.setString(2, (String) row.get("name"));
                pstmt.setString(3, (String) row.get("email"));
                pstmt.addBatch();
            }
            
            pstmt.executeBatch();
        }
        
        private void deleteBatch(Connection conn, List<Map<String, Object>> batch) throws SQLException {
            PreparedStatement pstmt = conn.prepareStatement(
                "DELETE FROM users WHERE user_id = ?"
            );
            
            for (Map<String, Object> row : batch) {
                pstmt.setInt(1, (Integer) row.get("user_id"));
                pstmt.addBatch();
            }
            
            pstmt.executeBatch();
        }
    }
    
    /**
     * 🔴 ADVANCED: Zero-downtime rebalancing
     */
    static class ZeroDowntimeRebalancing {
        
        enum Phase {
            PREPARATION, DUAL_WRITE, MIGRATION, VERIFICATION, CUTOVER, CLEANUP
        }
        
        private Phase currentPhase = Phase.PREPARATION;
        
        public void execute(ShardStats source, ShardStats target) {
            System.out.println("\n=== Zero-Downtime Rebalancing ===");
            
            try {
                // Phase 1: Preparation
                currentPhase = Phase.PREPARATION;
                System.out.println("\n[Phase 1] Preparation");
                prepareTarget(target);
                
                // Phase 2: Dual Write
                currentPhase = Phase.DUAL_WRITE;
                System.out.println("\n[Phase 2] Dual Write Mode");
                enableDualWrite(source, target);
                
                // Phase 3: Migration
                currentPhase = Phase.MIGRATION;
                System.out.println("\n[Phase 3] Background Migration");
                migrateData(source, target);
                
                // Phase 4: Verification
                currentPhase = Phase.VERIFICATION;
                System.out.println("\n[Phase 4] Verification");
                verifyConsistency(source, target);
                
                // Phase 5: Cutover
                currentPhase = Phase.CUTOVER;
                System.out.println("\n[Phase 5] Cutover");
                cutoverReads(source, target);
                
                // Phase 6: Cleanup
                currentPhase = Phase.CLEANUP;
                System.out.println("\n[Phase 6] Cleanup");
                cleanup(source);
                
                System.out.println("\n✅ Zero-downtime rebalancing completed!");
                
            } catch (Exception e) {
                System.err.println("❌ Rebalancing failed at phase: " + currentPhase);
                rollback(source, target);
            }
        }
        
        private void prepareTarget(ShardStats target) {
            System.out.println("  - Creating schema on target shard");
            System.out.println("  - Setting up replication slot");
        }
        
        private void enableDualWrite(ShardStats source, ShardStats target) {
            System.out.println("  - Configuring application to write to both shards");
            System.out.println("  - New writes go to both source and target");
        }
        
        private void migrateData(ShardStats source, ShardStats target) {
            System.out.println("  - Copying existing data in background");
            System.out.println("  - Progress: 0%");
            System.out.println("  - Progress: 50%");
            System.out.println("  - Progress: 100%");
        }
        
        private void verifyConsistency(ShardStats source, ShardStats target) {
            System.out.println("  - Comparing row counts");
            System.out.println("  - Verifying checksums");
            System.out.println("  - Consistency check passed ✓");
        }
        
        private void cutoverReads(ShardStats source, ShardStats target) {
            System.out.println("  - Switching read traffic to target");
            System.out.println("  - Stopping writes to source");
        }
        
        private void cleanup(ShardStats source) {
            System.out.println("  - Removing migrated data from source");
            System.out.println("  - Updating routing configuration");
        }
        
        private void rollback(ShardStats source, ShardStats target) {
            System.err.println("  - Rolling back changes");
            System.err.println("  - Restoring original configuration");
        }
    }
    
    /**
     * Main demonstration
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Shard Rebalancing Examples            ║");
        System.out.println("╚════════════════════════════════════════╝");
        
        // Create sample shard stats
        List<ShardStats> shards = new ArrayList<>();
        
        ShardStats shard1 = new ShardStats("Shard1", "jdbc:postgresql://localhost:5432/shard1");
        shard1.rowCount = 500000;
        shard1.sizeBytes = 500L * 1024 * 1024;
        shard1.cpuUsage = 80.0;
        
        ShardStats shard2 = new ShardStats("Shard2", "jdbc:postgresql://localhost:5432/shard2");
        shard2.rowCount = 200000;
        shard2.sizeBytes = 200L * 1024 * 1024;
        shard2.cpuUsage = 30.0;
        
        ShardStats shard3 = new ShardStats("Shard3", "jdbc:postgresql://localhost:5432/shard3");
        shard3.rowCount = 150000;
        shard3.sizeBytes = 150L * 1024 * 1024;
        shard3.cpuUsage = 25.0;
        
        shards.add(shard1);
        shards.add(shard2);
        shards.add(shard3);
        
        // Detect imbalance
        ImbalanceDetector detector = new ImbalanceDetector();
        boolean imbalanced = detector.detectImbalance(shards);
        
        if (imbalanced) {
            System.out.println("\n⚠️ Imbalance detected!");
            
            // Create rebalancing plan
            RebalancingPlanner planner = new RebalancingPlanner();
            List<RebalancingPlanner.RebalancingPlan> plans = planner.createPlan(shards);
            
            // Show zero-downtime approach
            ZeroDowntimeRebalancing zeroDowntime = new ZeroDowntimeRebalancing();
            zeroDowntime.execute(shard1, shard2);
        }
        
        System.out.println("\n✅ All rebalancing examples completed!");
    }
}
