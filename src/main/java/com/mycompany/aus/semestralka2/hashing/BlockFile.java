
package com.mycompany.aus.semestralka2.hashing;

import com.mycompany.aus.semestralka2.model.Block;
import com.mycompany.aus.semestralka2.model.Metadata;
import com.mycompany.aus.semestralka2.model.Serializer;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.UncheckedIOException;
import java.util.ArrayDeque;

public class BlockFile<T> implements AutoCloseable {

    private final RandomAccessFile file;
    private final int blockSize;
    private final Serializer<T> serializer;

    private final Metadata metadata;
    private final MetadataFile metadataFile;

    private long readCount;
    private long writeCount;

    public BlockFile(
            String path,
            int blockSize,
            boolean truncate,
            Serializer<T> serializer) {

        if (blockSize <= Block.HEADER_SIZE) {
            throw new IllegalArgumentException(
                    "Veľkosť bloku musí byť väčšia ako hlavička.");
        }

        this.blockSize = blockSize;
        this.serializer = serializer;

        this.metadataFile = new MetadataFile(path + ".meta");

        try {
            this.file = new RandomAccessFile(path, "rw");

            if (truncate) {
                file.setLength(0);
            }

            long length = file.length();

            if (length % blockSize != 0) {
                throw new IllegalStateException(
                        "Dátový súbor má neplatnú veľkosť.");
            }

            int actualBlockCount = (int) (length / blockSize);

            if (truncate) {

                metadata = new Metadata(blockSize);

                saveMetadata();

            } else if (metadataFile.exists()) {

                metadata = metadataFile.load();

                if (metadata.getBlockSize() != blockSize) {
                    throw new IllegalStateException(
                            "Veľkosť bloku v metadata nesúhlasí.");
                }

                if (metadata.getBlockCount() != actualBlockCount) {
                    throw new IllegalStateException(
                            "Počet blokov v metadata nesúhlasí "
                            + "s dátovým súborom.");
                }

            } else {

                metadata = new Metadata(
                        blockSize,
                        actualBlockCount,
                        new ArrayDeque<>());

                saveMetadata();
            }

        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Block<T> readBlock(int index) {
        checkIndex(index);

        if (metadata.isFree(index)) {
            throw new IllegalStateException(
                    "Blok " + index + " je voľný.");
        }

        byte[] bytes = new byte[blockSize];

        try {
            file.seek((long) index * blockSize);
            file.readFully(bytes);

        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        readCount++;

        return Block.fromBytes(bytes, blockSize, serializer);
    }

    public void writeBlock(int index, Block<T> block) {
        checkIndex(index);

        if (metadata.isFree(index)) {
            throw new IllegalStateException(
                    "Nie je možné zapisovať do voľného bloku.");
        }

        if (block.getCapacity() != blockSize) {
            throw new IllegalArgumentException(
                    "Blok má nesprávnu veľkosť.");
        }

        try {
            file.seek((long) index * blockSize);
            file.write(block.toBytes());

        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        writeCount++;
    }

    public int allocateBlock() {

        int index;

        if (metadata.hasFreeBlock()) {

            index = metadata.takeFreeBlock();

        } else {

            index = metadata.getBlockCount();

            Block<T> block = new Block<>(
                    blockSize,
                    serializer);

            try {
                file.seek((long) index * blockSize);
                file.write(block.toBytes());

                metadata.setBlockCount(index + 1);

                writeCount++;

            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        Block<T> emptyBlock = new Block<>(
                blockSize,
                serializer);

        writeBlock(index, emptyBlock);

        saveMetadata();

        return index;
    }

    public void deleteBlock(int index) {
        checkIndex(index);

        if (metadata.isFree(index)) {
            throw new IllegalStateException(
                    "Blok už je voľný.");
        }

        Block<T> emptyBlock = new Block<>(
                blockSize,
                serializer);

        try {
            file.seek((long) index * blockSize);
            file.write(emptyBlock.toBytes());

            writeCount++;

        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        metadata.addFreeBlock(index);

        saveMetadata();
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= metadata.getBlockCount()) {
            throw new IndexOutOfBoundsException(
                    "Neplatný index bloku: " + index);
        }
    }

    private void saveMetadata() {
        metadataFile.save(metadata);
    }

    public int getBlockCount() {
        return metadata.getBlockCount();
    }

    public int getFreeBlockCount() {
        return metadata.getFreeBlockCount();
    }

    public int getBlockSize() {
        return blockSize;
    }

    public long getReadCount() {
        return readCount;
    }

    public long getWriteCount() {
        return writeCount;
    }

    @Override
    public void close() {
        try {
            saveMetadata();
            file.close();

        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
