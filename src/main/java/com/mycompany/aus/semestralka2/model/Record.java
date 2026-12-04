package com.mycompany.aus.semestralka2.model;

import java.nio.ByteBuffer;
import java.util.function.Supplier;

public class Record<T extends BinaryData> {
    private final T key;

    public Record(T key) {
        if (key == null) {
            throw new IllegalArgumentException("Kľúč nesmie byť null.");
        }
        this.key = key;
    }

    public T getKey() {
        return key;
    }

    public int getSizeInBytes() {
        return key.getSizeInBytes();
    }

    public void writeTo(ByteBuffer buffer) {
        int size = key.getSizeInBytes();

        if (size < 0 || buffer.remaining() < size) {
            throw new IllegalArgumentException("Nedostatok miesta v buffri.");
        }

        int startPosition = buffer.position();
        key.writeTo(buffer);

        if (buffer.position() - startPosition != size) {
            throw new IllegalStateException("Zapísaná veľkosť dát nezodpovedá deklarovanej veľkosti.");
        }
    }

    public static <T extends BinaryData> Record<T> readFrom(
            ByteBuffer buffer,
            Supplier<T> factory
    ) {
        T key = factory.get();
        if (key == null) {
            throw new IllegalArgumentException("Factory vrátila null.");
        }
        key.readFrom(buffer);
        return new Record<>(key);
    }

    @Override
    public String toString() {
        return "Record{" + key + "}";
    }
}
