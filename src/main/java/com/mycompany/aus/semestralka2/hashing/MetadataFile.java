
package com.mycompany.aus.semestralka2.hashing;

import com.mycompany.aus.semestralka2.model.Metadata;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayDeque;
import java.util.Deque;

public class MetadataFile {
    private static final int MAGIC = 0x48415348;
    private static final int VERSION = 1;
    private final String path;

    public MetadataFile(String path) {
        this.path = path;
    }

    // exists
    public boolean exists() {
        return new File(path).exists();
    }

    // load metadata
    public Metadata load() {
        try (
            DataInputStream in = new DataInputStream(
                new BufferedInputStream(
                    new FileInputStream(path)
                )
            )
        ) {
            int magic = in.readInt();

            if (magic != MAGIC) {
                throw new IllegalStateException("Neplatný súbor metadata.");
            }

            int version = in.readInt();

            if (version != VERSION) {
                throw new IllegalStateException("Nepodporovaná verzia metadata.");
            }

            int blockSize = in.readInt();
            int blockCount = in.readInt();
            int freeCount = in.readInt();

            if (
                blockSize <= 0 ||
                blockCount < 0 ||
                freeCount < 0 ||
                freeCount > blockCount
            ) {
                throw new IllegalStateException("Metadata obsahujú neplatné hodnoty.");
            }

            Deque<Integer> freeBlocks = new ArrayDeque<>();

            for (int i = 0; i < freeCount; i++) {
                int index = in.readInt();
                if (
                    index < 0 ||
                    index >= blockCount ||
                    freeBlocks.contains(index)
                ) {
                    throw new IllegalStateException("Neplatný index voľného bloku.");
                }
                freeBlocks.addLast(index);
            }
            if (in.read() != -1) {
                throw new IllegalStateException("Metadata obsahujú neočakávané dáta.");
            }

            return new Metadata(blockSize, blockCount, freeBlocks);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // save metadata
    public void save(Metadata metadata) {
        try (
            DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(
                    new FileOutputStream(path)
                )
            )
        ) {
            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            out.writeInt(metadata.getBlockSize());
            out.writeInt(metadata.getBlockCount());
            out.writeInt(metadata.getFreeBlockCount());

            for (int index : metadata.getFreeBlocks()) {
                out.writeInt(index);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
