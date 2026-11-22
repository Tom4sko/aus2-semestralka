package com.mycompany.aus.semestralka2.model;

public class Record {
    private int key;
    private String data;

    public Record(int key, String data) {
        this.key = key;
        this.data = data;
    }

    public int getKey() {
        return key;
    }

    public String getData() {
        return data;
    }

    @Override
    public String toString() {
        return "Record{key=" + key + ", data='" + data + "'}";
    }
}
