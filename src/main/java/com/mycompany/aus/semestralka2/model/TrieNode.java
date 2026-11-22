package com.mycompany.aus.semestralka2.model;

public abstract class TrieNode {
    private InternalNode parent;

    public InternalNode getParent() {
        return parent;
    }

    public void setParent(InternalNode parent) {
        this.parent = parent;
    }
}
