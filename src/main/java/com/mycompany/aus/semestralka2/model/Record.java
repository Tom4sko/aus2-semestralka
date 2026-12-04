package com.mycompany.aus.semestralka2.model;

import java.nio.ByteBuffer;
import java.util.function.Supplier;

public class Record<T extends BinaryData> {
    private static final int HEADER_SIZE = 8;
    private final int key;
    private final T data;

    public Record(int key, T data) {
        if (data == null) {
            throw new IllegalArgumentException("Dáta nesmú byť null.");
        }
        this.key = key;
        this.data = data;
    }

    public int getKey() {
        return key;
    }

    public T getData() {
        return data;
    }

    public int getSizeInBytes() {
        return HEADER_SIZE + data.getSizeInBytes();
    }

    public static int sizeFor(int dataSizeBytes) {
        return HEADER_SIZE + dataSizeBytes;
    }

    public void writeTo(ByteBuffer buffer) {
        int dataSize = data.getSizeInBytes();

        if (dataSize < 0 || buffer.remaining() < HEADER_SIZE + dataSize) {
            throw new IllegalArgumentException("Nedostatok miesta v buffri.");
        }

        buffer.putInt(key);
        buffer.putInt(dataSize);

        int startPosition = buffer.position();
        data.writeTo(buffer);

        if (buffer.position() - startPosition != dataSize) {
            throw new IllegalStateException("Zapísaná veľkosť dát nezodpovedá deklarovanej veľkosti.");
        }
    }

    public static <T extends BinaryData> Record<T> readFrom(ByteBuffer buffer, Supplier<T> factory) {
        if (buffer.remaining() < HEADER_SIZE) {
            throw new IllegalArgumentException("Neúplná hlavička záznamu.");
        }

        int key = buffer.getInt();
        int length = buffer.getInt();

        if (length < 0 || length > buffer.remaining()) {
            throw new IllegalArgumentException("Neplatná dĺžka dát.");
        }

        ByteBuffer dataBuffer = buffer.slice();
        dataBuffer.limit(length);
        T data = factory.get();

        if (data == null) {
            throw new IllegalArgumentException("Factory vrátila null.");
        }
        data.readFrom(dataBuffer);

        if (dataBuffer.hasRemaining()) {
            throw new IllegalArgumentException("Dáta neboli úplne načítané.");
        }
        buffer.position(buffer.position() + length);
        return new Record<>(key, data);
    }

    @Override
    public String toString() {
        return data.getSizeInBytes() == 0
                ? "Record{key=" + key + "}"
                : "Record{key=" + key + ", data=" + data + "}";
    }
}