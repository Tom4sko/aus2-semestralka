
package com.mycompany.aus.semestralka2.model;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public class Block<T> {

    public static final int HEADER_SIZE = 8;

    private final int blockSizeBytes;
    private final List<Record<T>> records;
    private final Serializer<T> serializer;

    private int depth;
    private int usedBytes;

    public Block(int blockSizeBytes, Serializer<T> serializer) {
        if (blockSizeBytes <= HEADER_SIZE) {
            throw new IllegalArgumentException(
                    "Veľkosť bloku musí byť väčšia ako hlavička.");
        }

        this.blockSizeBytes = blockSizeBytes;
        this.serializer = serializer;
        this.records = new ArrayList<>();
        this.usedBytes = HEADER_SIZE;
    }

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

    public boolean isEmpty() {
        return records.isEmpty();
    }

    public boolean isFull() {
        return getFreeBytes() == 0;
    }

    public boolean canFit(Record<T> record) {
        return usedBytes + record.getSizeInBytes(serializer)
                <= blockSizeBytes;
    }

    public boolean canFitAll(List<Record<T>> records) {
        int requiredBytes = HEADER_SIZE;

        for (Record<T> record : records) {
            requiredBytes += record.getSizeInBytes(serializer);
        }

        return requiredBytes <= blockSizeBytes;
    }

    public void addRecord(Record<T> record) {
        if (!canFit(record)) {
            throw new IllegalStateException(
                    "V bloku nie je dostatok miesta.");
        }

        records.add(record);
        usedBytes += record.getSizeInBytes(serializer);
    }

    public boolean removeRecord(int key) {

        for (int i = 0; i < records.size(); i++) {

            Record<T> record = records.get(i);

            if (record.getKey() == key) {

                usedBytes -= record.getSizeInBytes(serializer);

                records.remove(i);

                return true;
            }
        }

        return false;
    }

    public byte[] toBytes() {
        ByteBuffer buffer = ByteBuffer.allocate(blockSizeBytes);

        buffer.putInt(records.size());
        buffer.putInt(depth);

        for (Record<T> record : records) {
            record.writeTo(buffer, serializer);
        }

        return buffer.array();
    }

    public static <T> Block<T> fromBytes(
            byte[] bytes,
            int blockSizeBytes,
            Serializer<T> serializer) {

        if (bytes.length != blockSizeBytes) {
            throw new IllegalArgumentException(
                    "Neplatná veľkosť dátového bloku.");
        }

        ByteBuffer buffer = ByteBuffer.wrap(bytes);

        Block<T> block = new Block<>(
                blockSizeBytes,
                serializer);

        int count = buffer.getInt();
        block.depth = buffer.getInt();

        if (count < 0) {
            throw new IllegalArgumentException(
                    "Neplatný počet záznamov.");
        }

        for (int i = 0; i < count; i++) {
            block.addRecord(
                    Record.readFrom(buffer, serializer));
        }

        return block;
    }
}
