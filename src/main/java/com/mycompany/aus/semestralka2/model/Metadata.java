
package com.mycompany.aus.semestralka2.model;

import java.util.ArrayDeque;
import java.util.Deque;

public class Metadata {

    private final int blockSize;
    private int blockCount;
    private final Deque<Integer> freeBlocks;

    public Metadata(int blockSize) {
        this(blockSize, 0, new ArrayDeque<>());
    }

    public Metadata(
            int blockSize,
            int blockCount,
            Deque<Integer> freeBlocks) {

        this.blockSize = blockSize;
        this.blockCount = blockCount;
        this.freeBlocks = new ArrayDeque<>(freeBlocks);
    }

    public int getBlockSize() {
        return blockSize;
    }

    public int getBlockCount() {
        return blockCount;
    }

    public void setBlockCount(int blockCount) {
        this.blockCount = blockCount;
    }

    public Deque<Integer> getFreeBlocks() {
        return freeBlocks;
    }

    public boolean hasFreeBlock() {
        return !freeBlocks.isEmpty();
    }

    public int getFreeBlockCount() {
        return freeBlocks.size();
    }

    public void addFreeBlock(int index) {
        if (!freeBlocks.contains(index)) {
            freeBlocks.push(index);
        }
    }

    public int takeFreeBlock() {
        if (freeBlocks.isEmpty()) {
            throw new IllegalStateException(
                    "Nie sú dostupné žiadne voľné bloky.");
        }

        return freeBlocks.pop();
    }

    public boolean isFree(int index) {
        return freeBlocks.contains(index);
    }
}
