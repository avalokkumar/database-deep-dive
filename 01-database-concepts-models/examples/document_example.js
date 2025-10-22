/**
 * ============================================
 * Document Database Example (MongoDB)
 * E-commerce System with Embedded Documents
 * ============================================
 */

// Connect to MongoDB
// const { MongoClient } = require('mongodb');
// const client = new MongoClient('mongodb://localhost:27017');

// ============================================
// 1. DOCUMENT STRUCTURE - EMBEDDED APPROACH
// ============================================

// Customer document with embedded orders
const customerWithOrders = {
  _id: ObjectId("507f1f77bcf86cd799439011"),
  email: "alice@example.com",
  name: "Alice Johnson",
  phone: "555-0101",
  address: {
    street: "123 Main St",
    city: "Springfield",
    state: "IL",
    zipCode: "62701"
  },
  createdAt: new Date("2024-01-15"),
  orders: [
    {
      orderId: "ORD-001",
      orderDate: new Date("2024-01-20"),
      status: "delivered",
      totalAmount: 1029.98,
      shippingAddress: {
        street: "123 Main St",
        city: "Springfield",
        state: "IL",
        zipCode: "62701"
      },
      items: [
        {
          productId: "PROD-101",
          productName: "Dell Laptop",
          quantity: 1,
          unitPrice: 999.99,
          subtotal: 999.99
        },
        {
          productId: "PROD-103",
          productName: "Wireless Mouse",
          quantity: 1,
          unitPrice: 29.99,
          subtotal: 29.99
        }
      ]
    }
  ],
  preferences: {
    newsletter: true,
    notifications: {
      email: true,
      sms: false
    }
  },
  loyaltyPoints: 1029
};

// ============================================
// 2. PRODUCT CATALOG - FLEXIBLE SCHEMA
// ============================================

// Electronics product with specific attributes
const electronicsProduct = {
  _id: ObjectId("507f1f77bcf86cd799439012"),
  sku: "PROD-101",
  name: "Dell Laptop",
  category: "Electronics",
  subcategory: "Computers",
  price: 999.99,
  stockQuantity: 50,
  isActive: true,
  // Flexible attributes specific to electronics
  specifications: {
    brand: "Dell",
    model: "XPS 15",
    processor: "Intel Core i7",
    ram: "16GB",
    storage: "512GB SSD",
    screenSize: "15.6 inches",
    weight: "4.5 lbs"
  },
  images: [
    "https://example.com/images/dell-laptop-1.jpg",
    "https://example.com/images/dell-laptop-2.jpg"
  ],
  reviews: [
    {
      userId: ObjectId("507f1f77bcf86cd799439011"),
      userName: "Alice Johnson",
      rating: 5,
      comment: "Excellent laptop, very fast!",
      date: new Date("2024-01-25")
    }
  ],
  tags: ["laptop", "dell", "computer", "electronics"],
  createdAt: new Date("2024-01-01"),
  updatedAt: new Date("2024-01-15")
};

// Clothing product with different attributes
const clothingProduct = {
  _id: ObjectId("507f1f77bcf86cd799439013"),
  sku: "PROD-201",
  name: "Cotton T-Shirt",
  category: "Clothing",
  subcategory: "Men",
  price: 19.99,
  stockQuantity: 500,
  isActive: true,
  // Different attributes for clothing
  specifications: {
    brand: "ComfortWear",
    material: "100% Cotton",
    color: "Blue",
    sizes: ["S", "M", "L", "XL"],
    careInstructions: "Machine wash cold, tumble dry low"
  },
  variants: [
    { size: "S", color: "Blue", stock: 100 },
    { size: "M", color: "Blue", stock: 150 },
    { size: "L", color: "Blue", stock: 150 },
    { size: "XL", color: "Blue", stock: 100 }
  ],
  images: [
    "https://example.com/images/tshirt-blue-1.jpg"
  ],
  tags: ["tshirt", "cotton", "clothing", "men"],
  createdAt: new Date("2024-01-01"),
  updatedAt: new Date("2024-01-10")
};

// ============================================
// 3. MONGODB OPERATIONS
// ============================================

