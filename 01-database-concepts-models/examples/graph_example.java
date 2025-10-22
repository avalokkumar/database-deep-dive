import org.neo4j.driver.*;
import org.neo4j.driver.types.*;
import java.util.*;
import static org.neo4j.driver.Values.parameters;

/**
 * ============================================
 * Graph Database Example (Neo4j)
 * Social Network and Recommendation System
 * ============================================
 */
public class GraphExample {
    
    private static final String URI = "bolt://localhost:7687";
    private static final String USER = "neo4j";
    private static final String PASSWORD = "password";
    
    /**
     * 🟢 BASIC: Simple graph operations
     */
    static class BasicGraphOperations implements AutoCloseable {
        private final Driver driver;
        
        public BasicGraphOperations() {
            this.driver = GraphDatabase.driver(URI, AuthTokens.basic(USER, PASSWORD));
        }
        
        public void createUsers() {
            try (Session session = driver.session()) {
                System.out.println("=== Creating Users ===\n");
                
                // Create user nodes
                session.run("CREATE (u:User {id: 1, name: 'Alice', email: 'alice@example.com', age: 28})");
                session.run("CREATE (u:User {id: 2, name: 'Bob', email: 'bob@example.com', age: 32})");
                session.run("CREATE (u:User {id: 3, name: 'Carol', email: 'carol@example.com', age: 25})");
                session.run("CREATE (u:User {id: 4, name: 'Dave', email: 'dave@example.com', age: 30})");
                
                System.out.println("✅ Users created");
            }
        }
        
        public void createRelationships() {
            try (Session session = driver.session()) {
                System.out.println("\n=== Creating Relationships ===\n");
                
                // Create FRIEND_OF relationships
                session.run(
                    "MATCH (a:User {name: 'Alice'}), (b:User {name: 'Bob'}) " +
                    "CREATE (a)-[:FRIEND_OF {since: date('2023-01-15')}]->(b)"
                );
                
                session.run(
                    "MATCH (a:User {name: 'Alice'}), (c:User {name: 'Carol'}) " +
                    "CREATE (a)-[:FRIEND_OF {since: date('2023-03-20')}]->(c)"
                );
                
                session.run(
                    "MATCH (b:User {name: 'Bob'}), (d:User {name: 'Dave'}) " +
                    "CREATE (b)-[:FRIEND_OF {since: date('2023-02-10')}]->(d)"
                );
                
                System.out.println("✅ Friendships created");
            }
        }
        
        public void queryFriends() {
            try (Session session = driver.session()) {
                System.out.println("\n=== Querying Friends ===\n");
                
                Result result = session.run(
                    "MATCH (u:User {name: 'Alice'})-[:FRIEND_OF]->(friend) " +
                    "RETURN friend.name AS name, friend.email AS email"
                );
                
                System.out.println("Alice's friends:");
                while (result.hasNext()) {
                    Record record = result.next();
                    System.out.println("  - " + record.get("name").asString() + 
                                     " (" + record.get("email").asString() + ")");
                }
            }
        }
        
