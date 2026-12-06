
package com.mycompany.aus.semestralka2.hashing;

import com.mycompany.aus.semestralka2.model.BinaryData;
import com.mycompany.aus.semestralka2.model.Block;
import com.mycompany.aus.semestralka2.model.ExternalNode;
import com.mycompany.aus.semestralka2.model.InternalNode;
import com.mycompany.aus.semestralka2.model.Record;
import com.mycompany.aus.semestralka2.model.TrieNode;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public class DynamicHashFile<T extends BinaryData> implements AutoCloseable {
    private static final int HASH_LENGTH = Integer.SIZE;
    private static final byte INTERNAL_NODE = 0;
    private static final byte EXTERNAL_NODE = 1;
    private TrieNode root;
    private final int blockCapacity;
    private final int blockFactor;
    private final BlockFile<T> blockFile;
    private final String triePath;
    private final Supplier<T> factory;

    public DynamicHashFile(String dataPath, String triePath, int blockFactor, Supplier<T> factory) {
        this(dataPath, triePath, computeBlockSize(blockFactor, factory),
            new ExternalNode(),
            true,
            factory
        );
    }

    private DynamicHashFile(String dataPath, String triePath, int blockCapacity, TrieNode root, boolean createNew, Supplier<T> factory) {
        validateBlockCapacity(blockCapacity);
        this.blockCapacity = blockCapacity;
        this.blockFactor = Block.blockFactorFor(blockCapacity, recordSize(factory));
        this.triePath = triePath;
        this.root = root;
        this.factory = factory;
        this.blockFile = new BlockFile<>(dataPath, blockCapacity, createNew, factory);
    }

    private static <T extends BinaryData> int recordSize(Supplier<T> factory) {
        T sample = factory.get();
        if (sample == null) {
            throw new IllegalArgumentException("Factory vrátila null.");
        }
        return sample.getSizeInBytes();
    }

    private static <T extends BinaryData> int computeBlockSize(int blockFactor, Supplier<T> factory
    ) {
        if (blockFactor <= 0) {
            throw new IllegalArgumentException("Blokovací faktor musí byť kladný.");
        }
        return Block.blockSizeFor(blockFactor, recordSize(factory));
    }

    private static void validateBlockCapacity(int blockCapacity) {
        if (blockCapacity <= Block.HEADER_SIZE) {
            throw new IllegalArgumentException("Kapacita bloku musí byť väčšia ako hlavička.");
        }
    }

    public int getBlockFactor() {
        return blockFactor;
    }

    public static <T extends BinaryData> DynamicHashFile<T> load(String dataPath, String triePath, Supplier<T> factory) {
        try (DataInputStream input = new DataInputStream(
            new BufferedInputStream(new FileInputStream(triePath))
        )) {
            int blockCapacity = input.readInt();
            TrieNode root = readTrie(input);
            return new DynamicHashFile<>(dataPath, triePath, blockCapacity, root, false, factory);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static TrieNode readTrie(DataInputStream input) throws IOException {
        Deque<InternalNode> pending = new ArrayDeque<>();
        TrieNode root = null;

        do {
            TrieNode node = readNode(input);
            if (pending.isEmpty()) {
                root = node;
            } else {
                attachNode(pending, node);
            }

            if (node instanceof InternalNode) {
                pending.push((InternalNode) node);
            }
        } while (!pending.isEmpty());
        return root;
    }

    private static TrieNode readNode(DataInputStream input) throws IOException {
        byte nodeType = input.readByte();

        if (nodeType == INTERNAL_NODE) {
            return new InternalNode();
        }

        if (nodeType == EXTERNAL_NODE) {
            return new ExternalNode(input.readInt());
        }
        throw new IOException("Neznámy typ uzla v Trie.");
    }

    private static void attachNode(Deque<InternalNode> pending, TrieNode node) {
        InternalNode parent = pending.peek();
        if (parent.getLeft() == null) {
            parent.setLeft(node);
            node.setParent(parent);
            return;
        }
        parent.setRight(node);
        node.setParent(parent);
        pending.pop();
    }

    public void saveTrie() {
        try (DataOutputStream output = new DataOutputStream(
                new BufferedOutputStream(new FileOutputStream(triePath))
        )) {
            output.writeInt(blockCapacity);
            writeTrie(output);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void writeTrie(DataOutputStream output) throws IOException {
        Deque<TrieNode> stack = new ArrayDeque<>();
        stack.push(root);
        while (!stack.isEmpty()) {
            TrieNode node = stack.pop();
            if (node instanceof InternalNode) {
                InternalNode internal = (InternalNode) node;
                output.writeByte(INTERNAL_NODE);
                stack.push(internal.getRight());
                stack.push(internal.getLeft());
            } else {
                ExternalNode external = (ExternalNode) node;
                output.writeByte(EXTERNAL_NODE);
                output.writeInt(external.getBlockIndex());
            }
        }
    }

    @Override
    public void close() {
        saveTrie();
        blockFile.close();
    }

    private String toBinary(int key) {
        String binary = Integer.toBinaryString(key);
        return "0".repeat(HASH_LENGTH - binary.length()) + binary;
    }

    private ExternalNode findLeaf(String binaryKey) {
        TrieNode current = root;
        for (int i = 0; i < binaryKey.length(); i++) {
            if (current instanceof ExternalNode) {
                return (ExternalNode) current;
            }
            InternalNode internal = (InternalNode) current;
            if (binaryKey.charAt(i) == '0') {
                current = internal.getLeft();
            } else {
                current = internal.getRight();
            }
        }
        return (ExternalNode) current;
    }

    // get all records
    public List<T> getAll() {
        List<T> records = new ArrayList<>();
        Deque<TrieNode> stack = new ArrayDeque<>();
        Set<Integer> visitedBlocks = new HashSet<>();
        stack.push(root);

        while (!stack.isEmpty()) {
            TrieNode current = stack.pop();
            if (current instanceof InternalNode) {
                InternalNode internal = (InternalNode) current;
                stack.push(internal.getRight());
                stack.push(internal.getLeft());
                continue;
            }

            ExternalNode external = (ExternalNode) current;
            if (!external.hasBlock()) {
                continue;
            }

            int blockIndex = external.getBlockIndex();
            if (!visitedBlocks.add(blockIndex)) {
                continue;
            }

            Block<T> block = blockFile.readBlock(blockIndex);
            for (Record<T> record : block.getRecords()) {
                records.add(record.getKey());
            }
        }
        return records;
    }


    // insert
    public void insert(T key) {
        if (key == null) {
            throw new IllegalArgumentException("Kľúč nesmie byť null.");
        }

        Record<T> newRecord = new Record<>(key);
        validateRecordSize(newRecord);
        int hashKey = key.getKey();
        ExternalNode leaf = findLeaf(toBinary(hashKey));
        Block<T> block = readOrCreateBlock(leaf);
        validateUniqueKey(block, hashKey);

        if (block.canFit(newRecord)) {
            block.addRecord(newRecord);
            block.setDepth(getDepth(leaf));
            blockFile.writeBlock(leaf.getBlockIndex(), block);
            return;
        }
        splitBlock(leaf, block.getRecords(), newRecord);
    }

    private void validateRecordSize(Record<T> record) {
        if (record.getSizeInBytes() + Block.HEADER_SIZE > blockCapacity) {
            throw new IllegalArgumentException("Záznam je väčší ako kapacita dátového bloku.");
        }
    }

    private Block<T> readOrCreateBlock(ExternalNode leaf) {
        if (leaf.hasBlock()) {
            return blockFile.readBlock(leaf.getBlockIndex());
        }
        leaf.setBlockIndex(blockFile.allocateBlock());
        return new Block<>(blockCapacity, factory);
    }

    private void validateUniqueKey(Block<T> block, int key) {
        for (Record<T> record : block.getRecords()) {
            if (record.getKey().getKey() == key) {
                throw new IllegalArgumentException("Záznam s kľúčom " + key + " už existuje.");
            }
        }
    }

    // Split
    private void splitBlock(ExternalNode leaf, List<Record<T>> existingRecords, Record<T> newRecord) {
        List<Record<T>> records = new ArrayList<>(existingRecords);
        records.add(newRecord);
        int depth = getDepth(leaf);

        while (true) {
            if (depth >= HASH_LENGTH) {
                throw new IllegalStateException("Nie je možné rozdeliť blok: binárne kľúče sú rovnaké.");
            }

            List<Record<T>> leftRecords = new ArrayList<>();
            List<Record<T>> rightRecords = new ArrayList<>();
            distributeRecords(records, depth, leftRecords, rightRecords);
            int reusableBlockIndex = leaf.getBlockIndex();
            InternalNode internal = new InternalNode();
            replaceNode(leaf, internal);
            ExternalNode left = new ExternalNode();
            ExternalNode right = new ExternalNode();
            internal.setLeft(left);
            internal.setRight(right);
            left.setParent(internal);
            right.setParent(internal);

            reusableBlockIndex = assignBlock(
                    left,
                    leftRecords,
                    reusableBlockIndex
            );
            assignBlock(right, rightRecords, reusableBlockIndex);
            boolean leftFits = fitsInBlock(leftRecords);
            boolean rightFits = fitsInBlock(rightRecords);

            if (leftFits && !leftRecords.isEmpty()) {
                writeLeaf(left, leftRecords, depth + 1);
            }

            if (rightFits && !rightRecords.isEmpty()) {
                writeLeaf(right, rightRecords, depth + 1);
            }

            if (leftFits && rightFits) {
                return;
            }

            if (!leftFits) {
                leaf = left;
                records = leftRecords;
            } else {
                leaf = right;
                records = rightRecords;
            }
            depth++;
        }
    }

    private void distributeRecords(List<Record<T>> records, int depth, List<Record<T>> leftRecords, List<Record<T>> rightRecords) {
        for (Record<T> record : records) {
            String binaryKey = toBinary(record.getKey().getKey());

            if (binaryKey.charAt(depth) == '0') {
                leftRecords.add(record);
            } else {
                rightRecords.add(record);
            }
        }
    }

    private int assignBlock(ExternalNode leaf, List<Record<T>> records, int reusableBlockIndex
    ) {
        if (records.isEmpty()) {
            return reusableBlockIndex;
        }

        if (reusableBlockIndex != ExternalNode.NO_BLOCK) {
            leaf.setBlockIndex(reusableBlockIndex);
            return ExternalNode.NO_BLOCK;
        }

        leaf.setBlockIndex(blockFile.allocateBlock());
        return ExternalNode.NO_BLOCK;
    }

    // find
    public Record<T> find(int key) {
        ExternalNode leaf = findLeaf(toBinary(key));

        if (!leaf.hasBlock()) {
            return null;
        }

        Block<T> block = blockFile.readBlock(leaf.getBlockIndex());

        for (Record<T> record : block.getRecords()) {
            if (record.getKey().getKey() == key) {
                return record;
            }
        }
        return null;
    }

    // delete
    public boolean delete(int key) {
        ExternalNode leaf = findLeaf(toBinary(key));

        if (!leaf.hasBlock()) {
            return false;
        }
        int blockIndex = leaf.getBlockIndex();
        Block<T> block = blockFile.readBlock(blockIndex);

        if (!block.removeRecord(key)) {
            return false;
        }

        if (block.isEmpty()) {
            leaf.setBlockIndex(ExternalNode.NO_BLOCK);
            blockFile.deleteBlock(blockIndex);
        } else {
            blockFile.writeBlock(blockIndex, block);
        }

        mergeUpwards(leaf);
        saveTrie();
        return true;
    }

    // merge
    private void mergeUpwards(ExternalNode leaf) {
        TrieNode current = leaf;

        while (current.getParent() != null) {
            InternalNode parent = current.getParent();
            TrieNode sibling = getSibling(parent, current);

            if (!(sibling instanceof ExternalNode)) {
                return;
            }

            ExternalNode currentLeaf = (ExternalNode) current;
            ExternalNode siblingLeaf = (ExternalNode) sibling;
            List<Record<T>> mergedRecords = readRecords(currentLeaf, siblingLeaf);

            if (mergedRecords == null || !fitsInBlock(mergedRecords)) {
                return;
            }

            int keptBlockIndex = getKeptBlockIndex(currentLeaf, siblingLeaf);
            writeMergedBlock(mergedRecords, keptBlockIndex, getDepth(parent));
            ExternalNode mergedLeaf = new ExternalNode(keptBlockIndex);
            replaceNode(parent, mergedLeaf);
            releaseUnusedBlocks(currentLeaf, siblingLeaf, keptBlockIndex);
            current = mergedLeaf;
        }
    }

    private TrieNode getSibling(InternalNode parent, TrieNode node) {
        return parent.getLeft() == node ? parent.getRight() : parent.getLeft();
    }

    private List<Record<T>> readRecords(ExternalNode first, ExternalNode second) {
        List<Record<T>> records = new ArrayList<>();

        if (first.hasBlock()) {
            Block<T> block = blockFile.readBlock(first.getBlockIndex());
            records.addAll(block.getRecords());
        }

        if (second.hasBlock()) {
            if (first.getBlockIndex() == second.getBlockIndex()) {
                return null;
            }
            Block<T> block = blockFile.readBlock(second.getBlockIndex());
            records.addAll(block.getRecords());
        }
        return records;
    }

    private int getKeptBlockIndex(ExternalNode first, ExternalNode second) {
        if (first.hasBlock()) {
            return first.getBlockIndex();
        }

        if (second.hasBlock()) {
            return second.getBlockIndex();
        }
        return ExternalNode.NO_BLOCK;
    }

    private void writeMergedBlock(List<Record<T>> records, int blockIndex, int depth) {
        if (blockIndex == ExternalNode.NO_BLOCK) {
            return;
        }

        Block<T> mergedBlock = new Block<>(blockCapacity, factory);
        mergedBlock.setDepth(depth);

        for (Record<T> record : records) {
            mergedBlock.addRecord(record);
        }
        blockFile.writeBlock(blockIndex, mergedBlock);
    }

    private void releaseUnusedBlocks(ExternalNode first, ExternalNode second, int keptBlockIndex) {
        if (first.hasBlock() && first.getBlockIndex() != keptBlockIndex) {
            blockFile.deleteBlock(first.getBlockIndex());
        }

        if (second.hasBlock() && second.getBlockIndex() != keptBlockIndex) {
            blockFile.deleteBlock(second.getBlockIndex());
        }
    }

    // block operations
    private boolean fitsInBlock(List<Record<T>> records) {
        Block<T> block = new Block<>(blockCapacity, factory);
        return block.canFitAll(records);
    }

    private void writeLeaf(ExternalNode leaf, List<Record<T>> records, int depth) {
        Block<T> block = new Block<>(blockCapacity, factory);
        block.setDepth(depth);

        for (Record<T> record : records) {
            block.addRecord(record);
        }

        blockFile.writeBlock(leaf.getBlockIndex(), block);
    }

    private int getDepth(TrieNode node) {
        int depth = 0;
        while (node.getParent() != null) {
            depth++;
            node = node.getParent();
        }
        return depth;
    }

    private void replaceNode(TrieNode oldNode, TrieNode newNode) {
        InternalNode parent = oldNode.getParent();
        newNode.setParent(parent);

        if (parent == null) {
            root = newNode;
        } else if (parent.getLeft() == oldNode) {
            parent.setLeft(newNode);
        } else {
            parent.setRight(newNode);
        }
    }

    // statistics
    public long getReadCount() {
        return blockFile.getReadCount();
    }

    public long getWriteCount() {
        return blockFile.getWriteCount();
    }

    public int getBlockCount() {
        return blockFile.getBlockCount();
    }

    public int getFreeBlockCount() {
        return blockFile.getFreeBlockCount();
    }

    // print
    public void printFile() {
        System.out.println("\n========== DYNAMIC HASH FILE ==========");
        System.out.println("Block factor: " + blockFactor + ", block size: " + blockCapacity + " B");
        Deque<TrieNode> stack = new ArrayDeque<>();
        Set<Integer> printedBlocks = new HashSet<>();
        stack.push(root);
        int occupiedBlockCount = 0;

        while (!stack.isEmpty()) {
            TrieNode current = stack.pop();

            if (current instanceof InternalNode) {
                InternalNode internal = (InternalNode) current;
                stack.push(internal.getRight());
                stack.push(internal.getLeft());
                continue;
            }

            ExternalNode external = (ExternalNode) current;
            if (!external.hasBlock()) {
                continue;
            }

            int blockIndex = external.getBlockIndex();
            if (!printedBlocks.add(blockIndex)) {
                continue;
            }

            printBlock(blockIndex);
            occupiedBlockCount++;
        }
        printBlockStatistics(occupiedBlockCount);
    }

    private void printBlock(int blockIndex) {
        Block<T> block = blockFile.readBlock(blockIndex);
        List<String> keys = new ArrayList<>();

        for (Record<T> record : block.getRecords()) {
            keys.add("KEY-" + record.getKey().getKey());
        }

        System.out.println("\n========== BLOCK " + blockIndex + " ==========");
        System.out.println("Storage position : " + blockFile.getBlockOffset(blockIndex) + " bytes");
        System.out.println("Directory depth  : " + block.getDepth() + " levels");
        System.out.println("Record occupancy : " + block.getRecordCount() + " of " + blockFactor);
        System.out.println("Occupancy rate   : " + String.format("%.2f",(double) block.getRecordCount() / blockFactor * 100) + "%");
        System.out.println("Stored keys      : " + String.join(" | ", keys));
        System.out.println("==========================================");
    }

    private void printBlockStatistics(int occupiedBlockCount) {
        System.out.println("\n=======================================");
        System.out.println("Occupied blocks: " + occupiedBlockCount);
        System.out.println("All block positions: " + blockFile.getBlockCount());
        System.out.println("Free blocks: " + blockFile.getFreeBlockCount());
        System.out.println("=======================================");
    }
}
