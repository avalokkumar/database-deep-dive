import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Automated Failover System
 * Database high availability orchestration
 */
public class AutomatedFailover {
    
    private static final String PRIMARY_DB_URL = "jdbc:postgresql://primary:5432/mydb";
    private static final String REPLICA1_DB_URL = "jdbc:postgresql://replica1:5432/mydb";
    private static final String REPLICA2_DB_URL = "jdbc:postgresql://replica2:5432/mydb";
    private static final String USER = "postgres";
    private static final String PASS = "postgres";
    
    /**
     * 🟢 BASIC: Simple failover detection
     */
    static class SimpleFailoverDetection {
        
        private boolean isPrimaryHealthy() {
            try (Connection conn = DriverManager.getConnection(PRIMARY_DB_URL, USER, PASS)) {
                PreparedStatement pstmt = conn.prepareStatement("SELECT 1");
                ResultSet rs = pstmt.executeQuery();
                return rs.next();
            } catch (SQLException e) {
                System.err.println("Primary database health check failed: " + e.getMessage());
                return false;
            }
        }
        
        private boolean isReplicaHealthy(String replicaUrl) {
            try (Connection conn = DriverManager.getConnection(replicaUrl, USER, PASS)) {
                PreparedStatement pstmt = conn.prepareStatement("SELECT 1");
                ResultSet rs = pstmt.executeQuery();
                return rs.next();
            } catch (SQLException e) {
                System.err.println("Replica health check failed: " + e.getMessage());
                return false;
            }
        }
        
