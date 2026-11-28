package com.mycompany.aus.semestralka2.model;

import java.nio.ByteBuffer;

public class Record<T> {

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

    public int getSizeInBytes(Serializer<T> serializer) {
        return HEADER_SIZE + serializer.serialize(data).length;
    }

    public void writeTo(ByteBuffer buffer, Serializer<T> serializer) {
        byte[] bytes = serializer.serialize(data);

        buffer.putInt(key);
        buffer.putInt(bytes.length);
        buffer.put(bytes);
    }

    public static <T> Record<T> readFrom(
            ByteBuffer buffer,
            Serializer<T> serializer) {

        int key = buffer.getInt();
        int length = buffer.getInt();

        if (length < 0 || length > buffer.remaining()) {
            throw new IllegalArgumentException("Neplatná dĺžka dát.");
        }

        byte[] bytes = new byte[length];
        buffer.get(bytes);

        T data = serializer.deserialize(bytes);

        return new Record<>(key, data);
    }

    @Override
    public String toString() {
        return "Record{key=" + key + ", data=" + data + "}";
    }
}