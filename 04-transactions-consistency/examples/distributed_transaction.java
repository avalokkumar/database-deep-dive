import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Distributed Transaction Examples
 * Two-Phase Commit and Saga Pattern
 */
public class DistributedTransaction {
    
    private static final String DB1_URL = "jdbc:postgresql://localhost:5432/db1";
    private static final String DB2_URL = "jdbc:postgresql://localhost:5432/db2";
    private static final String USER = "postgres";
    private static final String PASS = "postgres";
    
    /**
     * 🟡 INTERMEDIATE: Two-Phase Commit Coordinator
     */
    static class TwoPhaseCommitCoordinator {
        
        enum TransactionState {
            PREPARING, PREPARED, COMMITTING, COMMITTED, ABORTING, ABORTED
        }
        
        static class Participant {
            String name;
            Connection connection;
            boolean prepared = false;
            
            Participant(String name, Connection connection) {
                this.name = name;
                this.connection = connection;
            }
        }
        
        private List<Participant> participants = new ArrayList<>();
        private TransactionState state = TransactionState.PREPARING;
        
        public void addParticipant(String name, Connection conn) {
            participants.add(new Participant(name, conn));
        }
        
        public boolean executeDistributedTransaction() {
            try {
                // Phase 1: Prepare
                System.out.println("=== Phase 1: PREPARE ===");
                if (!preparePhase()) {
                    abort();
                    return false;
                }
                
                // Phase 2: Commit
                System.out.println("\n=== Phase 2: COMMIT ===");
                return commitPhase();
                
            } catch (Exception e) {
                System.err.println("❌ Transaction failed: " + e.getMessage());
                abort();
                return false;
            }
        }
        
        private boolean preparePhase() {
            state = TransactionState.PREPARING;
            
            for (Participant participant : participants) {
                try {
                    System.out.println("Sending PREPARE to " + participant.name);
                    
                    // Execute participant's operations
                    participant.connection.setAutoCommit(false);
                    
                    // Simulate work
                    Statement stmt = participant.connection.createStatement();
                    stmt.execute("SELECT 1"); // Placeholder for actual work
                    
                    // Participant votes YES (ready to commit)
                    participant.prepared = true;
                    System.out.println("✅ " + participant.name + " voted YES");
                    
                } catch (SQLException e) {
                    System.err.println("❌ " + participant.name + " voted NO: " + e.getMessage());
                    return false;
                }
            }
            
            state = TransactionState.PREPARED;
            return true;
        }
        
        private boolean commitPhase() {
            state = TransactionState.COMMITTING;
            
            for (Participant participant : participants) {
                try {
                    System.out.println("Sending COMMIT to " + participant.name);
                    participant.connection.commit();
                    System.out.println("✅ " + participant.name + " committed");
                    
                } catch (SQLException e) {
                    System.err.println("❌ " + participant.name + " commit failed: " + e.getMessage());
                    // In real 2PC, coordinator must retry until success
                    return false;
                }
            }
            
            state = TransactionState.COMMITTED;
            System.out.println("\n✅ Distributed transaction COMMITTED");
            return true;
        }
        
        private void abort() {
            state = TransactionState.ABORTING;
            System.out.println("\n=== ABORT ===");
            
            for (Participant participant : participants) {
                try {
                    participant.connection.rollback();
                    System.out.println("↩️ " + participant.name + " rolled back");
                } catch (SQLException e) {
                    System.err.println("❌ " + participant.name + " rollback failed: " + e.getMessage());
                }
            }
            
            state = TransactionState.ABORTED;
            System.out.println("↩️ Distributed transaction ABORTED");
        }
    }
    
    /**
     * 🔴 ADVANCED: Saga Pattern Implementation
     */
    static class SagaPattern {
        
        interface SagaStep {
            void execute() throws Exception;
            void compensate() throws Exception;
        }
        
        static class OrderSaga {
            private List<SagaStep> steps = new ArrayList<>();
            private List<SagaStep> executedSteps = new ArrayList<>();
            
            public void addStep(SagaStep step) {
                steps.add(step);
            }
            
            public boolean execute() {
                System.out.println("=== Executing Saga ===");
                
                try {
                    for (SagaStep step : steps) {
                        System.out.println("Executing step: " + step.getClass().getSimpleName());
                        step.execute();
                        executedSteps.add(step);
                        System.out.println("✅ Step completed");
                    }
                    
                    System.out.println("\n✅ Saga completed successfully");
                    return true;
                    
                } catch (Exception e) {
                    System.err.println("\n❌ Saga failed: " + e.getMessage());
                    compensate();
                    return false;
                }
            }
            