        public void monitorDatabases() {
            System.out.println("\n=== Simple Failover Detection ===");
            
            // Check primary
            boolean primaryHealthy = isPrimaryHealthy();
            System.out.println("Primary database: " + (primaryHealthy ? "✅ Healthy" : "❌ Unhealthy"));
            
            // Check replicas
            boolean replica1Healthy = isReplicaHealthy(REPLICA1_DB_URL);
            System.out.println("Replica 1: " + (replica1Healthy ? "✅ Healthy" : "❌ Unhealthy"));
            
            boolean replica2Healthy = isReplicaHealthy(REPLICA2_DB_URL);
            System.out.println("Replica 2: " + (replica2Healthy ? "✅ Healthy" : "❌ Unhealthy"));
            
            // Simple decision logic
            if (!primaryHealthy && (replica1Healthy || replica2Healthy)) {
                System.out.println("⚠️ Primary database failure detected!");
                System.out.println("Manual failover required to a healthy replica");
            }
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Replication lag monitoring
     */
    static class ReplicationLagMonitoring {
        
        public void checkReplicationLag() {
            System.out.println("\n=== Replication Lag Monitoring ===");
            
            try {
                // Get primary position
                String primaryPosition = getPrimaryPosition();
                System.out.println("Primary WAL position: " + primaryPosition);
                
                // Check replica positions
                checkReplicaLag("Replica 1", REPLICA1_DB_URL, primaryPosition);
                checkReplicaLag("Replica 2", REPLICA2_DB_URL, primaryPosition);
                
            } catch (SQLException e) {
                System.err.println("Error checking replication lag: " + e.getMessage());
            }
        }
        
        private String getPrimaryPosition() throws SQLException {
            try (Connection conn = DriverManager.getConnection(PRIMARY_DB_URL, USER, PASS)) {
                PreparedStatement pstmt = conn.prepareStatement("SELECT pg_current_wal_lsn()");
                ResultSet rs = pstmt.executeQuery();
                if (rs.next()) {
                    return rs.getString(1);
                }
            }
            return "unknown";
        }
        
        private void checkReplicaLag(String replicaName, String replicaUrl, String primaryPosition) {
            try (Connection conn = DriverManager.getConnection(replicaUrl, USER, PASS)) {
                // Get replica position
                PreparedStatement pstmt = conn.prepareStatement("SELECT pg_last_wal_replay_lsn()");
                ResultSet rs = pstmt.executeQuery();
                
                if (rs.next()) {
                    String replicaPosition = rs.getString(1);
                    
                    // Get lag in bytes
                    pstmt = conn.prepareStatement("SELECT pg_wal_lsn_diff(?, ?)");
                    pstmt.setString(1, primaryPosition);
                    pstmt.setString(2, replicaPosition);
                    rs = pstmt.executeQuery();
                    
                    if (rs.next()) {
                        long lagBytes = rs.getLong(1);
                        double lagMB = lagBytes / 1024.0 / 1024.0;
                        
                        String status;
                        if (lagMB < 10) {
                            status = "✅ Good";
                        } else if (lagMB < 50) {
                            status = "⚠️ Warning";
                        } else {
                            status = "❌ Critical";
                        }
                        
                        System.out.printf("%s: %.2f MB behind primary %s%n", 
                            replicaName, lagMB, status);
                    }
                }
            } catch (SQLException e) {
                System.err.println(replicaName + " lag check failed: " + e.getMessage());
            }
        }
    }
    
    /**
     * 🔴 ADVANCED: Automated failover orchestrator
     */
    static class FailoverOrchestrator {
        
        private static final int MAX_FAILOVER_ATTEMPTS = 3;
        private static final int HEALTH_CHECK_INTERVAL_MS = 5000;
        
        private String currentPrimary = PRIMARY_DB_URL;
        private List<String> replicas = Arrays.asList(REPLICA1_DB_URL, REPLICA2_DB_URL);
        private Map<String, String> serverNames = new HashMap<>();
        
        public FailoverOrchestrator() {
            serverNames.put(PRIMARY_DB_URL, "Primary");
            serverNames.put(REPLICA1_DB_URL, "Replica 1");
            serverNames.put(REPLICA2_DB_URL, "Replica 2");
        }
        
        public void startMonitoring() {
            System.out.println("\n=== Automated Failover Orchestrator ===");
            System.out.println("Starting health checks...");
            
            ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
            scheduler.scheduleAtFixedRate(this::performHealthCheck, 0, HEALTH_CHECK_INTERVAL_MS, TimeUnit.MILLISECONDS);
            
            // For demonstration, we'll run for a short time
            try {
                Thread.sleep(2000);
                
                // Simulate primary failure
                System.out.println("\n⚠️ Simulating primary database failure...");
                currentPrimary = null;
                
                Thread.sleep(HEALTH_CHECK_INTERVAL_MS + 1000);
                
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                scheduler.shutdown();
            }
        }
        
        private void performHealthCheck() {
            System.out.println("\nPerforming health check...");
            
            // Check primary health
            boolean primaryHealthy = false;
            if (currentPrimary != null) {
                primaryHealthy = checkServerHealth(currentPrimary);
                System.out.println(serverNames.get(currentPrimary) + ": " + 
                    (primaryHealthy ? "✅ Healthy" : "❌ Unhealthy"));
            } else {
                System.out.println("No current primary!");
            }
            
            // Check replica health
            Map<String, Boolean> replicaHealth = new HashMap<>();
            for (String replica : replicas) {
                boolean healthy = checkServerHealth(replica);
                replicaHealth.put(replica, healthy);
                System.out.println(serverNames.get(replica) + ": " + 
                    (healthy ? "✅ Healthy" : "❌ Unhealthy"));
            }
            
            // Handle primary failure
            if (!primaryHealthy) {
                handlePrimaryFailure(replicaHealth);
            }
        }
        
        private boolean checkServerHealth(String serverUrl) {
            // In a real implementation, this would:
            // 1. Check basic connectivity
            // 2. Run a simple query
            // 3. Check replication status
            // 4. Check system metrics
            
            // For demonstration, we'll simulate health checks
            if (currentPrimary == null && serverUrl.equals(PRIMARY_DB_URL)) {
                return false;
            }
            
            return true;
        }
        
        private void handlePrimaryFailure(Map<String, Boolean> replicaHealth) {
            System.out.println("\n⚠️ Primary database failure detected!");
            System.out.println("Initiating failover procedure...");
            
            // Find best replica to promote
            String bestReplica = selectBestReplica(replicaHealth);
            
            if (bestReplica != null) {
                System.out.println("Selected " + serverNames.get(bestReplica) + " for promotion");
                
                try {
                    // Promote replica to primary
                    promoteReplica(bestReplica);
                    
                    // Update configuration
                    currentPrimary = bestReplica;
                    replicas.remove(bestReplica);
                    
                    System.out.println("✅ Failover completed successfully");
                    System.out.println("New primary: " + serverNames.get(currentPrimary));
                    
                } catch (Exception e) {
                    System.err.println("❌ Failover failed: " + e.getMessage());
                }
            } else {
                System.err.println("❌ No healthy replicas available for failover!");
                System.err.println("Manual intervention required");
            }
        }
        
        private String selectBestReplica(Map<String, Boolean> replicaHealth) {
            // Find healthy replicas
            List<String> healthyReplicas = new ArrayList<>();
            for (Map.Entry<String, Boolean> entry : replicaHealth.entrySet()) {
                if (entry.getValue()) {
                    healthyReplicas.add(entry.getKey());
                }
            }
            
            if (healthyReplicas.isEmpty()) {
                return null;
            }
            
            // In a real implementation, we would:
            // 1. Check replication lag
            // 2. Check server load
            // 3. Check data freshness
            // 4. Consider geographic location
            
            // For demonstration, we'll take the first healthy replica
            return healthyReplicas.get(0);
        }
        
        private void promoteReplica(String replicaUrl) {
            System.out.println("Promoting " + serverNames.get(replicaUrl) + " to primary...");
            
            // In a real implementation, this would:
            // 1. Run pg_promote() or touch trigger file
            // 2. Wait for promotion to complete
            // 3. Verify new primary is accepting writes
            // 4. Reconfigure other replicas to follow new primary
            // 5. Update connection pools and load balancers
            
            System.out.println("Promotion completed");
        }
    }
    
    /**
     * 🔴 ADVANCED: Failover with fencing
     */
    static class FencedFailover {
        
        public void demonstrateFencing() {
            System.out.println("\n=== Fenced Failover ===");
            
            // Step 1: Detect primary failure
            System.out.println("\nStep 1: Detect primary failure");
            System.out.println("  ❌ Primary database not responding");
            
            // Step 2: Fence off old primary
            System.out.println("\nStep 2: Fence off old primary");
            fenceOldPrimary();
            
            // Step 3: Promote new primary
            System.out.println("\nStep 3: Promote new primary");
            promoteNewPrimary();
            
            // Step 4: Reconfigure system
            System.out.println("\nStep 4: Reconfigure system");
            reconfigureSystem();
            
            // Step 5: Handle old primary recovery
            System.out.println("\nStep 5: Handle old primary recovery");
            handleOldPrimaryRecovery();
            
            System.out.println("\n✅ Fenced failover completed");
        }
        
        private void fenceOldPrimary() {
            System.out.println("  Applying fencing mechanisms:");
            System.out.println("  ✅ Network isolation: Updated firewall rules to block database port");
            System.out.println("  ✅ Storage fencing: Revoked access to shared storage");
            System.out.println("  ✅ Quorum-based fencing: Removed from cluster quorum");
            System.out.println("  ✅ STONITH (Shoot The Other Node In The Head): Forced server restart");
        }
        
        private void promoteNewPrimary() {
            System.out.println("  Promoting replica to new primary:");
            System.out.println("  ✅ Verified replica is up-to-date");
            System.out.println("  ✅ Executed promotion command");
            System.out.println("  ✅ Verified new primary is accepting writes");
        }
        
        private void reconfigureSystem() {
            System.out.println("  Reconfiguring system components:");
            System.out.println("  ✅ Updated connection pools to point to new primary");
            System.out.println("  ✅ Updated load balancers");
            System.out.println("  ✅ Reconfigured remaining replicas to follow new primary");
            System.out.println("  ✅ Updated monitoring system");
        }
        
        private void handleOldPrimaryRecovery() {
            System.out.println("  Handling old primary recovery:");
            System.out.println("  ✅ Detected old primary is back online");
            System.out.println("  ✅ Configured as replica of new primary");
            System.out.println("  ✅ Started replication to catch up with new primary");
            System.out.println("  ✅ Added to replica pool once caught up");
        }
    }
    
    /**
     * 🔴 ADVANCED: Multi-region failover
     */
    static class MultiRegionFailover {
        
        public void demonstrateMultiRegionFailover() {
            System.out.println("\n=== Multi-Region Failover ===");
            
            // Step 1: Detect region failure
            System.out.println("\nStep 1: Detect region failure");
            System.out.println("  ❌ Region us-east-1 experiencing outage");
            System.out.println("  ❌ Primary database in us-east-1 unreachable");
            
            // Step 2: Activate disaster recovery plan
            System.out.println("\nStep 2: Activate disaster recovery plan");
            System.out.println("  ✅ DR plan activated for region failure");
            
            // Step 3: Promote cross-region replica
            System.out.println("\nStep 3: Promote cross-region replica");
            promoteRegionalReplica();
            
            // Step 4: Reconfigure global routing
            System.out.println("\nStep 4: Reconfigure global routing");
            reconfigureGlobalRouting();
            
            // Step 5: Handle region recovery
            System.out.println("\nStep 5: Handle region recovery");
            handleRegionRecovery();
            
            System.out.println("\n✅ Multi-region failover completed");
        }
        
        private void promoteRegionalReplica() {
            System.out.println("  Promoting us-west-2 replica to new primary:");
            System.out.println("  ✅ Verified replica is sufficiently up-to-date");
            System.out.println("  ✅ Executed promotion command");
            System.out.println("  ✅ Verified new primary is accepting writes");
            System.out.println("  ✅ Established new replication topology");
        }
        
        private void reconfigureGlobalRouting() {
            System.out.println("  Reconfiguring global routing:");
            System.out.println("  ✅ Updated DNS entries to point to us-west-2");
            System.out.println("  ✅ Updated global load balancers");
            System.out.println("  ✅ Updated application configuration");
            System.out.println("  ✅ Notified dependent services");
        }
        
        private void handleRegionRecovery() {
            System.out.println("  Handling us-east-1 region recovery:");
            System.out.println("  ✅ Detected region is back online");
            System.out.println("  ✅ Rebuilt database servers in region");
            System.out.println("  ✅ Configured as replicas of new primary");
            System.out.println("  ✅ Started replication to catch up");
            System.out.println("  ✅ Added to regional replica pool");
        }
    }
    
    /**
     * Main demonstration
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Automated Failover Examples           ║");
        System.out.println("╚════════════════════════════════════════╝");
        
        try {
            // Simple failover detection
            SimpleFailoverDetection simple = new SimpleFailoverDetection();
            simple.monitorDatabases();
            
            // Replication lag monitoring
            ReplicationLagMonitoring lagMonitor = new ReplicationLagMonitoring();
            lagMonitor.checkReplicationLag();
            
            // Automated failover orchestrator
            FailoverOrchestrator orchestrator = new FailoverOrchestrator();
            orchestrator.startMonitoring();
            
            // Fenced failover
            FencedFailover fenced = new FencedFailover();
            fenced.demonstrateFencing();
            
            // Multi-region failover
            MultiRegionFailover multiRegion = new MultiRegionFailover();
            multiRegion.demonstrateMultiRegionFailover();
            
            System.out.println("\n✅ All automated failover examples completed!");
            
        } catch (Exception e) {
            System.err.println("❌ Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