// Insert documents
db.customers.insertOne(customerWithOrders);
db.products.insertMany([electronicsProduct, clothingProduct]);

// ============================================
// 4. QUERY EXAMPLES
// ============================================

// Find customer by email
db.customers.findOne({ email: "alice@example.com" });

// Find all active products in Electronics category
db.products.find({
  category: "Electronics",
  isActive: true
}).pretty();

// Find products with price range
db.products.find({
  price: { $gte: 20, $lte: 1000 }
}).sort({ price: 1 });

// Find products by tag
db.products.find({
  tags: "laptop"
});

// Find customer's orders with specific status
db.customers.find({
  "orders.status": "delivered"
}, {
  name: 1,
  email: 1,
  "orders.$": 1  // Project only matching order
});

// ============================================
// 5. AGGREGATION PIPELINE
// ============================================

// Calculate total revenue by category
db.products.aggregate([
  {
    $lookup: {
      from: "customers",
      localField: "_id",
      foreignField: "orders.items.productId",
      as: "orderData"
    }
  },
  {
    $unwind: "$orderData"
  },
  {
    $unwind: "$orderData.orders"
  },
  {
    $unwind: "$orderData.orders.items"
  },
  {
    $match: {
      "$orderData.orders.items.productId": "$_id"
    }
  },
  {
    $group: {
      _id: "$category",
      totalRevenue: { $sum: "$orderData.orders.items.subtotal" },
      itemsSold: { $sum: "$orderData.orders.items.quantity" }
    }
  },
  {
    $sort: { totalRevenue: -1 }
  }
]);

// Get customer purchase statistics
db.customers.aggregate([
  {
    $unwind: "$orders"
  },
  {
    $group: {
      _id: "$_id",
      name: { $first: "$name" },
      email: { $first: "$email" },
      totalOrders: { $sum: 1 },
      totalSpent: { $sum: "$orders.totalAmount" },
      avgOrderValue: { $avg: "$orders.totalAmount" }
    }
  },
  {
    $sort: { totalSpent: -1 }
  }
]);

// Find products with low stock
db.products.find({
  stockQuantity: { $lt: 100 },
  isActive: true
}).sort({ stockQuantity: 1 });

// ============================================
// 6. UPDATE OPERATIONS
// ============================================

// Update product price
db.products.updateOne(
  { sku: "PROD-101" },
  {
    $set: {
      price: 949.99,
      updatedAt: new Date()
    }
  }
);

// Add a new order to customer
db.customers.updateOne(
  { email: "alice@example.com" },
  {
    $push: {
      orders: {
        orderId: "ORD-002",
        orderDate: new Date(),
        status: "pending",
        totalAmount: 89.99,
        items: [
          {
            productId: "PROD-104",
            productName: "Mechanical Keyboard",
            quantity: 1,
            unitPrice: 89.99,
            subtotal: 89.99
          }
        ]
      }
    },
    $inc: { loyaltyPoints: 89 }
  }
);

// Update order status
db.customers.updateOne(
  {
    email: "alice@example.com",
    "orders.orderId": "ORD-002"
  },
  {
    $set: {
      "orders.$.status": "shipped"
    }
  }
);

// Add product review
db.products.updateOne(
  { sku: "PROD-101" },
  {
    $push: {
      reviews: {
        userId: ObjectId("507f1f77bcf86cd799439014"),
        userName: "Bob Smith",
        rating: 4,
        comment: "Good laptop, slightly heavy",
        date: new Date()
      }
    }
  }
);

// ============================================
// 7. INDEXES FOR PERFORMANCE
// ============================================

// Create indexes
db.customers.createIndex({ email: 1 }, { unique: true });
db.customers.createIndex({ "orders.orderId": 1 });
db.products.createIndex({ sku: 1 }, { unique: true });
db.products.createIndex({ category: 1, price: 1 });
db.products.createIndex({ tags: 1 });
db.products.createIndex({ name: "text", "specifications.brand": "text" });

// ============================================
// 8. TEXT SEARCH
// ============================================

