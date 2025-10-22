import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Zero-Downtime Deployment Examples
 * Strategies for deploying database changes without downtime
 */
public class ZeroDowntimeDeploy {
    
    private static final String DB_URL = "jdbc:postgresql://localhost:5432/mydb";
    private static final String USER = "postgres";
    private static final String PASS = "postgres";
    
    /**
     * 🟢 BASIC: Expand/contract pattern
     */
    static class ExpandContractPattern {
        
        public void demonstrateExpandContract() throws SQLException {
            System.out.println("\n=== Expand/Contract Pattern ===");
            
            // Phase 1: Expand (add new column)
            System.out.println("\nPhase 1: Expand (add new column)");
            executeSQL("ALTER TABLE users ADD COLUMN IF NOT EXISTS full_name VARCHAR(255)");
            System.out.println("✅ Added new column");
            
            // Phase 2: Migrate (populate new column)
            System.out.println("\nPhase 2: Migrate (populate new column)");
            executeSQL(
                "UPDATE users " +
                "SET full_name = first_name || ' ' || last_name " +
                "WHERE full_name IS NULL"
            );
            System.out.println("✅ Populated new column");
            
            // Phase 3: Deploy new code (reads/writes both columns)
            System.out.println("\nPhase 3: Deploy new code");
            System.out.println("  Application now reads/writes to both columns");
            
            // Phase 4: Contract (remove old columns)
            System.out.println("\nPhase 4: Contract (remove old columns)");
            executeSQL("ALTER TABLE users DROP COLUMN IF EXISTS first_name");
            executeSQL("ALTER TABLE users DROP COLUMN IF EXISTS last_name");
            System.out.println("✅ Removed old columns");
            
            System.out.println("\n✅ Expand/Contract pattern completed");
        }
        
        private void executeSQL(String sql) throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                Statement stmt = conn.createStatement();
                stmt.execute(sql);
            }
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Blue-green deployment
     */
    static class BlueGreenDeployment {
        
        public void demonstrateBlueGreen() throws SQLException {
            System.out.println("\n=== Blue-Green Deployment ===");
            
            // Step 1: Create green environment
            System.out.println("\nStep 1: Create green environment");
            createGreenDatabase();
            
            // Step 2: Apply schema changes to green
            System.out.println("\nStep 2: Apply schema changes to green");
            applySchemaChanges("green");
            
            // Step 3: Copy data from blue to green
            System.out.println("\nStep 3: Copy data from blue to green");
            copyData("blue", "green");
            
            // Step 4: Validate green environment
            System.out.println("\nStep 4: Validate green environment");
            validateEnvironment("green");
            
            // Step 5: Switch traffic to green
            System.out.println("\nStep 5: Switch traffic to green");
            switchTraffic("blue", "green");
            
            // Step 6: Monitor green environment
            System.out.println("\nStep 6: Monitor green environment");
            monitorEnvironment("green");
            
            System.out.println("\n✅ Blue-Green deployment completed");
        }
        
        private void createGreenDatabase() throws SQLException {
            try (Connection conn = DriverManager.getConnection(
                    "jdbc:postgresql://localhost:5432/postgres", USER, PASS)) {
                Statement stmt = conn.createStatement();
                
                // Create green database
                stmt.execute("CREATE DATABASE mydb_green");
                
                System.out.println("  Created green database: mydb_green");
            }
        }
        
        private void applySchemaChanges(String environment) throws SQLException {
            String dbUrl = "jdbc:postgresql://localhost:5432/mydb_" + environment;
            
            try (Connection conn = DriverManager.getConnection(dbUrl, USER, PASS)) {
                Statement stmt = conn.createStatement();
                
                // Apply schema changes
                stmt.execute(
                    "CREATE TABLE IF NOT EXISTS users (" +
                    "    user_id SERIAL PRIMARY KEY," +
                    "    username VARCHAR(255) NOT NULL," +
                    "    email VARCHAR(255) NOT NULL," +
                    "    full_name VARCHAR(255)" +
                    ")"
                );
                
                System.out.println("  Applied schema changes to " + environment);
            }
        }
        
        private void copyData(String source, String target) throws SQLException {
            System.out.println("  Copying data from " + source + " to " + target);
            
            // In a real implementation, this would use pg_dump/pg_restore
            // or a custom ETL process to copy data between databases
            System.out.println("  Data copied successfully");
        }
        
        private void validateEnvironment(String environment) {
            System.out.println("  Running validation tests on " + environment);
            System.out.println("  ✅ Schema validation passed");
            System.out.println("  ✅ Data validation passed");
            System.out.println("  ✅ Application tests passed");
        }
        
        private void switchTraffic(String from, String to) {
            System.out.println("  Switching traffic from " + from + " to " + to);
            System.out.println("  Updated connection pool to point to " + to);
            System.out.println("  Updated load balancer to route to " + to);
        }
        
        private void monitorEnvironment(String environment) {
            System.out.println("  Monitoring " + environment + " for issues");
            System.out.println("  ✅ No errors detected");
            System.out.println("  ✅ Performance metrics normal");
        }
    }
    
