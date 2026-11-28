package com.mycompany.aus.semestralka2.model;

public class ExternalNode extends TrieNode {
    public static final int NO_BLOCK = -1;

    private int blockIndex;

    public ExternalNode() {
        this.blockIndex = NO_BLOCK;
    }

    public ExternalNode(int blockIndex) {
        this.blockIndex = blockIndex;
    }

    public int getBlockIndex() {
        return blockIndex;
    }

    public void setBlockIndex(int blockIndex) {
        this.blockIndex = blockIndex;
    }

    public boolean hasBlock() {
        return blockIndex != NO_BLOCK;
    }
}