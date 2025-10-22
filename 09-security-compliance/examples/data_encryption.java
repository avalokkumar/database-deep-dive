import javax.crypto.*;
import javax.crypto.spec.*;
import java.security.*;
import java.sql.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

/**
 * Data Encryption Examples
 * Column-level and application-level encryption
 */
public class DataEncryption {
    
    private static final String DB_URL = "jdbc:postgresql://localhost:5432/mydb";
    private static final String USER = "postgres";
    private static final String PASS = "postgres";
    
    /**
     * 🟢 BASIC: Simple AES encryption
     */
    static class SimpleEncryption {
        private static final String ALGORITHM = "AES";
        private static final String TRANSFORMATION = "AES/CBC/PKCS5Padding";
        
        private SecretKey secretKey;
        
        public SimpleEncryption() throws NoSuchAlgorithmException {
            KeyGenerator keyGen = KeyGenerator.getInstance(ALGORITHM);
            keyGen.init(256);
            this.secretKey = keyGen.generateKey();
        }
        
        public String encrypt(String plainText) throws Exception {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            
            // Generate random IV
            byte[] iv = new byte[16];
            SecureRandom random = new SecureRandom();
            random.nextBytes(iv);
            IvParameterSpec ivSpec = new IvParameterSpec(iv);
            
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, ivSpec);
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            
            // Combine IV and encrypted data
            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            
            return Base64.getEncoder().encodeToString(combined);
        }
        
        public String decrypt(String encryptedText) throws Exception {
            byte[] combined = Base64.getDecoder().decode(encryptedText);
            
            // Extract IV
            byte[] iv = new byte[16];
            System.arraycopy(combined, 0, iv, 0, iv.length);
            IvParameterSpec ivSpec = new IvParameterSpec(iv);
            
            // Extract encrypted data
            byte[] encrypted = new byte[combined.length - iv.length];
            System.arraycopy(combined, iv.length, encrypted, 0, encrypted.length);
            
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, ivSpec);
            byte[] decrypted = cipher.doFinal(encrypted);
            