        @Override
        public void close() {
            driver.close();
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: Product recommendations
     */
    static class RecommendationSystem implements AutoCloseable {
        private final Driver driver;
        
        public RecommendationSystem() {
            this.driver = GraphDatabase.driver(URI, AuthTokens.basic(USER, PASSWORD));
        }
        
        public void createProductGraph() {
            try (Session session = driver.session()) {
                System.out.println("\n=== Creating Product Graph ===\n");
                
                // Create products
                session.run("CREATE (p:Product {id: 101, name: 'Laptop', category: 'Electronics', price: 999.99})");
                session.run("CREATE (p:Product {id: 102, name: 'Mouse', category: 'Electronics', price: 29.99})");
                session.run("CREATE (p:Product {id: 103, name: 'Keyboard', category: 'Electronics', price: 89.99})");
                session.run("CREATE (p:Product {id: 104, name: 'Monitor', category: 'Electronics', price: 299.99})");
                
                // Create PURCHASED relationships
                session.run(
                    "MATCH (u:User {name: 'Alice'}), (p:Product {name: 'Laptop'}) " +
                    "CREATE (u)-[:PURCHASED {date: date('2024-01-15'), rating: 5}]->(p)"
                );
                
                session.run(
                    "MATCH (u:User {name: 'Alice'}), (p:Product {name: 'Mouse'}) " +
                    "CREATE (u)-[:PURCHASED {date: date('2024-01-16'), rating: 4}]->(p)"
                );
                
                session.run(
                    "MATCH (u:User {name: 'Bob'}), (p:Product {name: 'Laptop'}) " +
                    "CREATE (u)-[:PURCHASED {date: date('2024-01-20'), rating: 5}]->(p)"
                );
                
                session.run(
                    "MATCH (u:User {name: 'Bob'}), (p:Product {name: 'Keyboard'}) " +
                    "CREATE (u)-[:PURCHASED {date: date('2024-01-21'), rating: 4}]->(p)"
                );
                
                session.run(
                    "MATCH (u:User {name: 'Carol'}), (p:Product {name: 'Mouse'}) " +
                    "CREATE (u)-[:PURCHASED {date: date('2024-01-18'), rating: 5}]->(p)"
                );
                
                System.out.println("✅ Product graph created");
            }
        }
        
        public void recommendProducts(String userName) {
            try (Session session = driver.session()) {
                System.out.println("\n=== Product Recommendations for " + userName + " ===\n");
                
                // Find products purchased by friends but not by user
                Result result = session.run(
                    "MATCH (user:User {name: $name})-[:FRIEND_OF]->(friend)-[:PURCHASED]->(product) " +
                    "WHERE NOT (user)-[:PURCHASED]->(product) " +
                    "RETURN DISTINCT product.name AS product, " +
                    "       COUNT(friend) AS friendCount, " +
                    "       AVG(friend.rating) AS avgRating " +
                    "ORDER BY friendCount DESC, avgRating DESC " +
                    "LIMIT 5",
                    parameters("name", userName)
                );
                
                System.out.println("Recommended products:");
                while (result.hasNext()) {
                    Record record = result.next();
                    System.out.printf("  - %s (bought by %d friends, avg rating: %.1f)%n",
                        record.get("product").asString(),
                        record.get("friendCount").asInt(),
                        record.get("avgRating").asDouble()
                    );
                }
            }
        }
        
        @Override
        public void close() {
            driver.close();
        }
    }
    
    /**
     * 🔴 ADVANCED: Path finding and graph algorithms
     */
    static class PathFinding implements AutoCloseable {
        private final Driver driver;
        
        public PathFinding() {
            this.driver = GraphDatabase.driver(URI, AuthTokens.basic(USER, PASSWORD));
        }
        
        public void findShortestPath(String from, String to) {
            try (Session session = driver.session()) {
                System.out.println("\n=== Shortest Path: " + from + " -> " + to + " ===\n");
                
                Result result = session.run(
                    "MATCH path = shortestPath(" +
                    "  (start:User {name: $from})-[:FRIEND_OF*]-(end:User {name: $to})" +
                    ") " +
                    "RETURN [node IN nodes(path) | node.name] AS path, " +
                    "       length(path) AS distance",
                    parameters("from", from, "to", to)
                );
                
                if (result.hasNext()) {
                    Record record = result.next();
                    List<Object> path = record.get("path").asList();
                    int distance = record.get("distance").asInt();
                    
                    System.out.println("Path: " + String.join(" -> ", 
                        path.stream().map(Object::toString).toArray(String[]::new)));
                    System.out.println("Distance: " + distance + " hops");
                } else {
                    System.out.println("No path found");
                }
            }
        }
        
        public void findFriendsOfFriends(String userName) {
            try (Session session = driver.session()) {
                System.out.println("\n=== Friends of Friends for " + userName + " ===\n");
                
                Result result = session.run(
                    "MATCH (user:User {name: $name})-[:FRIEND_OF*2]-(fof:User) " +
                    "WHERE user <> fof " +
                    "AND NOT (user)-[:FRIEND_OF]-(fof) " +
                    "RETURN DISTINCT fof.name AS name, fof.email AS email",
                    parameters("name", userName)
                );
                
                System.out.println("Potential new friends:");
                while (result.hasNext()) {
                    Record record = result.next();
                    System.out.println("  - " + record.get("name").asString() + 
                                     " (" + record.get("email").asString() + ")");
                }
            }
        }
        
        public void findInfluencers() {
            try (Session session = driver.session()) {
                System.out.println("\n=== Finding Influencers ===\n");
                
                Result result = session.run(
                    "MATCH (u:User)-[:FRIEND_OF]->(friend) " +
                    "RETURN u.name AS name, COUNT(friend) AS followers " +
                    "ORDER BY followers DESC " +
                    "LIMIT 5"
                );
                
                System.out.println("Top influencers:");
                while (result.hasNext()) {
                    Record record = result.next();
                    System.out.println("  - " + record.get("name").asString() + 
                                     ": " + record.get("followers").asInt() + " followers");
                }
            }
        }
        
        @Override
        public void close() {
            driver.close();
        }
    }
    
    /**
     * 🔴 ADVANCED: Complex queries and aggregations
     */
    static class ComplexQueries implements AutoCloseable {
        private final Driver driver;
        
        public ComplexQueries() {
            this.driver = GraphDatabase.driver(URI, AuthTokens.basic(USER, PASSWORD));
        }
        
        public void analyzeNetwork() {
            try (Session session = driver.session()) {
                System.out.println("\n=== Network Analysis ===\n");
                
                // Total users
                Result userCount = session.run("MATCH (u:User) RETURN COUNT(u) AS count");
                System.out.println("Total users: " + userCount.single().get("count").asInt());
                
                // Total friendships
                Result friendCount = session.run(
                    "MATCH ()-[r:FRIEND_OF]->() RETURN COUNT(r) AS count"
                );
                System.out.println("Total friendships: " + friendCount.single().get("count").asInt());
                
                // Average friends per user
                Result avgFriends = session.run(
                    "MATCH (u:User) " +
                    "OPTIONAL MATCH (u)-[:FRIEND_OF]->(friend) " +
                    "WITH u, COUNT(friend) AS friendCount " +
                    "RETURN AVG(friendCount) AS avgFriends"
                );
                System.out.printf("Average friends per user: %.2f%n", 
                    avgFriends.single().get("avgFriends").asDouble());
                
                // Most popular product
                Result popular = session.run(
                    "MATCH (p:Product)<-[:PURCHASED]-(u:User) " +
                    "RETURN p.name AS product, COUNT(u) AS purchases " +
                    "ORDER BY purchases DESC " +
                    "LIMIT 1"
                );
                
                if (popular.hasNext()) {
                    Record record = popular.next();
                    System.out.println("Most popular product: " + record.get("product").asString() + 
                                     " (" + record.get("purchases").asInt() + " purchases)");
                }
            }
        }
        
        public void findCommunities() {
            try (Session session = driver.session()) {
                System.out.println("\n=== Finding Communities ===\n");
                
                // Find tightly connected groups
                Result result = session.run(
                    "MATCH (u1:User)-[:FRIEND_OF]-(u2:User)-[:FRIEND_OF]-(u3:User)-[:FRIEND_OF]-(u1) " +
                    "WHERE id(u1) < id(u2) AND id(u2) < id(u3) " +
                    "RETURN u1.name AS member1, u2.name AS member2, u3.name AS member3"
                );
                
                System.out.println("Triangles (3-person communities):");
                while (result.hasNext()) {
                    Record record = result.next();
                    System.out.println("  - " + record.get("member1").asString() + ", " +
                                     record.get("member2").asString() + ", " +
                                     record.get("member3").asString());
                }
            }
        }
        
        public void collaborativeFiltering(String userName) {
            try (Session session = driver.session()) {
                System.out.println("\n=== Collaborative Filtering for " + userName + " ===\n");
                
                // Find similar users based on purchase patterns
                Result result = session.run(
                    "MATCH (user:User {name: $name})-[:PURCHASED]->(p:Product)<-[:PURCHASED]-(other:User) " +
                    "WHERE user <> other " +
                    "WITH other, COUNT(DISTINCT p) AS commonProducts " +
                    "MATCH (other)-[:PURCHASED]->(rec:Product) " +
                    "WHERE NOT (user)-[:PURCHASED]->(rec) " +
                    "RETURN rec.name AS product, " +
                    "       rec.category AS category, " +
                    "       rec.price AS price, " +
                    "       COUNT(DISTINCT other) AS recommendedBy, " +
                    "       SUM(commonProducts) AS similarity " +
                    "ORDER BY similarity DESC, recommendedBy DESC " +
                    "LIMIT 5",
                    parameters("name", userName)
                );
                
                System.out.println("Recommended based on similar users:");
                while (result.hasNext()) {
                    Record record = result.next();
                    System.out.printf("  - %s ($%.2f) - recommended by %d similar users%n",
                        record.get("product").asString(),
                        record.get("price").asDouble(),
                        record.get("recommendedBy").asInt()
                    );
                }
            }
        }
        
        @Override
        public void close() {
            driver.close();
        }
    }
    
    /**
     * 🔴 ADVANCED: Graph mutations and transactions
     */
    static class GraphMutations implements AutoCloseable {
        private final Driver driver;
        
        public GraphMutations() {
            this.driver = GraphDatabase.driver(URI, AuthTokens.basic(USER, PASSWORD));
        }
        
        public void addUserWithTransaction(String name, String email, int age) {
            try (Session session = driver.session()) {
                session.writeTransaction(tx -> {
                    // Check if user exists
                    Result check = tx.run(
                        "MATCH (u:User {email: $email}) RETURN u",
                        parameters("email", email)
                    );
                    
                    if (check.hasNext()) {
                        throw new RuntimeException("User with email already exists");
                    }
                    
                    // Create user
                    tx.run(
                        "CREATE (u:User {name: $name, email: $email, age: $age, " +
                        "createdAt: datetime()}) RETURN u",
                        parameters("name", name, "email", email, "age", age)
                    );
                    
                    return null;
                });
                
                System.out.println("✅ User added: " + name);
            } catch (Exception e) {
                System.err.println("❌ Failed to add user: " + e.getMessage());
            }
        }
        
        public void createFriendship(String user1, String user2) {
            try (Session session = driver.session()) {
                session.writeTransaction(tx -> {
                    // Create bidirectional friendship
                    tx.run(
                        "MATCH (u1:User {name: $user1}), (u2:User {name: $user2}) " +
                        "CREATE (u1)-[:FRIEND_OF {since: date()}]->(u2), " +
                        "       (u2)-[:FRIEND_OF {since: date()}]->(u1)",
                        parameters("user1", user1, "user2", user2)
                    );
                    
                    return null;
                });
                
                System.out.println("✅ Friendship created: " + user1 + " <-> " + user2);
            }
        }
        
        public void removeFriendship(String user1, String user2) {
            try (Session session = driver.session()) {
                session.writeTransaction(tx -> {
                    tx.run(
                        "MATCH (u1:User {name: $user1})-[r:FRIEND_OF]-(u2:User {name: $user2}) " +
                        "DELETE r",
                        parameters("user1", user1, "user2", user2)
                    );
                    
                    return null;
                });
                
                System.out.println("✅ Friendship removed: " + user1 + " <-> " + user2);
            }
        }
        
        @Override
        public void close() {
            driver.close();
        }
    }
    
    /**
     * Utility to clear database
     */
    static class DatabaseUtils implements AutoCloseable {
        private final Driver driver;
        
        public DatabaseUtils() {
            this.driver = GraphDatabase.driver(URI, AuthTokens.basic(USER, PASSWORD));
        }
        
        public void clearDatabase() {
            try (Session session = driver.session()) {
                session.run("MATCH (n) DETACH DELETE n");
                System.out.println("✅ Database cleared");
            }
        }
        
        @Override
        public void close() {
            driver.close();
        }
    }
    
    /**
     * Main method to run all examples
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Neo4j Graph Database Examples         ║");
        System.out.println("╚════════════════════════════════════════╝\n");
        
        // Clear database
        try (DatabaseUtils utils = new DatabaseUtils()) {
            utils.clearDatabase();
        }
        
        // Basic operations
        try (BasicGraphOperations basic = new BasicGraphOperations()) {
            basic.createUsers();
            basic.createRelationships();
            basic.queryFriends();
        }
        
        // Recommendation system
        try (RecommendationSystem rec = new RecommendationSystem()) {
            rec.createProductGraph();
            rec.recommendProducts("Alice");
        }
        
        // Path finding
        try (PathFinding path = new PathFinding()) {
            path.findShortestPath("Alice", "Dave");
            path.findFriendsOfFriends("Alice");
            path.findInfluencers();
        }
        
        // Complex queries
        try (ComplexQueries complex = new ComplexQueries()) {
            complex.analyzeNetwork();
            complex.findCommunities();
            complex.collaborativeFiltering("Alice");
        }
        
        // Graph mutations
        try (GraphMutations mutations = new GraphMutations()) {
            mutations.addUserWithTransaction("Eve", "eve@example.com", 27);
            mutations.createFriendship("Alice", "Eve");
        }
        
        System.out.println("\n✅ All Neo4j examples completed!");
    }
}