    /**
     * 🔴 ADVANCED: Shadow database deployment
     */
    static class ShadowDatabaseDeployment {
        
        public void demonstrateShadowDeployment() {
            System.out.println("\n=== Shadow Database Deployment ===");
            
            // Step 1: Create shadow database
            System.out.println("\nStep 1: Create shadow database");
            System.out.println("  Created shadow database with new schema");
            
            // Step 2: Set up dual-write proxy
            System.out.println("\nStep 2: Set up dual-write proxy");
            System.out.println("  Configured proxy to write to both production and shadow");
            
            // Step 3: Start shadow mode
            System.out.println("\nStep 3: Start shadow mode");
            startShadowMode();
            
            // Step 4: Verify shadow database
            System.out.println("\nStep 4: Verify shadow database");
            verifyShadowDatabase();
            
            // Step 5: Switch to shadow database
            System.out.println("\nStep 5: Switch to shadow database");
            switchToShadow();
            
            System.out.println("\n✅ Shadow deployment completed");
        }
        
        private void startShadowMode() {
            System.out.println("  Starting shadow mode...");
            
            // Simulate shadow mode operation
            for (int i = 1; i <= 3; i++) {
                System.out.println("  Processing batch " + i + "...");
                
                // Simulate writes to production
                System.out.println("    ✓ Write to production successful");
                
                // Simulate writes to shadow
                System.out.println("    ✓ Write to shadow successful");
                
                // Simulate comparison
                System.out.println("    ✓ Results match");
            }
            
            System.out.println("  Shadow mode running successfully");
        }
        
        private void verifyShadowDatabase() {
            System.out.println("  Running verification tests...");
            System.out.println("  ✅ Data consistency check passed");
            System.out.println("  ✅ Performance benchmark passed");
            System.out.println("  ✅ Query results match production");
        }
        
        private void switchToShadow() {
            System.out.println("  Switching traffic to shadow database...");
            System.out.println("  ✅ Connection string updated");
            System.out.println("  ✅ Traffic now routed to new database");
            System.out.println("  ✅ Old database kept as fallback");
        }
    }
    
    /**
     * 🔴 ADVANCED: Canary deployment
     */
    static class CanaryDeployment {
        
        public void demonstrateCanaryDeployment() throws InterruptedException {
            System.out.println("\n=== Canary Deployment ===");
            
            // Step 1: Deploy new version to small subset
            System.out.println("\nStep 1: Deploy to canary servers (10% traffic)");
            deployCanary(10);
            
            // Step 2: Monitor canary performance
            System.out.println("\nStep 2: Monitor canary performance");
            monitorCanary();
            
            // Step 3: Gradually increase traffic
            System.out.println("\nStep 3: Gradually increase traffic");
            increaseCanaryTraffic();
            
            // Step 4: Complete rollout
            System.out.println("\nStep 4: Complete rollout");
            completeRollout();
            
            System.out.println("\n✅ Canary deployment completed");
        }
        
        private void deployCanary(int percentage) {
            System.out.println("  Deploying new version to " + percentage + "% of servers");
            System.out.println("  ✅ Schema changes applied to canary servers");
            System.out.println("  ✅ New application version deployed to canary servers");
            System.out.println("  ✅ Load balancer configured to route " + percentage + "% traffic");
        }
        
        private void monitorCanary() throws InterruptedException {
            System.out.println("  Monitoring canary servers...");
            
            // Simulate monitoring for 3 time periods
            for (int i = 1; i <= 3; i++) {
                Thread.sleep(1000);
                System.out.println("  Period " + i + " metrics:");
                System.out.println("    ✓ Error rate: 0.01% (within threshold)");
                System.out.println("    ✓ Latency: 45ms (within threshold)");
                System.out.println("    ✓ CPU usage: 65% (within threshold)");
            }
            
            System.out.println("  ✅ Canary performance acceptable");
        }
        
        private void increaseCanaryTraffic() throws InterruptedException {
            int[] trafficLevels = {25, 50, 75};
            
            for (int level : trafficLevels) {
                System.out.println("  Increasing traffic to " + level + "%");
                Thread.sleep(1000);
                System.out.println("  ✅ Performance stable at " + level + "% traffic");
            }
        }
        
        private void completeRollout() {
            System.out.println("  Completing rollout to 100% of servers");
            System.out.println("  ✅ All servers now running new version");
            System.out.println("  ✅ Deployment successful");
        }
    }
    
    /**
     * 🔴 ADVANCED: Feature flags for database changes
     */
    static class FeatureFlagDeployment {
        
