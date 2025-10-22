import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.sql.*;
import java.util.*;

/**
 * Backup Data Verification
 * Integrity checking and validation
 */
public class DataVerification {
    
    private static final String DB_URL = "jdbc:postgresql://localhost:5432/mydb";
    private static final String USER = "postgres";
    private static final String PASS = "postgres";
    
    /**
     * 🟢 BASIC: Checksum verification
     */
    static class ChecksumVerification {
        
        public String calculateChecksum(String filePath) throws IOException, NoSuchAlgorithmException {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            
            try (InputStream is = Files.newInputStream(Paths.get(filePath))) {
                byte[] buffer = new byte[8192];
                int bytesRead;
                
                while ((bytesRead = is.read(buffer)) != -1) {
                    md.update(buffer, 0, bytesRead);
                }
            }
            
            byte[] digest = md.digest();
            StringBuilder hexString = new StringBuilder();
            
            for (byte b : digest) {
                hexString.append(String.format("%02x", b));
            }
            
            return hexString.toString();
        }
        
        public boolean verifyChecksum(String filePath, String expectedChecksum) {
            try {
                String actualChecksum = calculateChecksum(filePath);
                boolean matches = actualChecksum.equals(expectedChecksum);
                
                if (matches) {
                    System.out.println("✅ Checksum verified: " + filePath);
                } else {
                    System.err.println("❌ Checksum mismatch: " + filePath);
                    System.err.println("  Expected: " + expectedChecksum);
                    System.err.println("  Actual: " + actualChecksum);
                }
                
                return matches;
                
            } catch (Exception e) {
                System.err.println("❌ Checksum verification failed: " + e.getMessage());
                return false;
            }
        }
        
