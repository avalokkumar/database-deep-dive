import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationInfoService;
import java.sql.*;

/**
 * Schema Migration Examples
 * Using Flyway for database migrations
 */
public class SchemaMigration {
    
    private static final String DB_URL = "jdbc:postgresql://localhost:5432/mydb";
    private static final String USER = "postgres";
    private static final String PASS = "postgres";
    
    /**
     * 🟢 BASIC: Simple Flyway migration
     */
    static class BasicMigration {
        
        public void runMigrations() {
            System.out.println("\n=== Running Basic Migrations ===");
            
            Flyway flyway = Flyway.configure()
                .dataSource(DB_URL, USER, PASS)
                .locations("classpath:db/migration")
                .load();
            
            // Run migrations
            int migrationsExecuted = flyway.migrate().migrationsExecuted;
            
            System.out.println("✅ Executed " + migrationsExecuted + " migrations");
        }
        
        public void showMigrationInfo() {
            Flyway flyway = Flyway.configure()
                .dataSource(DB_URL, USER, PASS)
                .load();
            
            MigrationInfoService info = flyway.info();
            
            System.out.println("\n=== Migration Status ===");
            for (MigrationInfo migration : info.all()) {
                System.out.printf("Version: %s, Description: %s, State: %s%n",
                    migration.getVersion(),
                    migration.getDescription(),
                    migration.getState()
                );
            }
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Migration with validation
     */
    static class MigrationWithValidation {
        
        public boolean validateAndMigrate() {
            System.out.println("\n=== Validating and Migrating ===");
            
            Flyway flyway = Flyway.configure()
                .dataSource(DB_URL, USER, PASS)
                .validateOnMigrate(true)
                .cleanDisabled(true)
                .load();
            
            try {
                // Validate migrations
                flyway.validate();
                System.out.println("✅ Validation passed");
                
                // Run migrations
                int count = flyway.migrate().migrationsExecuted;
                System.out.println("✅ Executed " + count + " migrations");
                
                return true;
                
            } catch (Exception e) {
                System.err.println("❌ Migration failed: " + e.getMessage());
                return false;
            }
        }
        
        public void repairMigrations() {
            System.out.println("\n=== Repairing Migrations ===");
            
            Flyway flyway = Flyway.configure()
                .dataSource(DB_URL, USER, PASS)
                .load();
            
            flyway.repair();
            System.out.println("✅ Migrations repaired");
        }
    }
    
    /**
     * 🔴 ADVANCED: Zero-downtime migrations
     */
    static class ZeroDowntimeMigration {
        
        public void demonstrateZeroDowntime() throws SQLException {
            System.out.println("\n=== Zero-Downtime Migration Strategy ===");
            
            // Phase 1: Add new column (nullable)
            System.out.println("\nPhase 1: Add new column (nullable)");
            executeSQL("ALTER TABLE users ADD COLUMN IF NOT EXISTS new_email VARCHAR(255)");
            System.out.println("✅ New column added");
            
            // Phase 2: Deploy application that writes to both columns
            System.out.println("\nPhase 2: Deploy dual-write application");
            System.out.println("  Application now writes to both old_email and new_email");
            
            // Phase 3: Backfill data
            System.out.println("\nPhase 3: Backfill existing data");
            backfillData();
            
            // Phase 4: Make new column NOT NULL
            System.out.println("\nPhase 4: Add NOT NULL constraint");
            executeSQL("ALTER TABLE users ALTER COLUMN new_email SET NOT NULL");
            System.out.println("✅ Constraint added");
            
            // Phase 5: Deploy application using only new column
            System.out.println("\nPhase 5: Deploy application using new column");
            System.out.println("  Application now uses only new_email");
            
            // Phase 6: Drop old column
            System.out.println("\nPhase 6: Drop old column");
            executeSQL("ALTER TABLE users DROP COLUMN IF EXISTS old_email");
            System.out.println("✅ Old column dropped");
            
            System.out.println("\n✅ Zero-downtime migration completed!");
        }
        
        private void backfillData() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                Statement stmt = conn.createStatement();
                
                int updated = stmt.executeUpdate(
                    "UPDATE users SET new_email = old_email WHERE new_email IS NULL"
                );
                
                System.out.println("  Backfilled " + updated + " rows");
            }
        }
        
