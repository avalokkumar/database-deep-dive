import java.sql.*;
import java.util.concurrent.*;

/**
 * Deadlock Detection and Prevention Examples
 */
public class DeadlockExample {
    
    private static final String DB_URL = "jdbc:postgresql://localhost:5432/mydb";
    private static final String USER = "postgres";
    private static final String PASS = "postgres";
    
    /**
     * 🟢 BASIC: Simple deadlock scenario
     */
    static class SimpleDeadlock {
        
        public void demonstrateDeadlock() throws InterruptedException {
            ExecutorService executor = Executors.newFixedThreadPool(2);
            
            // Transaction 1: Lock account 1, then account 2
            executor.submit(() -> {
                try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                    conn.setAutoCommit(false);
                    
                    System.out.println("T1: Locking account 1");
                    Statement stmt = conn.createStatement();
                    stmt.executeUpdate("UPDATE accounts SET balance = balance - 100 WHERE account_id = 1");
                    
                    Thread.sleep(1000); // Simulate processing
                    
                    System.out.println("T1: Trying to lock account 2");
                    stmt.executeUpdate("UPDATE accounts SET balance = balance + 100 WHERE account_id = 2");
                    
                    conn.commit();
                    System.out.println("T1: Committed");
                    
                } catch (SQLException e) {
                    System.err.println("T1: " + e.getMessage());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            
            // Transaction 2: Lock account 2, then account 1
            executor.submit(() -> {
                try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                    conn.setAutoCommit(false);
                    
                    System.out.println("T2: Locking account 2");
                    Statement stmt = conn.createStatement();
                    stmt.executeUpdate("UPDATE accounts SET balance = balance - 50 WHERE account_id = 2");
                    
                    Thread.sleep(1000); // Simulate processing
                    
                    System.out.println("T2: Trying to lock account 1");
                    stmt.executeUpdate("UPDATE accounts SET balance = balance + 50 WHERE account_id = 1");
                    
                    conn.commit();
                    System.out.println("T2: Committed");
                    
                } catch (SQLException e) {
                    System.err.println("T2: DEADLOCK DETECTED - " + e.getMessage());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            
            executor.shutdown();
            executor.awaitTermination(10, TimeUnit.SECONDS);
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Deadlock prevention with ordered locking
     */
    static class DeadlockPrevention {
        
        public void transferWithOrderedLocking(int fromAccount, int toAccount, double amount) {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                conn.setAutoCommit(false);
                
                // Always lock accounts in ascending order
                int firstAccount = Math.min(fromAccount, toAccount);
                int secondAccount = Math.max(fromAccount, toAccount);
                
                PreparedStatement pstmt = conn.prepareStatement(
                    "SELECT balance FROM accounts WHERE account_id = ? FOR UPDATE"
                );
                
                // Lock first account
                pstmt.setInt(1, firstAccount);
                pstmt.executeQuery();
                System.out.println("Locked account " + firstAccount);
                
                // Lock second account
                pstmt.setInt(1, secondAccount);
                pstmt.executeQuery();
                System.out.println("Locked account " + secondAccount);
                
                // Perform transfer
                PreparedStatement updateStmt = conn.prepareStatement(
                    "UPDATE accounts SET balance = balance + ? WHERE account_id = ?"
                );
                
                updateStmt.setDouble(1, -amount);
                updateStmt.setInt(2, fromAccount);
                updateStmt.executeUpdate();
                
                updateStmt.setDouble(1, amount);
                updateStmt.setInt(2, toAccount);
                updateStmt.executeUpdate();
                
                conn.commit();
                System.out.println("✅ Transfer completed: " + fromAccount + " -> " + toAccount);
                
            } catch (SQLException e) {
                System.err.println("❌ Transfer failed: " + e.getMessage());
            }
        }
        
        public void demonstratePreventedDeadlock() throws InterruptedException {
            ExecutorService executor = Executors.newFixedThreadPool(2);
            DeadlockPrevention prevention = new DeadlockPrevention();
            
            executor.submit(() -> prevention.transferWithOrderedLocking(1, 2, 100));
            executor.submit(() -> prevention.transferWithOrderedLocking(2, 1, 50));
            
            executor.shutdown();
            executor.awaitTermination(10, TimeUnit.SECONDS);
            
            System.out.println("✅ No deadlock occurred!");
        }
    }
    
    /**
     * 🔴 ADVANCED: Deadlock detection and retry
     */
    static class DeadlockRetry {
        
        private static final int MAX_RETRIES = 3;
        private static final long RETRY_DELAY_MS = 100;
        
        public boolean transferWithRetry(int fromAccount, int toAccount, double amount) {
            int attempts = 0;
            
            while (attempts < MAX_RETRIES) {
                try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                    conn.setAutoCommit(false);
                    
                    // Set lock timeout
                    Statement stmt = conn.createStatement();
                    stmt.execute("SET lock_timeout = '5s'");
                    
                    // Perform transfer
                    PreparedStatement pstmt = conn.prepareStatement(
                        "UPDATE accounts SET balance = balance - ? WHERE account_id = ?"
                    );
                    pstmt.setDouble(1, amount);
                    pstmt.setInt(2, fromAccount);
                    pstmt.executeUpdate();
                    
                    pstmt = conn.prepareStatement(
                        "UPDATE accounts SET balance = balance + ? WHERE account_id = ?"
                    );
                    pstmt.setDouble(1, amount);
                    pstmt.setInt(2, toAccount);
                    pstmt.executeUpdate();
                    
                    conn.commit();
                    System.out.println("✅ Transfer succeeded on attempt " + (attempts + 1));
                    return true;
                    
                } catch (SQLException e) {
                    attempts++;
                    
                    if (isDeadlock(e)) {
                        System.out.println("⚠️ Deadlock detected, attempt " + attempts + "/" + MAX_RETRIES);
                        
                        if (attempts < MAX_RETRIES) {
                            try {
                                // Exponential backoff
                                long delay = RETRY_DELAY_MS * (long) Math.pow(2, attempts - 1);
                                Thread.sleep(delay);
                            } catch (InterruptedException ie) {
                                Thread.currentThread().interrupt();
                                return false;
                            }
                        }
                    } else {
                        System.err.println("❌ Non-deadlock error: " + e.getMessage());
                        return false;
                    }
                }
            }
            
            System.err.println("❌ Transfer failed after " + MAX_RETRIES + " attempts");
            return false;
        }
        
        private boolean isDeadlock(SQLException e) {
            String sqlState = e.getSQLState();
            return "40P01".equals(sqlState) || // PostgreSQL deadlock
                   "40001".equals(sqlState);    // Serialization failure
        }
    }
    
    /**
     * 🔴 ADVANCED: Deadlock monitoring
     */
    static class DeadlockMonitoring {
        
        public void monitorLocks() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                String query = 
                    "SELECT " +
                    "    blocked_locks.pid AS blocked_pid, " +
                    "    blocked_activity.usename AS blocked_user, " +
                    "    blocking_locks.pid AS blocking_pid, " +
                    "    blocking_activity.usename AS blocking_user, " +
                    "    blocked_activity.query AS blocked_statement, " +
                    "    blocking_activity.query AS blocking_statement " +
                    "FROM pg_catalog.pg_locks blocked_locks " +
                    "JOIN pg_catalog.pg_stat_activity blocked_activity " +
                    "    ON blocked_activity.pid = blocked_locks.pid " +
                    "JOIN pg_catalog.pg_locks blocking_locks " +
                    "    ON blocking_locks.locktype = blocked_locks.locktype " +
                    "    AND blocking_locks.database IS NOT DISTINCT FROM blocked_locks.database " +
                    "    AND blocking_locks.relation IS NOT DISTINCT FROM blocked_locks.relation " +
                    "    AND blocking_locks.page IS NOT DISTINCT FROM blocked_locks.page " +
                    "    AND blocking_locks.tuple IS NOT DISTINCT FROM blocked_locks.tuple " +
                    "    AND blocking_locks.virtualxid IS NOT DISTINCT FROM blocked_locks.virtualxid " +
                    "    AND blocking_locks.transactionid IS NOT DISTINCT FROM blocked_locks.transactionid " +
                    "    AND blocking_locks.classid IS NOT DISTINCT FROM blocked_locks.classid " +
                    "    AND blocking_locks.objid IS NOT DISTINCT FROM blocked_locks.objid " +
                    "    AND blocking_locks.objsubid IS NOT DISTINCT FROM blocked_locks.objsubid " +
                    "    AND blocking_locks.pid != blocked_locks.pid " +
                    "JOIN pg_catalog.pg_stat_activity blocking_activity " +
                    "    ON blocking_activity.pid = blocking_locks.pid " +
                    "WHERE NOT blocked_locks.granted";
                
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery(query);
                
                System.out.println("=== Blocking Locks ===");
                boolean found = false;
                
                while (rs.next()) {
                    found = true;
                    System.out.println("Blocked PID: " + rs.getInt("blocked_pid"));
                    System.out.println("Blocking PID: " + rs.getInt("blocking_pid"));
                    System.out.println("Blocked Query: " + rs.getString("blocked_statement"));
                    System.out.println("Blocking Query: " + rs.getString("blocking_statement"));
                    System.out.println("---");
                }
                
                if (!found) {
                    System.out.println("No blocking locks detected");
                }
            }
        }
        
        public void getDeadlockStatistics() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                String query = 
                    "SELECT " +
                    "    datname, " +
                    "    deadlocks, " +
                    "    conflicts, " +
                    "    temp_files, " +
                    "    temp_bytes " +
                    "FROM pg_stat_database " +
                    "WHERE datname = current_database()";
                
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery(query);
                
                if (rs.next()) {
                    System.out.println("=== Database Statistics ===");
                    System.out.println("Database: " + rs.getString("datname"));
                    System.out.println("Deadlocks: " + rs.getLong("deadlocks"));
                    System.out.println("Conflicts: " + rs.getLong("conflicts"));
                    System.out.println("Temp Files: " + rs.getLong("temp_files"));
                    System.out.println("Temp Bytes: " + rs.getLong("temp_bytes"));
                }
            }
        }
    }
    