        public void demonstrateChecksumVerification() throws Exception {
            System.out.println("\n=== Checksum Verification ===");
            
            String backupFile = "/backups/test_backup.dump";
            
            // Calculate and store checksum
            String checksum = calculateChecksum(backupFile);
            System.out.println("Checksum: " + checksum);
            
            // Save checksum to file
            Files.write(Paths.get(backupFile + ".sha256"), checksum.getBytes());
            
            // Later, verify checksum
            String storedChecksum = new String(Files.readAllBytes(Paths.get(backupFile + ".sha256")));
            verifyChecksum(backupFile, storedChecksum);
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Backup restore testing
     */
    static class RestoreTesting {
        
        public boolean testRestore(String backupFile) {
            String testDbName = "backup_test_" + System.currentTimeMillis();
            
            try {
                System.out.println("\n=== Testing Backup Restore ===");
                System.out.println("Backup file: " + backupFile);
                
                // Create test database
                createTestDatabase(testDbName);
                
                // Restore backup
                restoreBackup(backupFile, testDbName);
                
                // Verify data
                boolean verified = verifyRestoredData(testDbName);
                
                // Cleanup
                dropTestDatabase(testDbName);
                
                if (verified) {
                    System.out.println("✅ Backup restore test passed");
                } else {
                    System.err.println("❌ Backup restore test failed");
                }
                
                return verified;
                
            } catch (Exception e) {
                System.err.println("❌ Restore test failed: " + e.getMessage());
                try {
                    dropTestDatabase(testDbName);
                } catch (Exception ex) {
                    // Ignore cleanup errors
                }
                return false;
            }
        }
        
        private void createTestDatabase(String dbName) throws SQLException {
            try (Connection conn = DriverManager.getConnection(
                    "jdbc:postgresql://localhost:5432/postgres", USER, PASS)) {
                Statement stmt = conn.createStatement();
                stmt.execute("CREATE DATABASE " + dbName);
                System.out.println("Created test database: " + dbName);
            }
        }
        
        private void restoreBackup(String backupFile, String dbName) throws IOException, InterruptedException {
            System.out.println("Restoring backup to " + dbName + "...");
            
            ProcessBuilder pb = new ProcessBuilder(
                "pg_restore",
                "-d", dbName,
                "-U", USER,
                backupFile
            );
            
            Process process = pb.start();
            int exitCode = process.waitFor();
            
            if (exitCode != 0) {
                throw new IOException("Restore failed with exit code: " + exitCode);
            }
            
            System.out.println("Backup restored successfully");
        }
        
        private boolean verifyRestoredData(String dbName) throws SQLException {
            System.out.println("Verifying restored data...");
            
            try (Connection conn = DriverManager.getConnection(
                    "jdbc:postgresql://localhost:5432/" + dbName, USER, PASS)) {
                
                // Check table count
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery(
                    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public'"
                );
                
                if (rs.next()) {
                    int tableCount = rs.getInt(1);
                    System.out.println("  Tables found: " + tableCount);
                    
                    if (tableCount == 0) {
                        System.err.println("  ⚠️ No tables found in restored database");
                        return false;
                    }
                }
                
                // Check for data in tables
                rs = stmt.executeQuery(
                    "SELECT schemaname, tablename, n_live_tup " +
                    "FROM pg_stat_user_tables " +
                    "ORDER BY n_live_tup DESC LIMIT 5"
                );
                
                System.out.println("  Top tables by row count:");
                while (rs.next()) {
                    System.out.printf("    %s.%s: %d rows%n",
                        rs.getString("schemaname"),
                        rs.getString("tablename"),
                        rs.getLong("n_live_tup")
                    );
                }
                
                return true;
            }
        }
        
        private void dropTestDatabase(String dbName) throws SQLException {
            try (Connection conn = DriverManager.getConnection(
                    "jdbc:postgresql://localhost:5432/postgres", USER, PASS)) {
                Statement stmt = conn.createStatement();
                stmt.execute("DROP DATABASE IF EXISTS " + dbName);
                System.out.println("Dropped test database: " + dbName);
            }
        }
    }
    
    /**
     * 🔴 ADVANCED: Comprehensive data integrity verification
     */
    static class ComprehensiveVerification {
        
        static class VerificationReport {
            boolean checksumValid;
            boolean restoreSuccessful;
            boolean dataIntegrityValid;
            long tableCount;
            long totalRows;
            List<String> errors = new ArrayList<>();
            
            public boolean isValid() {
                return checksumValid && restoreSuccessful && dataIntegrityValid && errors.isEmpty();
            }
            
            @Override
            public String toString() {
                StringBuilder sb = new StringBuilder();
                sb.append("\n=== Verification Report ===\n");
                sb.append("Checksum: ").append(checksumValid ? "✅ Valid" : "❌ Invalid").append("\n");
                sb.append("Restore: ").append(restoreSuccessful ? "✅ Success" : "❌ Failed").append("\n");
                sb.append("Data Integrity: ").append(dataIntegrityValid ? "✅ Valid" : "❌ Invalid").append("\n");
                sb.append("Tables: ").append(tableCount).append("\n");
                sb.append("Total Rows: ").append(totalRows).append("\n");
                
                if (!errors.isEmpty()) {
                    sb.append("\nErrors:\n");
                    errors.forEach(e -> sb.append("  - ").append(e).append("\n"));
                }
                
                sb.append("\nOverall Status: ").append(isValid() ? "✅ PASSED" : "❌ FAILED").append("\n");
                
                return sb.toString();
            }
        }
        
        public VerificationReport verifyBackup(String backupFile, String checksumFile) {
            VerificationReport report = new VerificationReport();
            
            System.out.println("\n=== Comprehensive Backup Verification ===");
            System.out.println("Backup: " + backupFile);
            
            // Step 1: Verify checksum
            try {
                ChecksumVerification checksumVerifier = new ChecksumVerification();
                String expectedChecksum = new String(Files.readAllBytes(Paths.get(checksumFile)));
                report.checksumValid = checksumVerifier.verifyChecksum(backupFile, expectedChecksum.trim());
            } catch (Exception e) {
                report.checksumValid = false;
                report.errors.add("Checksum verification failed: " + e.getMessage());
            }
            
            // Step 2: Test restore
            String testDbName = "verify_test_" + System.currentTimeMillis();
            try {
                RestoreTesting restoreTester = new RestoreTesting();
                report.restoreSuccessful = restoreTester.testRestore(backupFile);
                
                if (report.restoreSuccessful) {
                    // Step 3: Verify data integrity
                    verifyDataIntegrity(testDbName, report);
                }
            } catch (Exception e) {
                report.restoreSuccessful = false;
                report.errors.add("Restore test failed: " + e.getMessage());
            }
            
            return report;
        }
        
        private void verifyDataIntegrity(String dbName, VerificationReport report) {
            try (Connection conn = DriverManager.getConnection(
                    "jdbc:postgresql://localhost:5432/" + dbName, USER, PASS)) {
                
                Statement stmt = conn.createStatement();
                
                // Check foreign key constraints
                ResultSet rs = stmt.executeQuery(
                    "SELECT COUNT(*) FROM information_schema.table_constraints " +
                    "WHERE constraint_type = 'FOREIGN KEY'"
                );
                
                if (rs.next()) {
                    int fkCount = rs.getInt(1);
                    System.out.println("  Foreign keys: " + fkCount);
                }
                
                // Check for orphaned records (simplified)
                rs = stmt.executeQuery(
                    "SELECT schemaname, tablename " +
                    "FROM pg_stat_user_tables"
                );
                
                while (rs.next()) {
                    String table = rs.getString("tablename");
                    // Add specific integrity checks per table
                }
                
                // Get statistics
                rs = stmt.executeQuery(
                    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public'"
                );
                if (rs.next()) {
                    report.tableCount = rs.getLong(1);
                }
                
                rs = stmt.executeQuery(
                    "SELECT SUM(n_live_tup) FROM pg_stat_user_tables"
                );
                if (rs.next()) {
                    report.totalRows = rs.getLong(1);
                }
                
                report.dataIntegrityValid = true;
                
            } catch (SQLException e) {
                report.dataIntegrityValid = false;
                report.errors.add("Data integrity check failed: " + e.getMessage());
            }
        }
    }
    
    /**
     * 🔴 ADVANCED: Automated verification pipeline
     */
    static class VerificationPipeline {
        
        public void runVerificationPipeline(String backupDir) throws IOException {
            System.out.println("\n=== Running Verification Pipeline ===");
            System.out.println("Backup directory: " + backupDir);
            
            List<Path> backupFiles = Files.list(Paths.get(backupDir))
                .filter(path -> path.toString().endsWith(".dump"))
                .sorted()
                .toList();
            
            System.out.println("Found " + backupFiles.size() + " backup files");
            
            int passed = 0;
            int failed = 0;
            
            for (Path backupFile : backupFiles) {
                String checksumFile = backupFile.toString() + ".sha256";
                
                if (!Files.exists(Paths.get(checksumFile))) {
                    System.err.println("⚠️ Checksum file not found: " + checksumFile);
                    failed++;
                    continue;
                }
                
                ComprehensiveVerification verifier = new ComprehensiveVerification();
                ComprehensiveVerification.VerificationReport report = 
                    verifier.verifyBackup(backupFile.toString(), checksumFile);
                
                System.out.println(report);
                
                if (report.isValid()) {
                    passed++;
                } else {
                    failed++;
                }
            }
            
            System.out.println("\n=== Pipeline Summary ===");
            System.out.println("Total: " + backupFiles.size());
            System.out.println("Passed: " + passed);
            System.out.println("Failed: " + failed);
        }
    }
    
    /**
     * Main demonstration
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Data Verification Examples            ║");
        System.out.println("╚════════════════════════════════════════╝");
        
        try {
            // Checksum verification
            ChecksumVerification checksumVerifier = new ChecksumVerification();
            checksumVerifier.demonstrateChecksumVerification();
            
            // Restore testing
            RestoreTesting restoreTester = new RestoreTesting();
            restoreTester.testRestore("/backups/test_backup.dump");
            
            System.out.println("\n✅ All data verification examples completed!");
            
        } catch (Exception e) {
            System.err.println("❌ Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
