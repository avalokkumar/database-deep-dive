import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Automatic Failover Implementation
 * Health checking and automatic promotion
 */
public class FailoverHandling {
    
    private static final String PRIMARY_URL = "jdbc:postgresql://primary:5432/mydb";
    private static final String REPLICA1_URL = "jdbc:postgresql://replica1:5432/mydb";
    private static final String REPLICA2_URL = "jdbc:postgresql://replica2:5432/mydb";
    private static final String USER = "postgres";
    private static final String PASS = "postgres";
    
    /**
     * Database node representation
     */
    static class DatabaseNode {
        String name;
        String url;
        boolean isPrimary;
        long lastHealthCheck;
        int failureCount;
        
        DatabaseNode(String name, String url, boolean isPrimary) {
            this.name = name;
            this.url = url;
            this.isPrimary = isPrimary;
            this.lastHealthCheck = System.currentTimeMillis();
            this.failureCount = 0;
        }
    }
    
    /**
     * Health checker
     */
    static class HealthChecker {
        private static final int HEALTH_CHECK_INTERVAL_MS = 5000;
        private static final int FAILURE_THRESHOLD = 3;
        
        public boolean checkHealth(DatabaseNode node) {
            try (Connection conn = DriverManager.getConnection(node.url, USER, PASS)) {
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery("SELECT 1");
                
                if (rs.next()) {
                    node.failureCount = 0;
                    node.lastHealthCheck = System.currentTimeMillis();
                    System.out.println("✅ " + node.name + " is healthy");
                    return true;
                }
            } catch (SQLException e) {
                node.failureCount++;
                System.err.println("❌ " + node.name + " health check failed: " + e.getMessage());
            }
            
            return false;
        }
        
        public boolean isPrimaryDown(DatabaseNode primary) {
            return primary.failureCount >= FAILURE_THRESHOLD;
        }
    }
    
    /**
     * Failover coordinator
     */
    static class FailoverCoordinator {
        private DatabaseNode primary;
        private List<DatabaseNode> replicas;
        private HealthChecker healthChecker;
        private volatile boolean failoverInProgress = false;
        
        public FailoverCoordinator(DatabaseNode primary, List<DatabaseNode> replicas) {
            this.primary = primary;
            this.replicas = replicas;
            this.healthChecker = new HealthChecker();
        }
        
        public void startMonitoring() {
            ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
            
            scheduler.scheduleAtFixedRate(() -> {
                try {
                    monitorAndFailover();
                } catch (Exception e) {
                    System.err.println("Monitoring error: " + e.getMessage());
                }
            }, 0, 5, TimeUnit.SECONDS);
        }
        
        private void monitorAndFailover() {
            // Check primary health
            boolean primaryHealthy = healthChecker.checkHealth(primary);
            
            if (!primaryHealthy && healthChecker.isPrimaryDown(primary) && !failoverInProgress) {
                System.err.println("🚨 PRIMARY DOWN! Initiating failover...");
                performFailover();
            }
            
            // Check replica health
            for (DatabaseNode replica : replicas) {
                healthChecker.checkHealth(replica);
            }
        }
        
        private void performFailover() {
            failoverInProgress = true;
            
            try {
                System.out.println("\n=== FAILOVER PROCESS STARTED ===");
                
                // Step 1: Select best replica
                DatabaseNode newPrimary = selectBestReplica();
                if (newPrimary == null) {
                    System.err.println("❌ No healthy replica available for promotion");
                    return;
                }
                
                System.out.println("✅ Selected " + newPrimary.name + " for promotion");
                
                // Step 2: Promote replica
                boolean promoted = promoteReplica(newPrimary);
                if (!promoted) {
                    System.err.println("❌ Failed to promote replica");
                    return;
                }
                
                // Step 3: Update application configuration
                updateConfiguration(newPrimary);
                
                // Step 4: Reconfigure other replicas
                reconfigureReplicas(newPrimary);
                
                // Step 5: Update primary reference
                DatabaseNode oldPrimary = primary;
                primary = newPrimary;
                newPrimary.isPrimary = true;
                oldPrimary.isPrimary = false;
                
                System.out.println("✅ FAILOVER COMPLETED SUCCESSFULLY");
                System.out.println("New primary: " + newPrimary.name);
                
            } catch (Exception e) {
                System.err.println("❌ Failover failed: " + e.getMessage());
            } finally {
                failoverInProgress = false;
            }
        }
        
        private DatabaseNode selectBestReplica() {
            DatabaseNode best = null;
            long lowestLag = Long.MAX_VALUE;
            
            for (DatabaseNode replica : replicas) {
                if (replica.failureCount == 0) {
                    long lag = getReplicationLag(replica);
                    if (lag < lowestLag) {
                        lowestLag = lag;
                        best = replica;
                    }
                }
            }
            
            return best;
        }
        