            return new String(decrypted, StandardCharsets.UTF_8);
        }
        
        public void demonstrate() throws Exception {
            System.out.println("\n=== Simple AES Encryption ===");
            
            String plainText = "Sensitive data: SSN 123-45-6789";
            System.out.println("Plain text: " + plainText);
            
            String encrypted = encrypt(plainText);
            System.out.println("Encrypted: " + encrypted);
            
            String decrypted = decrypt(encrypted);
            System.out.println("Decrypted: " + decrypted);
            
            System.out.println("Match: " + plainText.equals(decrypted));
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Database column encryption
     */
    static class ColumnEncryption {
        private SimpleEncryption encryption;
        
        public ColumnEncryption() throws NoSuchAlgorithmException {
            this.encryption = new SimpleEncryption();
        }
        
        public void createEncryptedTable() throws SQLException {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                Statement stmt = conn.createStatement();
                
                stmt.execute(
                    "CREATE TABLE IF NOT EXISTS users_encrypted (" +
                    "    user_id SERIAL PRIMARY KEY," +
                    "    username VARCHAR(255) NOT NULL," +
                    "    email VARCHAR(255) NOT NULL," +
                    "    ssn_encrypted TEXT," +
                    "    credit_card_encrypted TEXT," +
                    "    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP" +
                    ")"
                );
                
                System.out.println("✅ Created encrypted table");
            }
        }
        
        public void insertEncryptedData(String username, String email, String ssn, String creditCard) 
                throws Exception {
            
            // Encrypt sensitive fields
            String ssnEncrypted = encryption.encrypt(ssn);
            String ccEncrypted = encryption.encrypt(creditCard);
            
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                PreparedStatement pstmt = conn.prepareStatement(
                    "INSERT INTO users_encrypted (username, email, ssn_encrypted, credit_card_encrypted) " +
                    "VALUES (?, ?, ?, ?)"
                );
                
                pstmt.setString(1, username);
                pstmt.setString(2, email);
                pstmt.setString(3, ssnEncrypted);
                pstmt.setString(4, ccEncrypted);
                
                pstmt.executeUpdate();
                
                System.out.println("✅ Inserted encrypted data for: " + username);
            }
        }
        
        public void readEncryptedData(int userId) throws Exception {
            try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
                PreparedStatement pstmt = conn.prepareStatement(
                    "SELECT username, email, ssn_encrypted, credit_card_encrypted " +
                    "FROM users_encrypted WHERE user_id = ?"
                );
                pstmt.setInt(1, userId);
                
                ResultSet rs = pstmt.executeQuery();
                
                if (rs.next()) {
                    String username = rs.getString("username");
                    String email = rs.getString("email");
                    String ssnEncrypted = rs.getString("ssn_encrypted");
                    String ccEncrypted = rs.getString("credit_card_encrypted");
                    
                    // Decrypt sensitive fields
                    String ssn = encryption.decrypt(ssnEncrypted);
                    String cc = encryption.decrypt(ccEncrypted);
                    
                    System.out.println("\n=== Decrypted User Data ===");
                    System.out.println("Username: " + username);
                    System.out.println("Email: " + email);
                    System.out.println("SSN: " + ssn);
                    System.out.println("Credit Card: " + cc);
                }
            }
        }
    }
    
    /**
     * 🔴 ADVANCED: Key management with rotation
     */
    static class KeyManagement {
        
        static class EncryptionKey {
            int keyId;
            SecretKey key;
            long createdAt;
            boolean active;
            
            EncryptionKey(int keyId, SecretKey key) {
                this.keyId = keyId;
                this.key = key;
                this.createdAt = System.currentTimeMillis();
                this.active = true;
            }
        }
        
        private Map<Integer, EncryptionKey> keys = new HashMap<>();
        private int currentKeyId = 1;
        
        public KeyManagement() throws NoSuchAlgorithmException {
            // Initialize with first key
            rotateKey();
        }
        
        public void rotateKey() throws NoSuchAlgorithmException {
            KeyGenerator keyGen = KeyGenerator.getInstance("AES");
            keyGen.init(256);
            SecretKey newKey = keyGen.generateKey();
            
            // Deactivate old keys
            keys.values().forEach(k -> k.active = false);
            
            // Add new key
            EncryptionKey encKey = new EncryptionKey(currentKeyId++, newKey);
            keys.put(encKey.keyId, encKey);
            
            System.out.println("🔑 Rotated to new key ID: " + encKey.keyId);
        }
        
        public String encrypt(String plainText) throws Exception {
            // Get current active key
            EncryptionKey activeKey = keys.values().stream()
                .filter(k -> k.active)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No active key"));
            
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            
            byte[] iv = new byte[16];
            new SecureRandom().nextBytes(iv);
            IvParameterSpec ivSpec = new IvParameterSpec(iv);
            
            cipher.init(Cipher.ENCRYPT_MODE, activeKey.key, ivSpec);
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            
            // Prepend key ID and IV
            byte[] result = new byte[4 + iv.length + encrypted.length];
            result[0] = (byte) (activeKey.keyId >> 24);
            result[1] = (byte) (activeKey.keyId >> 16);
            result[2] = (byte) (activeKey.keyId >> 8);
            result[3] = (byte) activeKey.keyId;
            System.arraycopy(iv, 0, result, 4, iv.length);
            System.arraycopy(encrypted, 0, result, 4 + iv.length, encrypted.length);
            
            return Base64.getEncoder().encodeToString(result);
        }
        
        public String decrypt(String encryptedText) throws Exception {
            byte[] data = Base64.getDecoder().decode(encryptedText);
            
            // Extract key ID
            int keyId = ((data[0] & 0xFF) << 24) |
                       ((data[1] & 0xFF) << 16) |
                       ((data[2] & 0xFF) << 8) |
                       (data[3] & 0xFF);
            
            EncryptionKey encKey = keys.get(keyId);
            if (encKey == null) {
                throw new IllegalStateException("Key not found: " + keyId);
            }
            
            // Extract IV
            byte[] iv = new byte[16];
            System.arraycopy(data, 4, iv, 0, iv.length);
            IvParameterSpec ivSpec = new IvParameterSpec(iv);
            
            // Extract encrypted data
            byte[] encrypted = new byte[data.length - 4 - iv.length];
            System.arraycopy(data, 4 + iv.length, encrypted, 0, encrypted.length);
            
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE, encKey.key, ivSpec);
            byte[] decrypted = cipher.doFinal(encrypted);
            
            return new String(decrypted, StandardCharsets.UTF_8);
        }
        
        public void demonstrateKeyRotation() throws Exception {
            System.out.println("\n=== Key Rotation ===");
            
            String plainText = "Sensitive data";
            
            // Encrypt with key 1
            String encrypted1 = encrypt(plainText);
            System.out.println("Encrypted with key 1: " + encrypted1.substring(0, 20) + "...");
            
            // Rotate key
            rotateKey();
            
            // Encrypt with key 2
            String encrypted2 = encrypt(plainText);
            System.out.println("Encrypted with key 2: " + encrypted2.substring(0, 20) + "...");
            
            // Can still decrypt data encrypted with old key
            String decrypted1 = decrypt(encrypted1);
            String decrypted2 = decrypt(encrypted2);
            
            System.out.println("Decrypted from key 1: " + decrypted1);
            System.out.println("Decrypted from key 2: " + decrypted2);
            System.out.println("✅ Both decryptions successful");
        }
    }
    
    /**
     * 🔴 ADVANCED: Searchable encryption
     */
    static class SearchableEncryption {
        
        public String createSearchableHash(String value) throws NoSuchAlgorithmException {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.toLowerCase().getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        }
        
        public void demonstrateSearchableEncryption() throws Exception {
            System.out.println("\n=== Searchable Encryption ===");
            
            SimpleEncryption encryption = new SimpleEncryption();
            
            String email = "alice@example.com";
            String encryptedEmail = encryption.encrypt(email);
            String emailHash = createSearchableHash(email);
            
            System.out.println("Original: " + email);
            System.out.println("Encrypted: " + encryptedEmail.substring(0, 20) + "...");
            System.out.println("Hash: " + emailHash.substring(0, 20) + "...");
            
            // Store both encrypted value and hash
            // Query using hash for searching
            String searchEmail = "alice@example.com";
            String searchHash = createSearchableHash(searchEmail);
            
            System.out.println("\nSearching for: " + searchEmail);
            System.out.println("Match: " + emailHash.equals(searchHash));
        }
    }
    
    /**
     * Main demonstration
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Data Encryption Examples              ║");
        System.out.println("╚════════════════════════════════════════╝");
        
        try {
            // Simple encryption
            SimpleEncryption simple = new SimpleEncryption();
            simple.demonstrate();
            
            // Column encryption
            ColumnEncryption column = new ColumnEncryption();
            column.createEncryptedTable();
            column.insertEncryptedData("alice", "alice@example.com", 
                "123-45-6789", "4532-1234-5678-9012");
            column.readEncryptedData(1);
            
            // Key management
            KeyManagement keyMgmt = new KeyManagement();
            keyMgmt.demonstrateKeyRotation();
            
            // Searchable encryption
            SearchableEncryption searchable = new SearchableEncryption();
            searchable.demonstrateSearchableEncryption();
            
            System.out.println("\n✅ All encryption examples completed!");
            
        } catch (Exception e) {
            System.err.println("❌ Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
