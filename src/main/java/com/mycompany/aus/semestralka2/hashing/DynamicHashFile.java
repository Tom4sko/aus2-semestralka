
package com.mycompany.aus.semestralka2.hashing;

import com.mycompany.aus.semestralka2.model.Block;
import com.mycompany.aus.semestralka2.model.ExternalNode;
import com.mycompany.aus.semestralka2.model.InternalNode;
import com.mycompany.aus.semestralka2.model.Record;
import com.mycompany.aus.semestralka2.model.Serializer;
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

public class DynamicHashFile<T> implements AutoCloseable {

    private TrieNode root;

    private final int blockCapacity;
    private final HashFunction hashFunction;
    private final BlockFile<T> blockFile;
    private final String triePath;
    private final Serializer<T> serializer;

    public DynamicHashFile(
            String dataPath,
            String triePath,
            int blockCapacity,
            Serializer<T> serializer) {

        this(
                dataPath,
                triePath,
                blockCapacity,
                new ExternalNode(),
                true,
                serializer);
    }

    private DynamicHashFile(
            String dataPath,
            String triePath,
            int blockCapacity,
            TrieNode root,
            boolean createNew,
            Serializer<T> serializer) {

        if (blockCapacity <= Block.HEADER_SIZE) {
            throw new IllegalArgumentException(
                    "Kapacita bloku musí byť väčšia ako hlavička.");
        }

        this.blockCapacity = blockCapacity;
        this.triePath = triePath;
        this.hashFunction = new HashFunction();
        this.root = root;
        this.serializer = serializer;

        this.blockFile = new BlockFile<>(
                dataPath,
                blockCapacity,
                createNew,
                serializer);
    }

