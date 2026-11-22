
package com.mycompany.aus.semestralka2.model;

public class ExternalNode extends TrieNode {
    private Block block;

    public ExternalNode() {
        this.block = null;
    }

    public ExternalNode(Block block) {
        this.block = block;
    }

    public Block getBlock() {
        return block;
    }

    public void setBlock(Block block) {
        this.block = block;
    }

    public boolean hasBlock() {
        return block != null;
    }
}