            private void compensate() {
                System.out.println("\n=== Compensating Saga ===");
                
                // Execute compensating transactions in reverse order
                Collections.reverse(executedSteps);
                
                for (SagaStep step : executedSteps) {
                    try {
                        System.out.println("Compensating: " + step.getClass().getSimpleName());
                        step.compensate();
                        System.out.println("↩️ Compensation completed");
                    } catch (Exception e) {
                        System.err.println("❌ Compensation failed: " + e.getMessage());
                        // Log for manual intervention
                    }
                }
                
                System.out.println("↩️ Saga compensated");
            }
        }
        
        // Example: E-commerce order saga
        static class ReserveInventoryStep implements SagaStep {
            private int orderId;
            private int productId;
            private int quantity;
            
            public ReserveInventoryStep(int orderId, int productId, int quantity) {
                this.orderId = orderId;
                this.productId = productId;
                this.quantity = quantity;
            }
            
            @Override
            public void execute() throws Exception {
                // Reserve inventory in inventory service
                System.out.println("  Reserving " + quantity + " units of product " + productId);
                
                try (Connection conn = DriverManager.getConnection(DB1_URL, USER, PASS)) {
                    PreparedStatement pstmt = conn.prepareStatement(
                        "UPDATE inventory SET reserved = reserved + ? WHERE product_id = ?"
                    );
                    pstmt.setInt(1, quantity);
                    pstmt.setInt(2, productId);
                    
                    int updated = pstmt.executeUpdate();
                    if (updated == 0) {
                        throw new Exception("Product not found");
                    }
                    
                    conn.commit();
                }
            }
            
            @Override
            public void compensate() throws Exception {
                // Release reserved inventory
                System.out.println("  Releasing " + quantity + " units of product " + productId);
                
                try (Connection conn = DriverManager.getConnection(DB1_URL, USER, PASS)) {
                    PreparedStatement pstmt = conn.prepareStatement(
                        "UPDATE inventory SET reserved = reserved - ? WHERE product_id = ?"
                    );
                    pstmt.setInt(1, quantity);
                    pstmt.setInt(2, productId);
                    pstmt.executeUpdate();
                    conn.commit();
                }
            }
        }
        
        static class ProcessPaymentStep implements SagaStep {
            private int orderId;
            private double amount;
            private String paymentId;
            
            public ProcessPaymentStep(int orderId, double amount) {
                this.orderId = orderId;
                this.amount = amount;
            }
            
            @Override
            public void execute() throws Exception {
                // Process payment in payment service
                System.out.println("  Processing payment of $" + amount);
                
                try (Connection conn = DriverManager.getConnection(DB2_URL, USER, PASS)) {
                    PreparedStatement pstmt = conn.prepareStatement(
                        "INSERT INTO payments (order_id, amount, status) VALUES (?, ?, 'completed') RETURNING payment_id"
                    );
                    pstmt.setInt(1, orderId);
                    pstmt.setDouble(2, amount);
                    
                    ResultSet rs = pstmt.executeQuery();
                    if (rs.next()) {
                        paymentId = rs.getString("payment_id");
                    }
                    
                    conn.commit();
                }
            }
            
            @Override
            public void compensate() throws Exception {
                // Refund payment
                System.out.println("  Refunding payment " + paymentId);
                
                try (Connection conn = DriverManager.getConnection(DB2_URL, USER, PASS)) {
                    PreparedStatement pstmt = conn.prepareStatement(
                        "UPDATE payments SET status = 'refunded' WHERE payment_id = ?"
                    );
                    pstmt.setString(1, paymentId);
                    pstmt.executeUpdate();
                    conn.commit();
                }
            }
        }
        
        static class CreateShipmentStep implements SagaStep {
            private int orderId;
            private String address;
            
            public CreateShipmentStep(int orderId, String address) {
                this.orderId = orderId;
                this.address = address;
            }
            
            @Override
            public void execute() throws Exception {
                // Create shipment in shipping service
                System.out.println("  Creating shipment to " + address);
                
                // Simulate failure
                if (Math.random() < 0.3) {
                    throw new Exception("Shipping service unavailable");
                }
                
                try (Connection conn = DriverManager.getConnection(DB1_URL, USER, PASS)) {
                    PreparedStatement pstmt = conn.prepareStatement(
                        "INSERT INTO shipments (order_id, address, status) VALUES (?, ?, 'pending')"
                    );
                    pstmt.setInt(1, orderId);
                    pstmt.setString(2, address);
                    pstmt.executeUpdate();
                    conn.commit();
                }
            }
            