    public static <T> DynamicHashFile<T> load(
            String dataPath,
            String triePath,
            Serializer<T> serializer) {

        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(
                        new FileInputStream(triePath)))) {

            int capacity = in.readInt();

            Deque<InternalNode> pending = new ArrayDeque<>();
            TrieNode root = null;

            do {
                TrieNode node;

                if (in.readByte() == 0) {
                    node = new InternalNode();
                } else {
                    node = new ExternalNode(in.readInt());
                }

                if (pending.isEmpty()) {
                    root = node;
                } else {
                    InternalNode parent = pending.peek();

                    if (parent.getLeft() == null) {
                        parent.setLeft(node);
                    } else {
                        parent.setRight(node);
                        pending.pop();
                    }
                }

                if (node instanceof InternalNode) {
                    pending.push((InternalNode) node);
                }

            } while (!pending.isEmpty());

            return new DynamicHashFile<>(
                    dataPath,
                    triePath,
                    capacity,
                    root,
                    false,
                    serializer);

        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void saveTrie() {

        try (DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(
                        new FileOutputStream(triePath)))) {

            out.writeInt(blockCapacity);

            Deque<TrieNode> stack = new ArrayDeque<>();
            stack.push(root);

            while (!stack.isEmpty()) {

                TrieNode node = stack.pop();

                if (node instanceof InternalNode) {

                    InternalNode internal = (InternalNode) node;

                    out.writeByte(0);

                    stack.push(internal.getRight());
                    stack.push(internal.getLeft());

                } else {

                    ExternalNode external = (ExternalNode) node;

                    out.writeByte(1);
                    out.writeInt(external.getBlockIndex());
                }
            }

        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void close() {
        saveTrie();
        blockFile.close();
    }

    private ExternalNode findLeaf(String hash) {

        TrieNode current = root;

        for (int i = 0; i < hash.length(); i++) {

            if (current instanceof ExternalNode) {
                return (ExternalNode) current;
            }

            InternalNode internal = (InternalNode) current;

            if (hash.charAt(i) == '0') {
                current = internal.getLeft();
            } else {
                current = internal.getRight();
            }
        }

        return (ExternalNode) current;
    }

    // =====================================================
    // INSERT
    // =====================================================

    public void insert(int key, T data) {

        Record<T> newRecord = new Record<>(key, data);

        if (newRecord.getSizeInBytes(serializer)
                + Block.HEADER_SIZE > blockCapacity) {

            throw new IllegalArgumentException(
                    "Záznam je väčší ako kapacita dátového bloku.");
        }

        String hash = hashFunction.hash(key);
        ExternalNode leaf = findLeaf(hash);

        Block<T> block;

        if (!leaf.hasBlock()) {

            leaf.setBlockIndex(blockFile.allocateBlock());

            block = new Block<>(
                    blockCapacity,
                    serializer);

        } else {

            block = blockFile.readBlock(
                    leaf.getBlockIndex());
        }

        for (Record<T> record : block.getRecords()) {

            if (record.getKey() == key) {
                throw new IllegalArgumentException(
                        "Záznam s kľúčom " + key + " už existuje.");
            }
        }

        if (block.canFit(newRecord)) {

            block.addRecord(newRecord);
            block.setDepth(getDepth(leaf));

            blockFile.writeBlock(
                    leaf.getBlockIndex(),
                    block);

            return;
        }

        splitBlock(
                leaf,
                block.getRecords(),
                newRecord);
    }

    private void splitBlock(
            ExternalNode leaf,
            List<Record<T>> existing,
            Record<T> newRecord) {

        List<Record<T>> records = new ArrayList<>(existing);
        records.add(newRecord);

        int depth = getDepth(leaf);
        int maxDepth = hashFunction.hash(
                newRecord.getKey()).length();

        while (true) {

            if (depth >= maxDepth) {
                throw new IllegalStateException(
                        "Nie je možné rozdeliť blok: hash hodnoty sú rovnaké.");
            }

            List<Record<T>> leftRecords = new ArrayList<>();
            List<Record<T>> rightRecords = new ArrayList<>();

            for (Record<T> record : records) {

                String hash = hashFunction.hash(
                        record.getKey());

                if (hash.charAt(depth) == '0') {
                    leftRecords.add(record);
                } else {
                    rightRecords.add(record);
                }
            }

            int freeIndex = leaf.getBlockIndex();

            InternalNode internal = new InternalNode();
            replaceNode(leaf, internal);

            ExternalNode left = new ExternalNode();
            ExternalNode right = new ExternalNode();

            internal.setLeft(left);
            internal.setRight(right);

            if (!leftRecords.isEmpty()) {

                left.setBlockIndex(
                        freeIndex != ExternalNode.NO_BLOCK
                                ? freeIndex
                                : blockFile.allocateBlock());

                freeIndex = ExternalNode.NO_BLOCK;
            }

            if (!rightRecords.isEmpty()) {

                right.setBlockIndex(
                        freeIndex != ExternalNode.NO_BLOCK
                                ? freeIndex
                                : blockFile.allocateBlock());
            }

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

    // =====================================================
    // FIND
    // =====================================================

    public Record<T> find(int key) {

        String hash = hashFunction.hash(key);
        ExternalNode leaf = findLeaf(hash);

        if (!leaf.hasBlock()) {
            return null;
        }

        Block<T> block = blockFile.readBlock(
                leaf.getBlockIndex());

        for (Record<T> record : block.getRecords()) {

            if (record.getKey() == key) {
                return record;
            }
        }

        return null;
    }

    // =====================================================
    // DELETE
    // =====================================================

    public boolean delete(int key) {

        String hash = hashFunction.hash(key);
        ExternalNode leaf = findLeaf(hash);

        if (!leaf.hasBlock()) {
            return false;
        }

        int blockIndex = leaf.getBlockIndex();

        Block<T> block = blockFile.readBlock(blockIndex);

        boolean removed = block.removeRecord(key);

        if (!removed) {
            return false;
        }

        if (block.isEmpty()) {

            // Odstránime odkaz na blok z Trie.
            leaf.setBlockIndex(ExternalNode.NO_BLOCK);

            // Uvoľníme dátový blok.
            blockFile.deleteBlock(blockIndex);

        } else {

            // Blok stále obsahuje záznamy.
            blockFile.writeBlock(blockIndex, block);
        }

        // Po každom úspešnom mazaní skúsime merge.
        mergeUpwards(leaf);

        // Uložíme upravenú Trie.
        saveTrie();

        return true;
    }

    // =====================================================
    // MERGE
    // =====================================================

    private void mergeUpwards(ExternalNode leaf) {

        TrieNode current = leaf;

        while (current.getParent() != null) {

            InternalNode parent = current.getParent();

            // Nájdeme druhého potomka rodiča.
            TrieNode sibling;

            if (parent.getLeft() == current) {
                sibling = parent.getRight();
            } else {
                sibling = parent.getLeft();
            }

            // Merge je možný iba medzi dvoma externými uzlami.
            if (!(sibling instanceof ExternalNode)) {
                return;
            }

            ExternalNode currentLeaf = (ExternalNode) current;
            ExternalNode siblingLeaf = (ExternalNode) sibling;

            List<Record<T>> mergedRecords = new ArrayList<>();

            int currentBlockIndex = currentLeaf.getBlockIndex();
            int siblingBlockIndex = siblingLeaf.getBlockIndex();

            // Pridáme záznamy z aktuálneho bloku.
            if (currentLeaf.hasBlock()) {

                Block<T> currentBlock =
                        blockFile.readBlock(currentBlockIndex);

                mergedRecords.addAll(currentBlock.getRecords());
            }

            // Pridáme záznamy zo súrodeneckého bloku.
            if (siblingLeaf.hasBlock()) {

                if (currentBlockIndex == siblingBlockIndex) {
                    return;
                }

                Block<T> siblingBlock =
                        blockFile.readBlock(siblingBlockIndex);

                mergedRecords.addAll(siblingBlock.getRecords());
            }

            // Ak sa všetky záznamy nezmestia,
            // zlúčenie nie je možné.
            if (!fitsInBlock(mergedRecords)) {
                return;
            }

            // Zapamätáme si hĺbku rodiča.
            int mergedDepth = getDepth(parent);

            // Vyberieme blok, ktorý zostane.
            int keptBlockIndex = ExternalNode.NO_BLOCK;

            if (currentLeaf.hasBlock()) {
                keptBlockIndex = currentBlockIndex;
            } else if (siblingLeaf.hasBlock()) {
                keptBlockIndex = siblingBlockIndex;
            }

            // Zapíšeme zlúčené záznamy do ponechaného bloku.
            if (keptBlockIndex != ExternalNode.NO_BLOCK) {

                Block<T> mergedBlock = new Block<>(
                        blockCapacity,
                        serializer);

                mergedBlock.setDepth(mergedDepth);

                for (Record<T> record : mergedRecords) {
                    mergedBlock.addRecord(record);
                }

                blockFile.writeBlock(
                        keptBlockIndex,
                        mergedBlock);
            }

            // Vytvoríme nový externý uzol.
            ExternalNode mergedLeaf =
                    new ExternalNode(keptBlockIndex);

            // Nahradíme rodiča zlúčeným listom.
            replaceNode(parent, mergedLeaf);

            // Uvoľníme druhý blok, ak existoval.
            if (currentLeaf.hasBlock()
                    && currentBlockIndex != keptBlockIndex) {

                blockFile.deleteBlock(currentBlockIndex);
            }

            if (siblingLeaf.hasBlock()
                    && siblingBlockIndex != keptBlockIndex) {

                blockFile.deleteBlock(siblingBlockIndex);
            }

            // Pokračujeme o úroveň vyššie.
            current = mergedLeaf;
        }
    }

    // =====================================================
    // BLOCK OPERATIONS
    // =====================================================

    private boolean fitsInBlock(List<Record<T>> records) {

        Block<T> block = new Block<>(
                blockCapacity,
                serializer);

        return block.canFitAll(records);
    }

    private void writeLeaf(
            ExternalNode node,
            List<Record<T>> records,
            int depth) {

        Block<T> block = new Block<>(
                blockCapacity,
                serializer);

        block.setDepth(depth);

        for (Record<T> record : records) {
            block.addRecord(record);
        }

        blockFile.writeBlock(
                node.getBlockIndex(),
                block);
    }

    private int getDepth(TrieNode node) {

        int depth = 0;

        while (node.getParent() != null) {
            depth++;
            node = node.getParent();
        }

        return depth;
    }

    private void replaceNode(
            TrieNode oldNode,
            TrieNode newNode) {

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

    // =====================================================
    // STATISTICS
    // =====================================================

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

    // =====================================================
    // PRINT
    // =====================================================

    public void printFile() {

        System.out.println(
                "\n========== DYNAMIC HASH FILE ==========");

        System.out.println(
                "Veľkosť bloku: " + blockCapacity + " B");

        Deque<TrieNode> stack = new ArrayDeque<>();
        stack.push(root);

        Set<Integer> printedBlocks = new HashSet<>();

        int occupiedBlockCount = 0;

        while (!stack.isEmpty()) {

            TrieNode current = stack.pop();

            if (current instanceof InternalNode) {

                InternalNode internal = (InternalNode) current;

                if (internal.getRight() != null) {
                    stack.push(internal.getRight());
                }

                if (internal.getLeft() != null) {
                    stack.push(internal.getLeft());
                }

            } else {

                ExternalNode external = (ExternalNode) current;

                if (!external.hasBlock()) {
                    continue;
                }

                int blockIndex = external.getBlockIndex();

                if (!printedBlocks.add(blockIndex)) {
                    continue;
                }

                Block<T> block = blockFile.readBlock(blockIndex);

                System.out.println(
                        "\n---------- BLOK " + blockIndex + " ----------");

                System.out.println(
                        "Kapacita: " + block.getCapacity() + " B");

                System.out.println(
                        "Použité bajty: " + block.getUsedBytes());

                System.out.println(
                        "Voľné bajty: " + block.getFreeBytes());

                System.out.println(
                        "Počet záznamov: " + block.getRecordCount());

                for (Record<T> record : block.getRecords()) {
                    System.out.println("  " + record);
                }

                occupiedBlockCount++;
            }
        }

        System.out.println("\n=======================================");

        System.out.println(
                "Obsadené bloky: " + occupiedBlockCount);

        System.out.println(
                "Všetky blokové pozície: "
                + blockFile.getBlockCount());

        System.out.println(
                "Voľné bloky: "
                + blockFile.getFreeBlockCount());

        System.out.println("=======================================");
    }
}