        private void executeSQL(String sql) throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                Statement stmt = conn.createStatement();
                stmt.execute(sql);
            }
        }
    }
    
    /**
     * 🔴 ADVANCED: Migration rollback strategy
     */
    static class MigrationRollback {
        
        public void demonstrateRollback() {
            System.out.println("\n=== Migration Rollback ===");
            
            Flyway flyway = Flyway.configure()
                .dataSource(DB_URL, USER, PASS)
                .load();
            
            // Get current version
            MigrationInfoService info = flyway.info();
            MigrationInfo current = info.current();
            
            if (current != null) {
                System.out.println("Current version: " + current.getVersion());
                
                // In production, use undo migrations or manual rollback
                System.out.println("To rollback:");
                System.out.println("1. Create undo migration script");
                System.out.println("2. Test in staging environment");
                System.out.println("3. Execute rollback during maintenance window");
            }
        }
        
        public void createUndoMigration(String version) {
            System.out.println("\n=== Creating Undo Migration ===");
            System.out.println("Create file: U" + version + "__undo_description.sql");
            System.out.println("Content: Reverse operations from V" + version);
        }
    }
    
    /**
     * 🔴 ADVANCED: Migration monitoring
     */
    static class MigrationMonitoring {
        
        public void monitorMigrations() throws SQLException {
            System.out.println("\n=== Migration Monitoring ===");
            
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                Statement stmt = conn.createStatement();
                
                // Query Flyway schema history
                ResultSet rs = stmt.executeQuery(
                    "SELECT " +
                    "    installed_rank, " +
                    "    version, " +
                    "    description, " +
                    "    type, " +
                    "    script, " +
                    "    checksum, " +
                    "    installed_by, " +
                    "    installed_on, " +
                    "    execution_time, " +
                    "    success " +
                    "FROM flyway_schema_history " +
                    "ORDER BY installed_rank DESC " +
                    "LIMIT 10"
                );
                
                System.out.println("\nRecent Migrations:");
                System.out.println("-".repeat(100));
                
                while (rs.next()) {
                    System.out.printf("V%s: %s (by %s on %s) - %dms - %s%n",
                        rs.getString("version"),
                        rs.getString("description"),
                        rs.getString("installed_by"),
                        rs.getTimestamp("installed_on"),
                        rs.getInt("execution_time"),
                        rs.getBoolean("success") ? "✅ Success" : "❌ Failed"
                    );
                }
            }
        }
        
        public void checkMigrationHealth() throws SQLException {
            System.out.println("\n=== Migration Health Check ===");
            
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                Statement stmt = conn.createStatement();
                
                // Check for failed migrations
                ResultSet rs = stmt.executeQuery(
                    "SELECT COUNT(*) as failed_count " +
                    "FROM flyway_schema_history " +
                    "WHERE success = false"
                );
                
                if (rs.next()) {
                    int failedCount = rs.getInt("failed_count");
                    if (failedCount > 0) {
                        System.err.println("⚠️ Found " + failedCount + " failed migrations");
                    } else {
                        System.out.println("✅ All migrations successful");
                    }
                }
                
                // Check for pending migrations
                Flyway flyway = Flyway.configure()
                    .dataSource(DB_URL, USER, PASS)
                    .load();
                
                MigrationInfo[] pending = flyway.info().pending();
                if (pending.length > 0) {
                    System.out.println("⚠️ " + pending.length + " pending migrations");
                } else {
                    System.out.println("✅ No pending migrations");
                }
            }
        }
    }
    
    /**
     * Migration best practices
     */
    static class MigrationBestPractices {
        
        public void demonstrateBestPractices() {
            System.out.println("\n=== Migration Best Practices ===");
            
            System.out.println("\n1. Version Naming:");
            System.out.println("   V1__initial_schema.sql");
            System.out.println("   V2__add_users_table.sql");
            System.out.println("   V3__add_email_index.sql");
            
            System.out.println("\n2. Idempotent Migrations:");
            System.out.println("   CREATE TABLE IF NOT EXISTS users (...)");
            System.out.println("   ALTER TABLE users ADD COLUMN IF NOT EXISTS email VARCHAR(255)");
            
            System.out.println("\n3. Backward Compatible Changes:");
            System.out.println("   - Add columns as nullable first");
            System.out.println("   - Keep old columns during transition");
            System.out.println("   - Use feature flags for new code");
            
            System.out.println("\n4. Testing:");
            System.out.println("   - Test migrations on copy of production data");
            System.out.println("   - Measure migration time");
            System.out.println("   - Test rollback procedures");
            
            System.out.println("\n5. Monitoring:");
            System.out.println("   - Log migration execution");
            System.out.println("   - Alert on failures");
            System.out.println("   - Track migration duration");
        }
    }
    
    /**
     * Main demonstration
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Schema Migration Examples             ║");
        System.out.println("╚════════════════════════════════════════╝");
        
        try {
            // Basic migration
            BasicMigration basic = new BasicMigration();
            basic.runMigrations();
            basic.showMigrationInfo();
            
            // Migration with validation
            MigrationWithValidation validation = new MigrationWithValidation();
            validation.validateAndMigrate();
            
            // Zero-downtime migration
            ZeroDowntimeMigration zeroDowntime = new ZeroDowntimeMigration();
            zeroDowntime.demonstrateZeroDowntime();
            
            // Migration monitoring
            MigrationMonitoring monitoring = new MigrationMonitoring();
            monitoring.monitorMigrations();
            monitoring.checkMigrationHealth();
            
            // Best practices
            MigrationBestPractices bestPractices = new MigrationBestPractices();
            bestPractices.demonstrateBestPractices();
            
            System.out.println("\n✅ All schema migration examples completed!");
            
        } catch (Exception e) {
            System.err.println("❌ Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
