package com.mycompany.aus.semestralka2.model;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

public interface Serializer<T> {

    byte[] serialize(T object);

    T deserialize(byte[] bytes);

    static Serializer<String> string() {
        return new Serializer<>() {

            @Override
            public byte[] serialize(String object) {
                return object.getBytes(StandardCharsets.UTF_8);
            }

            @Override
            public String deserialize(byte[] bytes) {
                return new String(bytes, StandardCharsets.UTF_8);
            }
        };
    }

    static Serializer<Integer> integer() {
        return new Serializer<>() {

            @Override
            public byte[] serialize(Integer object) {
                return ByteBuffer.allocate(4)
                        .putInt(object)
                        .array();
            }

            @Override
            public Integer deserialize(byte[] bytes) {
                if (bytes.length != 4) {
                    throw new IllegalArgumentException("Integer musí mať 4 bajty.");
                }

                return ByteBuffer.wrap(bytes).getInt();
            }
        };
    }

    static Serializer<byte[]> byteArray() {
        return new Serializer<>() {

            @Override
            public byte[] serialize(byte[] object) {
                return object.clone();
            }

            @Override
            public byte[] deserialize(byte[] bytes) {
                return bytes.clone();
            }
        };
    }
}