package com.mycompany.aus.semestralka2.model;

import java.nio.ByteBuffer;

public interface BinaryData {
    int getKey();
    int getSizeInBytes();
    void writeTo(ByteBuffer buffer);
    void readFrom(ByteBuffer buffer);
}