// Search products by text
db.products.find({
  $text: { $search: "laptop dell" }
}, {
  score: { $meta: "textScore" }
}).sort({ score: { $meta: "textScore" } });

// ============================================
// 9. TRANSACTIONS (MongoDB 4.0+)
// ============================================

// Start a session for transaction
const session = db.getMongo().startSession();
session.startTransaction();

try {
  // Deduct stock
  db.products.updateOne(
    { sku: "PROD-101" },
    { $inc: { stockQuantity: -1 } },
    { session }
  );
  
  // Create order
  db.customers.updateOne(
    { email: "alice@example.com" },
    {
      $push: {
        orders: {
          orderId: "ORD-003",
          orderDate: new Date(),
          status: "pending",
          totalAmount: 999.99,
          items: [
            {
              productId: "PROD-101",
              productName: "Dell Laptop",
              quantity: 1,
              unitPrice: 999.99,
              subtotal: 999.99
            }
          ]
        }
      }
    },
    { session }
  );
  
  // Commit transaction
  session.commitTransaction();
  print("Transaction committed successfully");
} catch (error) {
  // Rollback on error
  session.abortTransaction();
  print("Transaction aborted:", error);
} finally {
  session.endSession();
}

// ============================================
// 10. SCHEMA VALIDATION
// ============================================

// Add validation rules to collection
db.createCollection("products", {
  validator: {
    $jsonSchema: {
      bsonType: "object",
      required: ["sku", "name", "category", "price", "stockQuantity"],
      properties: {
        sku: {
          bsonType: "string",
          description: "must be a string and is required"
        },
        name: {
          bsonType: "string",
          description: "must be a string and is required"
        },
        category: {
          bsonType: "string",
          description: "must be a string and is required"
        },
        price: {
          bsonType: "double",
          minimum: 0,
          description: "must be a positive number and is required"
        },
        stockQuantity: {
          bsonType: "int",
          minimum: 0,
          description: "must be a non-negative integer and is required"
        },
        isActive: {
          bsonType: "bool",
          description: "must be a boolean if the field exists"
        }
      }
    }
  }
});

// ============================================
// 11. EMBEDDED VS REFERENCED APPROACH
// ============================================

// EMBEDDED APPROACH (used above)
// Pros: Single query, atomic updates, better performance
// Cons: Document size limits (16MB), data duplication

// REFERENCED APPROACH (normalized)
const customerReferenced = {
  _id: ObjectId("507f1f77bcf86cd799439015"),
  email: "bob@example.com",
  name: "Bob Smith",
  phone: "555-0102",
  address: {
    street: "456 Oak Ave",
    city: "Springfield",
    state: "IL",
    zipCode: "62702"
  },
  createdAt: new Date("2024-01-16")
};

const orderReferenced = {
  _id: ObjectId("507f1f77bcf86cd799439016"),
  customerId: ObjectId("507f1f77bcf86cd799439015"),
  orderDate: new Date("2024-01-21"),
  status: "shipped",
  totalAmount: 109.98,
  items: [
    {
      productId: ObjectId("507f1f77bcf86cd799439012"),
      quantity: 1,
      unitPrice: 89.99
    },
    {
      productId: ObjectId("507f1f77bcf86cd799439013"),
      quantity: 1,
      unitPrice: 19.99
    }
  ]
};

// Query with $lookup (join)
db.orders.aggregate([
  {
    $match: { _id: ObjectId("507f1f77bcf86cd799439016") }
  },
  {
    $lookup: {
      from: "customers",
      localField: "customerId",
      foreignField: "_id",
      as: "customer"
    }
  },
  {
    $unwind: "$customer"
  },
  {
    $lookup: {
      from: "products",
      localField: "items.productId",
      foreignField: "_id",
      as: "productDetails"
    }
  }
]);

// ============================================
// 12. PERFORMANCE ANALYSIS
// ============================================

// Explain query execution
db.products.find({ category: "Electronics" }).explain("executionStats");

// Get collection statistics
db.products.stats();

// Get index usage statistics
db.products.aggregate([
  { $indexStats: {} }
]);

print("Document database examples completed!");