            @Override
            public void compensate() throws Exception {
                // Cancel shipment
                System.out.println("  Cancelling shipment for order " + orderId);
                
                try (Connection conn = DriverManager.getConnection(DB1_URL, USER, PASS)) {
                    PreparedStatement pstmt = conn.prepareStatement(
                        "UPDATE shipments SET status = 'cancelled' WHERE order_id = ?"
                    );
                    pstmt.setInt(1, orderId);
                    pstmt.executeUpdate();
                    conn.commit();
                }
            }
        }
        
        public void demonstrateOrderSaga() {
            OrderSaga saga = new OrderSaga();
            
            // Add saga steps
            saga.addStep(new ReserveInventoryStep(1, 101, 2));
            saga.addStep(new ProcessPaymentStep(1, 199.99));
            saga.addStep(new CreateShipmentStep(1, "123 Main St"));
            
            // Execute saga
            boolean success = saga.execute();
            
            if (success) {
                System.out.println("\n🎉 Order completed successfully!");
            } else {
                System.out.println("\n❌ Order failed and was compensated");
            }
        }
    }
    
    /**
     * 🔴 ADVANCED: Event Sourcing for Distributed Transactions
     */
    static class EventSourcing {
        
        interface Event {
            String getEventType();
            long getTimestamp();
        }
        
        static class OrderCreatedEvent implements Event {
            private int orderId;
            private long timestamp;
            
            public OrderCreatedEvent(int orderId) {
                this.orderId = orderId;
                this.timestamp = System.currentTimeMillis();
            }
            
            @Override
            public String getEventType() { return "ORDER_CREATED"; }
            
            @Override
            public long getTimestamp() { return timestamp; }
        }
        
        static class PaymentProcessedEvent implements Event {
            private int orderId;
            private double amount;
            private long timestamp;
            
            public PaymentProcessedEvent(int orderId, double amount) {
                this.orderId = orderId;
                this.amount = amount;
                this.timestamp = System.currentTimeMillis();
            }
            
            @Override
            public String getEventType() { return "PAYMENT_PROCESSED"; }
            
            @Override
            public long getTimestamp() { return timestamp; }
        }
        
        static class EventStore {
            private List<Event> events = new ArrayList<>();
            
            public void append(Event event) {
                events.add(event);
                System.out.println("📝 Event stored: " + event.getEventType());
            }
            
            public List<Event> getEvents() {
                return new ArrayList<>(events);
            }
            
            public void replayEvents() {
                System.out.println("\n=== Replaying Events ===");
                for (Event event : events) {
                    System.out.println("▶️ " + event.getEventType() + " at " + event.getTimestamp());
                }
            }
        }
        
        public void demonstrateEventSourcing() {
            EventStore eventStore = new EventStore();
            
            // Store events
            eventStore.append(new OrderCreatedEvent(1));
            eventStore.append(new PaymentProcessedEvent(1, 199.99));
            
            // Replay events to rebuild state
            eventStore.replayEvents();
        }
    }
    
    /**
     * Main method
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Distributed Transaction Examples     ║");
        System.out.println("╚════════════════════════════════════════╝\n");
        
        try {
            // Two-Phase Commit
            System.out.println("=== Two-Phase Commit ===\n");
            TwoPhaseCommitCoordinator coordinator = new TwoPhaseCommitCoordinator();
            
            Connection conn1 = DriverManager.getConnection(DB1_URL, USER, PASS);
            Connection conn2 = DriverManager.getConnection(DB2_URL, USER, PASS);
            
            coordinator.addParticipant("Database 1", conn1);
            coordinator.addParticipant("Database 2", conn2);
            
            coordinator.executeDistributedTransaction();
            
            conn1.close();
            conn2.close();
            
            // Saga Pattern
            System.out.println("\n\n=== Saga Pattern ===\n");
            SagaPattern saga = new SagaPattern();
            saga.demonstrateOrderSaga();
            
            // Event Sourcing
            System.out.println("\n\n=== Event Sourcing ===\n");
            EventSourcing eventSourcing = new EventSourcing();
            eventSourcing.demonstrateEventSourcing();
            
            System.out.println("\n✅ All distributed transaction examples completed!");
            
        } catch (Exception e) {
            System.err.println("❌ Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
