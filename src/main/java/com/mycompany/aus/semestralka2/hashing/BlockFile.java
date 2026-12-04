package com.mycompany.aus.semestralka2.hashing;

import com.mycompany.aus.semestralka2.model.BinaryData;
import com.mycompany.aus.semestralka2.model.Block;
import com.mycompany.aus.semestralka2.model.Metadata;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.UncheckedIOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Supplier;

public class BlockFile<T extends BinaryData> implements AutoCloseable {
    private static final int MAGIC = 0x48415348;
    private static final int VERSION = 1;
    private static final int HEADER_SIZE = 16;
    private final RandomAccessFile file;
    private final int blockSize;
    private final Supplier<T> factory;
    private final Metadata metadata;
    private long readCount;
    private long writeCount;

    public BlockFile(String path, int blockSize, boolean truncate, Supplier<T> factory) {
        if (blockSize <= Block.HEADER_SIZE) {
            throw new IllegalArgumentException("Veľkosť bloku musí byť väčšia ako hlavička.");
        }
        this.blockSize = blockSize;
        this.factory = factory;

        try {
            this.file = new RandomAccessFile(path, "rw");
            if (truncate || file.length() == 0) {
                file.setLength(0);
                this.metadata = new Metadata(blockSize);
                saveMetadata();
            } else {
                file.seek(0);
                int magic = file.readInt();
                int version = file.readInt();
                int storedBlockSize = file.readInt();
                int blockCount = file.readInt();

                if (magic != MAGIC) {
                    throw new IllegalStateException("Neplatný dátový súbor.");
                }

                if (version != VERSION) {
                    throw new IllegalStateException("Nepodporovaná verzia dátového súboru.");
                }

                if (storedBlockSize != blockSize) {
                    throw new IllegalStateException("Veľkosť bloku v súbore nesúhlasí.");
                }

                if (blockCount < 0) {
                    throw new IllegalStateException("Neplatný počet blokov.");
                }
                long metadataPosition = HEADER_SIZE + (long) blockCount * blockSize;

                if (file.length() < metadataPosition + 4) {
                    throw new IllegalStateException("Dátový súbor je poškodený.");
                }

                file.seek(metadataPosition);
                int freeCount = file.readInt();

                if (freeCount < 0 || freeCount > blockCount) {
                    throw new IllegalStateException("Neplatný počet voľných blokov.");
                }

                long expectedLength = metadataPosition + 4L + freeCount * 4L;

                if (file.length() != expectedLength) {
                    throw new IllegalStateException("Nesprávna veľkosť dátového súboru.");
                }

                Deque<Integer> freeBlocks = new ArrayDeque<>();

                for (int i = 0; i < freeCount; i++) {
                    int index = file.readInt();
                    if (
                        index < 0 ||
                        index >= blockCount ||
                        freeBlocks.contains(index)
                    ) {
                        throw new IllegalStateException("Neplatný index voľného bloku.");
                    }
                    freeBlocks.addLast(index);
                }
                this.metadata = new Metadata(blockSize, blockCount, freeBlocks);
            }
        } catch (IOException e) { throw new UncheckedIOException(e);}
    }

    // read block
    public Block<T> readBlock(int index) {
        checkIndex(index);

        if (metadata.isFree(index)) {
            throw new IllegalStateException("Blok " + index + " je voľný.");
        }

        byte[] bytes = new byte[blockSize];

        try {
            file.seek(getBlockPosition(index));
            file.readFully(bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        readCount++;
        return Block.fromBytes(bytes, blockSize, factory);
    }

    // write block
    public void writeBlock(int index, Block<T> block) {
        checkIndex(index);

        if (metadata.isFree(index)) {
            throw new IllegalStateException("Nie je možné zapisovať do voľného bloku.");
        }

        if (block.getCapacity() != blockSize) {
            throw new IllegalArgumentException("Blok má nesprávnu veľkosť.");
        }

        try {
            file.seek(getBlockPosition(index));
            file.write(block.toBytes());
            writeCount++;
        } catch (IOException e) {throw new UncheckedIOException(e);}
    }

    // allocate block
    public int allocateBlock() {
        int index;

        if (metadata.hasFreeBlock()) {
            index = metadata.takeFreeBlock();
        } else {
            index = metadata.getBlockCount();

            metadata.setBlockCount(index + 1);
        }

        Block<T> emptyBlock = new Block<>(blockSize, factory);

        try {
            file.seek(getBlockPosition(index));
            file.write(emptyBlock.toBytes());
            writeCount++;
            saveMetadata();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return index;
    }

    // delete
    public void deleteBlock(int index) {
        checkIndex(index);

        if (metadata.isFree(index)) {
            throw new IllegalStateException("Blok už je voľný.");
        }

        Block<T> emptyBlock = new Block<>(blockSize, factory);

        try {
            file.seek(getBlockPosition(index));
            file.write(emptyBlock.toBytes());
            writeCount++;
            metadata.addFreeBlock(index);
            saveMetadata();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // save metadata
    private void saveMetadata() {
        try {
            long metadataPosition = HEADER_SIZE + (long) metadata.getBlockCount() * blockSize;
            file.seek(0);
            file.writeInt(MAGIC);
            file.writeInt(VERSION);
            file.writeInt(metadata.getBlockSize());
            file.writeInt(metadata.getBlockCount());
            file.seek(metadataPosition);
            file.writeInt(metadata.getFreeBlockCount());

            for (int index : metadata.getFreeBlocks()) {
                file.writeInt(index);
            }

            file.setLength(
                metadataPosition + 4L + metadata.getFreeBlockCount() * 4L
            );
        } catch (IOException e) {throw new UncheckedIOException(e); }
    }

    // gettery
    private long getBlockPosition(int index) {
        return HEADER_SIZE + (long) index * blockSize;
    }

    public long getBlockOffset(int index) {
        return getBlockPosition(index);
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= metadata.getBlockCount()) {
            throw new IndexOutOfBoundsException("Neplatný index bloku: " + index);
        }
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