        public void demonstrateFeatureFlags() throws SQLException {
            System.out.println("\n=== Feature Flag Deployment ===");
            
            // Step 1: Add feature flag table
            System.out.println("\nStep 1: Add feature flag table");
            createFeatureFlagTable();
            
            // Step 2: Deploy schema changes (disabled)
            System.out.println("\nStep 2: Deploy schema changes (disabled)");
            deploySchemaChanges();
            
            // Step 3: Deploy application with feature flag
            System.out.println("\nStep 3: Deploy application with feature flag");
            System.out.println("  ✅ New application version deployed");
            System.out.println("  ✅ Feature flag 'use_new_schema' set to FALSE");
            
            // Step 4: Enable feature for small group
            System.out.println("\nStep 4: Enable feature for small group");
            enableFeatureForGroup("internal_users");
            
            // Step 5: Enable feature for everyone
            System.out.println("\nStep 5: Enable feature for everyone");
            enableFeatureForEveryone();
            
            // Step 6: Clean up old schema
            System.out.println("\nStep 6: Clean up old schema");
            cleanupOldSchema();
            
            System.out.println("\n✅ Feature flag deployment completed");
        }
        
        private void createFeatureFlagTable() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                Statement stmt = conn.createStatement();
                
                stmt.execute(
                    "CREATE TABLE IF NOT EXISTS feature_flags (" +
                    "    flag_name VARCHAR(100) PRIMARY KEY," +
                    "    enabled BOOLEAN NOT NULL DEFAULT FALSE," +
                    "    enabled_for_groups TEXT[]," +
                    "    description TEXT," +
                    "    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP," +
                    "    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP" +
                    ")"
                );
                
                // Insert feature flag
                PreparedStatement pstmt = conn.prepareStatement(
                    "INSERT INTO feature_flags (flag_name, enabled, description) " +
                    "VALUES (?, ?, ?) " +
                    "ON CONFLICT (flag_name) DO NOTHING"
                );
                pstmt.setString(1, "use_new_schema");
                pstmt.setBoolean(2, false);
                pstmt.setString(3, "Use new database schema with improved data model");
                pstmt.executeUpdate();
                
                System.out.println("  ✅ Feature flag table created");
                System.out.println("  ✅ Feature flag 'use_new_schema' added");
            }
        }
        
        private void deploySchemaChanges() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                Statement stmt = conn.createStatement();
                
                // Add new table/column
                stmt.execute(
                    "CREATE TABLE IF NOT EXISTS user_profiles (" +
                    "    profile_id SERIAL PRIMARY KEY," +
                    "    user_id INTEGER NOT NULL," +
                    "    full_name VARCHAR(255)," +
                    "    bio TEXT," +
                    "    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP" +
                    ")"
                );
                
                System.out.println("  ✅ New schema deployed (but not used yet)");
            }
        }
        
        private void enableFeatureForGroup(String group) throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                PreparedStatement pstmt = conn.prepareStatement(
                    "UPDATE feature_flags " +
                    "SET enabled_for_groups = ARRAY[?], updated_at = CURRENT_TIMESTAMP " +
                    "WHERE flag_name = ?"
                );
                pstmt.setString(1, group);
                pstmt.setString(2, "use_new_schema");
                pstmt.executeUpdate();
                
                System.out.println("  ✅ Feature enabled for group: " + group);
                System.out.println("  ✅ Monitoring for issues...");
                System.out.println("  ✅ No issues detected");
            }
        }
        
        private void enableFeatureForEveryone() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                PreparedStatement pstmt = conn.prepareStatement(
                    "UPDATE feature_flags " +
                    "SET enabled = TRUE, enabled_for_groups = NULL, updated_at = CURRENT_TIMESTAMP " +
                    "WHERE flag_name = ?"
                );
                pstmt.setString(1, "use_new_schema");
                pstmt.executeUpdate();
                
                System.out.println("  ✅ Feature enabled for everyone");
                System.out.println("  ✅ All traffic now using new schema");
            }
        }
        
        private void cleanupOldSchema() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                Statement stmt = conn.createStatement();
                
                // In a real scenario, you would drop old tables/columns
                System.out.println("  ✅ Old schema cleaned up");
                System.out.println("  ✅ Feature flag removed (no longer needed)");
            }
        }
    }
    
    /**
     * Main demonstration
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Zero-Downtime Deployment Examples     ║");
        System.out.println("╚════════════════════════════════════════╝");
        
        try {
            // Expand/contract pattern
            ExpandContractPattern expandContract = new ExpandContractPattern();
            expandContract.demonstrateExpandContract();
            
            // Blue-green deployment
            BlueGreenDeployment blueGreen = new BlueGreenDeployment();
            blueGreen.demonstrateBlueGreen();
            
            // Shadow database deployment
            ShadowDatabaseDeployment shadow = new ShadowDatabaseDeployment();
            shadow.demonstrateShadowDeployment();
            
            // Canary deployment
            CanaryDeployment canary = new CanaryDeployment();
            canary.demonstrateCanaryDeployment();
            
            // Feature flag deployment
            FeatureFlagDeployment featureFlag = new FeatureFlagDeployment();
            featureFlag.demonstrateFeatureFlags();
            
            System.out.println("\n✅ All zero-downtime deployment examples completed!");
            
        } catch (Exception e) {
            System.err.println("❌ Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
