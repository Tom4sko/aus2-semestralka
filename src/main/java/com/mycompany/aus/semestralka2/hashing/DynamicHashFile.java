package com.mycompany.aus.semestralka2.hashing;

import com.mycompany.aus.semestralka2.model.Block;
import com.mycompany.aus.semestralka2.model.ExternalNode;
import com.mycompany.aus.semestralka2.model.InternalNode;
import com.mycompany.aus.semestralka2.model.Record;
import com.mycompany.aus.semestralka2.model.TrieNode;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class DynamicHashFile {
    private TrieNode root;
    private int blockCapacity;
    private HashFunction hashFunction;

    public DynamicHashFile(int blockCapacity) {
        if (blockCapacity <= 0) {
            throw new IllegalArgumentException(
                "Kapacita bloku musí byť väčšia ako 0.");
        }
        this.blockCapacity = blockCapacity;
        this.hashFunction = new HashFunction();
        this.root = new ExternalNode();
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

    public void insert(int key, String data) {
        if (find(key) != null) {
            throw new IllegalArgumentException(
                "Záznam s kľúčom " + key + " už existuje.");
        }

        String hash = hashFunction.hash(key);
        ExternalNode leaf = findLeaf(hash);

        if (!leaf.hasBlock()) {
            leaf.setBlock(new Block(blockCapacity));
        }

        Block block = leaf.getBlock();

        if (!block.isFull()) {
            block.addRecord(new Record(key, data));
            return;
        }
        splitBlock(leaf, hash, new Record(key, data));
    }

    private void splitBlock(ExternalNode leaf, String newRecordHash, Record newRecord) {
        List<Record> records = new ArrayList<>(leaf.getBlock().getRecords());
        records.add(newRecord);
        int depth = getDepth(leaf);

        while (true) {
            if (depth >= newRecordHash.length()) {
                throw new IllegalStateException(
                        "Nie je možné rozdeliť blok: hash hodnoty sú rovnaké.");
            }
            List<Record> leftRecords = new ArrayList<>();
            List<Record> rightRecords = new ArrayList<>();

            for (Record record : records) {
                String hash = hashFunction.hash(record.getKey());
                if (hash.charAt(depth) == '0') {
                    leftRecords.add(record);
                } else {
                    rightRecords.add(record);
                }
            }

            InternalNode internal = new InternalNode();
            replaceNode(leaf, internal);
            ExternalNode left = new ExternalNode();
            ExternalNode right = new ExternalNode();
            internal.setLeft(left);
            internal.setRight(right);

            if (!leftRecords.isEmpty()) {
                left.setBlock(new Block(blockCapacity));
                for (Record record : leftRecords) {
                    left.getBlock().addRecord(record);
                }
            }

            if (!rightRecords.isEmpty()) {
                right.setBlock(new Block(blockCapacity));

                for (Record record : rightRecords) {
                    right.getBlock().addRecord(record);
                }
            }

            if (leftRecords.size() <= blockCapacity && rightRecords.size() <= blockCapacity) {
                return;
            }

            if (leftRecords.size() > blockCapacity) {
                leaf = left;
                records = leftRecords;
            } else {
                leaf = right;
                records = rightRecords;
            }
            depth++;
        }
    }

    private int getDepth(TrieNode node) {
        int depth = 0;

        while (node.getParent() != null) {
            depth++;
            node = node.getParent();
        }
        return depth;
    }

    /**
     * Nahradí pôvodný vrchol novým vrcholom.
     */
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

    public Record find(int key) {
        String hash = hashFunction.hash(key);
        ExternalNode leaf = findLeaf(hash);

        if (!leaf.hasBlock()) {
            return null;
        }

        for (Record record : leaf.getBlock().getRecords()) {
            if (record.getKey() == key) {
                return record;
            }
        }
        return null;
    }

    public void printFile() {
        System.out.println("========== DYNAMIC HASH FILE ==========");
        System.out.println("Kapacita bloku: " + blockCapacity);
        Deque<TrieNode> stack = new ArrayDeque<>();
        stack.push(root);
        int nodeId = 0;
        int blockId = 0;

        while (!stack.isEmpty()) {
            TrieNode current = stack.pop();
            System.out.println("\nVrchol " + nodeId++);
            if (current.getParent() == null) {
                System.out.println("  Rodič: ROOT");
            } else {
                System.out.println("  Rodič: interný vrchol");
            }

            if (current instanceof InternalNode) {
                InternalNode internal = (InternalNode) current;
                System.out.println("  Typ: INTERNAL");
                System.out.println("  Ľavý potomok: " + (internal.getLeft() != null));
                System.out.println("  Pravý potomok: " + (internal.getRight() != null));

                if (internal.getRight() != null) {
                    stack.push(internal.getRight());
                }

                if (internal.getLeft() != null) {
                    stack.push(internal.getLeft());
                }

            } else {
                ExternalNode external = (ExternalNode) current;
                System.out.println("  Typ: EXTERNAL");

                if (!external.hasBlock()) {
                    System.out.println("  Dátový blok: nepridelený");
                } else {
                    Block block = external.getBlock();
                    System.out.println("  Dátový blok: " + blockId++);
                    System.out.println("  Kapacita: " + block.getCapacity());
                    System.out.println("  Počet záznamov: " + block.getRecordCount());
                    for (Record record : block.getRecords()) {
                        System.out.println("    " + record);
                    }
                }
            }
        }
    }
}
