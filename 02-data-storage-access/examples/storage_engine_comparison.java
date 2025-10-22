import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import java.nio.file.*;

/**
 * ============================================
 * Storage Engine Comparison
 * B-Tree vs LSM-Tree Performance Analysis
 * ============================================
 */
public class StorageEngineComparison {
    
    /**
     * 🟢 BASIC: Simple B-Tree simulation
     */
    static class SimpleBTree {
        private final TreeMap<Integer, String> tree = new TreeMap<>();
        private int writeCount = 0;
        private int readCount = 0;
        
        public void put(int key, String value) {
            tree.put(key, value);
            writeCount++;
            // Simulate disk write
            simulateDiskWrite();
        }
        
        public String get(int key) {
            readCount++;
            // Simulate disk read
            simulateDiskRead();
            return tree.get(key);
        }
        
        private void simulateDiskWrite() {
            try {
                Thread.sleep(1); // 1ms disk write
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        private void simulateDiskRead() {
            try {
                Thread.sleep(1); // 1ms disk read
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        public void printStats() {
            System.out.println("B-Tree Stats:");
            System.out.println("  Total writes: " + writeCount);
            System.out.println("  Total reads: " + readCount);
            System.out.println("  Tree size: " + tree.size());
        }
    }
    
    /**
     * 🟡 INTERMEDIATE: LSM-Tree simulation
     */
    static class SimpleLSMTree {
        private final TreeMap<Integer, String> memTable = new TreeMap<>();
        private final List<TreeMap<Integer, String>> sstables = new ArrayList<>();
        private final int memTableThreshold = 1000;
        private int writeCount = 0;
        private int readCount = 0;
        private int flushCount = 0;
        private int compactionCount = 0;
        
        public void put(int key, String value) {
            memTable.put(key, value);
            writeCount++;
            
            // Flush to SSTable when memTable is full
            if (memTable.size() >= memTableThreshold) {
                flush();
            }
        }
        
        private void flush() {
            TreeMap<Integer, String> newSSTable = new TreeMap<>(memTable);
            sstables.add(newSSTable);
            memTable.clear();
            flushCount++;
            
            // Simulate disk write (sequential)
            simulateSequentialWrite(newSSTable.size());
            
            // Trigger compaction if too many SSTables
            if (sstables.size() > 5) {
                compact();
            }
        }
        
        private void compact() {
            if (sstables.size() < 2) return;
            
            // Merge first two SSTables
            TreeMap<Integer, String> merged = new TreeMap<>();
            merged.putAll(sstables.get(0));
            merged.putAll(sstables.get(1));
            
            sstables.remove(0);
            sstables.remove(0);
            sstables.add(0, merged);
            
            compactionCount++;
            
            // Simulate compaction I/O
            simulateSequentialWrite(merged.size());
        }
        
        public String get(int key) {
            readCount++;
            
            // Check memTable first
            if (memTable.containsKey(key)) {
                return memTable.get(key);
            }
            
            // Check SSTables (newest first)
            for (int i = sstables.size() - 1; i >= 0; i--) {
                simulateDiskRead();
                if (sstables.get(i).containsKey(key)) {
                    return sstables.get(i).get(key);
                }
            }
            
            return null;
        }
        
        private void simulateSequentialWrite(int items) {
            try {
                Thread.sleep(items / 1000); // Sequential write is fast
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        private void simulateDiskRead() {
            try {
                Thread.sleep(1); // 1ms disk read
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        public void printStats() {
            System.out.println("LSM-Tree Stats:");
            System.out.println("  Total writes: " + writeCount);
            System.out.println("  Total reads: " + readCount);
            System.out.println("  Flushes: " + flushCount);
            System.out.println("  Compactions: " + compactionCount);
            System.out.println("  MemTable size: " + memTable.size());
            System.out.println("  SSTable count: " + sstables.size());
        }
    }
    
    /**
     * 🔴 ADVANCED: Performance benchmark
     */
    static class PerformanceBenchmark {
        
        public void runWriteHeavyBenchmark() {
            System.out.println("\n=== Write-Heavy Workload ===\n");
            
            int operations = 10000;
            
            // B-Tree benchmark
            SimpleBTree btree = new SimpleBTree();
            long btreeStart = System.currentTimeMillis();
            
            for (int i = 0; i < operations; i++) {
                btree.put(i, "value_" + i);
            }
            
            long btreeTime = System.currentTimeMillis() - btreeStart;
            
            // LSM-Tree benchmark
            SimpleLSMTree lsm = new SimpleLSMTree();
            long lsmStart = System.currentTimeMillis();
            
            for (int i = 0; i < operations; i++) {
                lsm.put(i, "value_" + i);
            }
            
            long lsmTime = System.currentTimeMillis() - lsmStart;
            
            // Results
            System.out.println("Results for " + operations + " writes:");
            System.out.println("  B-Tree time: " + btreeTime + "ms");
            System.out.println("  LSM-Tree time: " + lsmTime + "ms");
            System.out.println("  Winner: " + (lsmTime < btreeTime ? "LSM-Tree" : "B-Tree"));
            System.out.println("  Speedup: " + String.format("%.2fx", (double)btreeTime / lsmTime));
            
            System.out.println();
            btree.printStats();
            System.out.println();
            lsm.printStats();
        }
        
        public void runReadHeavyBenchmark() {
            System.out.println("\n=== Read-Heavy Workload ===\n");
            
            int writeOps = 5000;
            int readOps = 10000;
            
            // Prepare B-Tree
            SimpleBTree btree = new SimpleBTree();
            for (int i = 0; i < writeOps; i++) {
                btree.put(i, "value_" + i);
            }
            
            // Prepare LSM-Tree
            SimpleLSMTree lsm = new SimpleLSMTree();
            for (int i = 0; i < writeOps; i++) {
                lsm.put(i, "value_" + i);
            }
            
            Random random = new Random(42);
            
            // B-Tree reads
            long btreeStart = System.currentTimeMillis();
            for (int i = 0; i < readOps; i++) {
                int key = random.nextInt(writeOps);
                btree.get(key);
            }
            long btreeTime = System.currentTimeMillis() - btreeStart;
            
            // LSM-Tree reads
            random = new Random(42); // Reset for fair comparison
            long lsmStart = System.currentTimeMillis();
            for (int i = 0; i < readOps; i++) {
                int key = random.nextInt(writeOps);
                lsm.get(key);
            }
            long lsmTime = System.currentTimeMillis() - lsmStart;
            
            // Results
            System.out.println("Results for " + readOps + " reads:");
            System.out.println("  B-Tree time: " + btreeTime + "ms");
            System.out.println("  LSM-Tree time: " + lsmTime + "ms");
            System.out.println("  Winner: " + (btreeTime < lsmTime ? "B-Tree" : "LSM-Tree"));
            System.out.println("  Speedup: " + String.format("%.2fx", (double)lsmTime / btreeTime));
        }
        
        public void runMixedWorkload() {
            System.out.println("\n=== Mixed Workload (70% reads, 30% writes) ===\n");
            
            int operations = 10000;
            int writeRatio = 30; // 30% writes
            
            SimpleBTree btree = new SimpleBTree();
            SimpleLSMTree lsm = new SimpleLSMTree();
            
            Random random = new Random(42);
            
            // B-Tree mixed workload
            long btreeStart = System.currentTimeMillis();
            for (int i = 0; i < operations; i++) {
                if (random.nextInt(100) < writeRatio) {
                    btree.put(i, "value_" + i);
                } else {
                    int key = random.nextInt(Math.max(1, i));
                    btree.get(key);
                }
            }
            long btreeTime = System.currentTimeMillis() - btreeStart;
            
            // LSM-Tree mixed workload
            random = new Random(42); // Reset
            long lsmStart = System.currentTimeMillis();
            for (int i = 0; i < operations; i++) {
                if (random.nextInt(100) < writeRatio) {
                    lsm.put(i, "value_" + i);
                } else {
                    int key = random.nextInt(Math.max(1, i));
                    lsm.get(key);
                }
            }
            long lsmTime = System.currentTimeMillis() - lsmStart;
            
            // Results
            System.out.println("Results for " + operations + " mixed operations:");
            System.out.println("  B-Tree time: " + btreeTime + "ms");
            System.out.println("  LSM-Tree time: " + lsmTime + "ms");
            System.out.println("  Winner: " + (btreeTime < lsmTime ? "B-Tree" : "LSM-Tree"));
        }
    }
    
    /**
     * 🔴 ADVANCED: Write amplification analysis
     */
    static class WriteAmplificationAnalysis {
        
        static class WriteStats {
            int logicalWrites = 0;
            int physicalWrites = 0;
            
            double getAmplification() {
                return logicalWrites == 0 ? 0 : (double)physicalWrites / logicalWrites;
            }
        }
        
        public void analyzeBTreeAmplification() {
            System.out.println("\n=== B-Tree Write Amplification ===\n");
            
            WriteStats stats = new WriteStats();
            
            // Simulate 1000 writes
            int writes = 1000;
            int pageSize = 8192; // 8KB pages
            int recordSize = 100; // 100 bytes per record
            
            stats.logicalWrites = writes * recordSize;
            
            // Each write may trigger:
            // 1. WAL write (record size)
            // 2. Data page write (full page)
            // 3. Index page updates (multiple pages)
            
            int walWrites = writes * recordSize;
            int dataPageWrites = (writes / (pageSize / recordSize)) * pageSize;
            int indexPageWrites = (writes / 100) * pageSize * 3; // Assume 3 index levels
            
            stats.physicalWrites = walWrites + dataPageWrites + indexPageWrites;
            
            System.out.println("Logical writes: " + formatBytes(stats.logicalWrites));
            System.out.println("Physical writes:");
            System.out.println("  WAL: " + formatBytes(walWrites));
            System.out.println("  Data pages: " + formatBytes(dataPageWrites));
            System.out.println("  Index pages: " + formatBytes(indexPageWrites));
            System.out.println("  Total: " + formatBytes(stats.physicalWrites));
            System.out.println("Write amplification: " + 
                             String.format("%.1fx", stats.getAmplification()));
        }
        
        public void analyzeLSMAmplification() {
            System.out.println("\n=== LSM-Tree Write Amplification ===\n");
            
            WriteStats stats = new WriteStats();
            
            int writes = 1000;
            int recordSize = 100;
            
            stats.logicalWrites = writes * recordSize;
            
            // LSM writes:
            // 1. WAL write (record size)
            // 2. MemTable flush (once per threshold)
            // 3. Compactions (multiple levels)
            
            int walWrites = writes * recordSize;
            int flushes = writes / 1000; // Flush every 1000 records
            int flushWrites = flushes * 1000 * recordSize;
            int compactionWrites = flushWrites * 2; // Assume 2x compaction factor
            
            stats.physicalWrites = walWrites + flushWrites + compactionWrites;
            
            System.out.println("Logical writes: " + formatBytes(stats.logicalWrites));
            System.out.println("Physical writes:");
            System.out.println("  WAL: " + formatBytes(walWrites));
            System.out.println("  Flushes: " + formatBytes(flushWrites));
            System.out.println("  Compactions: " + formatBytes(compactionWrites));
            System.out.println("  Total: " + formatBytes(stats.physicalWrites));
            System.out.println("Write amplification: " + 
                             String.format("%.1fx", stats.getAmplification()));
        }
        
        private String formatBytes(int bytes) {
            if (bytes < 1024) return bytes + " B";
            if (bytes < 1024 * 1024) return String.format("%.2f KB", bytes / 1024.0);
            return String.format("%.2f MB", bytes / (1024.0 * 1024));
        }
    }
    
    /**
     * 🔴 ADVANCED: Space amplification comparison
     */
    static class SpaceAmplificationAnalysis {
        
        public void compareSpaceUsage() {
            System.out.println("\n=== Space Amplification Comparison ===\n");
            
            int records = 100000;
            int recordSize = 100; // bytes
            int logicalSize = records * recordSize;
            
            // B-Tree space usage
            int btreeDataSize = logicalSize;
            int btreeIndexSize = (int)(logicalSize * 0.2); // 20% overhead for indexes
            int btreeFragmentation = (int)(logicalSize * 0.1); // 10% fragmentation
            int btreeTotal = btreeDataSize + btreeIndexSize + btreeFragmentation;
            
            // LSM-Tree space usage
            int lsmDataSize = logicalSize;
            int lsmObsoleteData = (int)(logicalSize * 0.3); // 30% obsolete before compaction
            int lsmBloomFilters = (int)(logicalSize * 0.01); // 1% for bloom filters
            int lsmTotal = lsmDataSize + lsmObsoleteData + lsmBloomFilters;
            
            System.out.println("Logical data size: " + formatMB(logicalSize));
            System.out.println();
            
            System.out.println("B-Tree space usage:");
            System.out.println("  Data: " + formatMB(btreeDataSize));
            System.out.println("  Indexes: " + formatMB(btreeIndexSize));
            System.out.println("  Fragmentation: " + formatMB(btreeFragmentation));
            System.out.println("  Total: " + formatMB(btreeTotal));
            System.out.println("  Amplification: " + 
                             String.format("%.2fx", (double)btreeTotal / logicalSize));
            System.out.println();
            
            System.out.println("LSM-Tree space usage:");
            System.out.println("  Data: " + formatMB(lsmDataSize));
            System.out.println("  Obsolete data: " + formatMB(lsmObsoleteData));
            System.out.println("  Bloom filters: " + formatMB(lsmBloomFilters));
            System.out.println("  Total: " + formatMB(lsmTotal));
            System.out.println("  Amplification: " + 
                             String.format("%.2fx", (double)lsmTotal / logicalSize));
        }
        
        private String formatMB(int bytes) {
            return String.format("%.2f MB", bytes / (1024.0 * 1024));
        }
    }
    
    /**
     * Main method to run all comparisons
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║  Storage Engine Comparison             ║");
        System.out.println("╚════════════════════════════════════════╝");
        
        // Performance benchmarks
        PerformanceBenchmark benchmark = new PerformanceBenchmark();
        benchmark.runWriteHeavyBenchmark();
        benchmark.runReadHeavyBenchmark();
        benchmark.runMixedWorkload();
        
        // Write amplification analysis
        WriteAmplificationAnalysis writeAmp = new WriteAmplificationAnalysis();
        writeAmp.analyzeBTreeAmplification();
        writeAmp.analyzeLSMAmplification();
        
        // Space amplification analysis
        SpaceAmplificationAnalysis spaceAmp = new SpaceAmplificationAnalysis();
        spaceAmp.compareSpaceUsage();
        
        System.out.println("\n✅ All storage engine comparisons completed!");
    }
}