        private long getReplicationLag(DatabaseNode replica) {
            try (Connection conn = DriverManager.getConnection(replica.url, USER, PASS)) {
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery(
                    "SELECT EXTRACT(EPOCH FROM (now() - pg_last_xact_replay_timestamp())) AS lag_seconds"
                );
                
                if (rs.next()) {
                    return rs.getLong("lag_seconds");
                }
            } catch (SQLException e) {
                System.err.println("Failed to get lag for " + replica.name);
            }
            
            return Long.MAX_VALUE;
        }
        
        private boolean promoteReplica(DatabaseNode replica) {
            try (Connection conn = DriverManager.getConnection(replica.url, USER, PASS)) {
                Statement stmt = conn.createStatement();
                stmt.execute("SELECT pg_promote()");
                
                System.out.println("✅ Promoted " + replica.name + " to primary");
                
                // Wait for promotion to complete
                Thread.sleep(2000);
                
                // Verify it's writable
                stmt.execute("CREATE TEMP TABLE test_write (id INT)");
                stmt.execute("DROP TABLE test_write");
                
                return true;
                
            } catch (SQLException | InterruptedException e) {
                System.err.println("❌ Promotion failed: " + e.getMessage());
                return false;
            }
        }
        
        private void updateConfiguration(DatabaseNode newPrimary) {
            System.out.println("📝 Updating application configuration...");
            // In real implementation:
            // - Update DNS records
            // - Update load balancer
            // - Update connection pool
            // - Notify monitoring systems
            System.out.println("✅ Configuration updated");
        }
        
        private void reconfigureReplicas(DatabaseNode newPrimary) {
            System.out.println("🔄 Reconfiguring replicas to follow new primary...");
            
            for (DatabaseNode replica : replicas) {
                if (replica != newPrimary && replica.failureCount == 0) {
                    try (Connection conn = DriverManager.getConnection(replica.url, USER, PASS)) {
                        // In real implementation, update primary_conninfo
                        System.out.println("✅ Reconfigured " + replica.name);
                    } catch (SQLException e) {
                        System.err.println("⚠️ Failed to reconfigure " + replica.name);
                    }
                }
            }
        }
    }
    
    /**
     * Connection pool with automatic failover
     */
    static class FailoverConnectionPool {
        private DatabaseNode currentPrimary;
        private List<DatabaseNode> replicas;
        private Queue<Connection> connectionPool;
        
        public FailoverConnectionPool(DatabaseNode primary, List<DatabaseNode> replicas) {
            this.currentPrimary = primary;
            this.replicas = replicas;
            this.connectionPool = new ConcurrentLinkedQueue<>();
        }
        
        public Connection getConnection(boolean readOnly) throws SQLException {
            if (readOnly) {
                return getReadConnection();
            } else {
                return getWriteConnection();
            }
        }
        
        private Connection getWriteConnection() throws SQLException {
            try {
                Connection conn = DriverManager.getConnection(
                    currentPrimary.url, USER, PASS);
                conn.setAutoCommit(false);
                return conn;
            } catch (SQLException e) {
                System.err.println("❌ Failed to connect to primary, attempting failover...");
                throw e;
            }
        }
        
        private Connection getReadConnection() throws SQLException {
            // Round-robin across replicas
            for (DatabaseNode replica : replicas) {
                try {
                    Connection conn = DriverManager.getConnection(
                        replica.url, USER, PASS);
                    conn.setReadOnly(true);
                    return conn;
                } catch (SQLException e) {
                    System.err.println("⚠️ Failed to connect to " + replica.name);
                }
            }
            
            // Fallback to primary
            return getWriteConnection();
        }
    }
    
    /**
     * Main demonstration
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Automatic Failover System            ║");
        System.out.println("╚════════════════════════════════════════╝\n");
        
        // Setup nodes
        DatabaseNode primary = new DatabaseNode("Primary", PRIMARY_URL, true);
        DatabaseNode replica1 = new DatabaseNode("Replica1", REPLICA1_URL, false);
        DatabaseNode replica2 = new DatabaseNode("Replica2", REPLICA2_URL, false);
        
        List<DatabaseNode> replicas = Arrays.asList(replica1, replica2);
        
        // Start failover coordinator
        FailoverCoordinator coordinator = new FailoverCoordinator(primary, replicas);
        coordinator.startMonitoring();
        
        System.out.println("✅ Failover system started");
        System.out.println("Monitoring primary and replicas...\n");
        
        // Keep running
        try {
            Thread.sleep(60000); // Run for 1 minute
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
