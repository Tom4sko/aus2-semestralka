
package com.mycompany.aus.semestralka2.model;

public class InternalNode extends TrieNode {
    private TrieNode left;
    private TrieNode right;

    public TrieNode getLeft() {
        return left;
    }

    public void setLeft(TrieNode left) {
        this.left = left;
        if (left != null) {
            left.setParent(this);
        }
    }

    public TrieNode getRight() {
        return right;
    }

    public void setRight(TrieNode right) {
        this.right = right;
        if (right != null) {
            right.setParent(this);
        }
    }
}