    /**
     * 🔴 ADVANCED: Timeout-based deadlock prevention
     */
    static class TimeoutPrevention {
        
        public boolean transferWithTimeout(int fromAccount, int toAccount, double amount, int timeoutSeconds) {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                conn.setAutoCommit(false);
                
                // Set statement timeout
                Statement stmt = conn.createStatement();
                stmt.execute("SET statement_timeout = '" + timeoutSeconds + "s'");
                stmt.execute("SET lock_timeout = '" + (timeoutSeconds / 2) + "s'");
                
                // Perform transfer
                PreparedStatement pstmt = conn.prepareStatement(
                    "UPDATE accounts SET balance = balance - ? WHERE account_id = ?"
                );
                pstmt.setDouble(1, amount);
                pstmt.setInt(2, fromAccount);
                pstmt.executeUpdate();
                
                pstmt = conn.prepareStatement(
                    "UPDATE accounts SET balance = balance + ? WHERE account_id = ?"
                );
                pstmt.setDouble(1, amount);
                pstmt.setInt(2, toAccount);
                pstmt.executeUpdate();
                
                conn.commit();
                System.out.println("✅ Transfer completed within timeout");
                return true;
                
            } catch (SQLException e) {
                if (e.getMessage().contains("timeout")) {
                    System.err.println("⏱️ Transaction timed out (likely deadlock)");
                } else {
                    System.err.println("❌ Transfer failed: " + e.getMessage());
                }
                return false;
            }
        }
    }
    
    /**
     * Main method to run examples
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Deadlock Examples                     ║");
        System.out.println("╚════════════════════════════════════════╝\n");
        
        try {
            // Simple deadlock demonstration
            System.out.println("=== Simple Deadlock ===");
            SimpleDeadlock simple = new SimpleDeadlock();
            simple.demonstrateDeadlock();
            
            Thread.sleep(2000);
            
            // Deadlock prevention
            System.out.println("\n=== Deadlock Prevention ===");
            DeadlockPrevention prevention = new DeadlockPrevention();
            prevention.demonstratePreventedDeadlock();
            
            Thread.sleep(2000);
            
            // Deadlock retry
            System.out.println("\n=== Deadlock Retry ===");
            DeadlockRetry retry = new DeadlockRetry();
            retry.transferWithRetry(1, 2, 100);
            
            // Deadlock monitoring
            System.out.println("\n=== Deadlock Monitoring ===");
            DeadlockMonitoring monitoring = new DeadlockMonitoring();
            monitoring.monitorLocks();
            monitoring.getDeadlockStatistics();
            
            // Timeout prevention
            System.out.println("\n=== Timeout Prevention ===");
            TimeoutPrevention timeout = new TimeoutPrevention();
            timeout.transferWithTimeout(1, 2, 100, 5);
            
            System.out.println("\n✅ All deadlock examples completed!");
            
        } catch (Exception e) {
            System.err.println("❌ Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
