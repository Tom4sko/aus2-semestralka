package com.mycompany.aus.semestralka2.model;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class Block<T extends BinaryData> {
    public static final int HEADER_SIZE = 8;
    private final int blockSizeBytes;
    private final List<Record<T>> records;
    private int depth;
    private int usedBytes;

    public Block(int blockSizeBytes, Supplier<T> factory) {
        if (blockSizeBytes <= HEADER_SIZE) {
            throw new IllegalArgumentException("Veľkosť bloku musí byť väčšia ako hlavička.");
        }

        this.blockSizeBytes = blockSizeBytes;
        this.records = new ArrayList<>();
        this.usedBytes = HEADER_SIZE;
    }

    // prepočet: počet záznamov v bloku -> veľkosť bloku v bajtoch
    public static int blockSizeFor(int blockFactor, int recordSizeBytes) {
        if (blockFactor <= 0) {
            throw new IllegalArgumentException("Blokovací faktor musí byť kladný.");
        }
        if (recordSizeBytes <= 0) {
            throw new IllegalArgumentException("Veľkosť záznamu musí byť kladná.");
        }
        return HEADER_SIZE + blockFactor * recordSizeBytes;
    }

    // opačný prepočet: veľkosť bloku -> počet záznamov
    public static int blockFactorFor(int blockSizeBytes, int recordSizeBytes) {
        return (blockSizeBytes - HEADER_SIZE) / recordSizeBytes;
    }

    // gettery
    public static int sizeInBytes(int blockSizeBytes) {
        return blockSizeBytes;
    }

    public int getCapacity() {
        return blockSizeBytes;
    }

    public int getUsedBytes() {
        return usedBytes;
    }

    public int getFreeBytes() {
        return blockSizeBytes - usedBytes;
    }

    public int getRecordCount() {
        return records.size();
    }

    public List<Record<T>> getRecords() {
        return records;
    }

    public int getDepth() {
        return depth;
    }

    public void setDepth(int depth) {
        this.depth = depth;
    }

    // kontrola
    public boolean isEmpty() {
        return records.isEmpty();
    }

    public boolean isFull() {
        return getFreeBytes() == 0;
    }

    public boolean canFit(Record<T> record) {
        return usedBytes + record.getSizeInBytes() <= blockSizeBytes;
    }

    public boolean canFitAll(List<Record<T>> records) {
        int requiredBytes = HEADER_SIZE;

        for (Record<T> record : records) {
            requiredBytes += record.getSizeInBytes();
        }
        return requiredBytes <= blockSizeBytes;
    }

    // add record
    public void addRecord(Record<T> record) {
        if (!canFit(record)) {
            throw new IllegalStateException("V bloku nie je dostatok miesta.");
        }

        records.add(record);
        usedBytes += record.getSizeInBytes();
    }

    // remove record
    public boolean removeRecord(int key) {
        for (int i = 0; i < records.size(); i++) {
            Record<T> record = records.get(i);
            if (record.getKey() == key) {
                usedBytes -= record.getSizeInBytes();
                records.remove(i);
                return true;
            }
        }
        return false;
    }

    // to bytes
    public byte[] toBytes() {
        ByteBuffer buffer = ByteBuffer.allocate(blockSizeBytes);

        buffer.putInt(records.size());
        buffer.putInt(depth);

        for (Record<T> record : records) {
            record.writeTo(buffer);
        }
        return buffer.array();
    }

    // from bytes
    public static <T extends BinaryData> Block<T> fromBytes(
        byte[] bytes,
        int blockSizeBytes,
        Supplier<T> factory
    ) {
        if (bytes.length != blockSizeBytes) {
            throw new IllegalArgumentException("Neplatná veľkosť dátového bloku.");
        }

        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        Block<T> block = new Block<>(blockSizeBytes, factory);

        int count = buffer.getInt();
        block.depth = buffer.getInt();

        if (count < 0) {
            throw new IllegalArgumentException("Neplatný počet záznamov.");
        }

        for (int i = 0; i < count; i++) {
            block.addRecord(Record.readFrom(buffer, factory));
        }
        return block;
    }
}