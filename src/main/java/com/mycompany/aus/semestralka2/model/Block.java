package com.mycompany.aus.semestralka2.model;

import java.util.ArrayList;
import java.util.List;

public class Block {
    private int capacity;
    private List<Record> records;

    public Block(int capacity) {
        this.capacity = capacity;
        this.records = new ArrayList<>();
    }

    public boolean isFull() {
        return records.size() >= capacity;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getRecordCount() {
        return records.size();
    }

    public List<Record> getRecords() {
        return records;
    }

    //Vloží záznam na správne miesto podľa jeho kľúča.
    public void addRecord(Record record) {
        int index = 0;
        while (index < records.size()
                && records.get(index).getKey() < record.getKey()) {
            index++;
        }
        records.add(index, record);
    }

    public void removeRecord(Record record) {
        records.remove(record);
    }

    @Override
    public String toString() {
        return "Block{" +
                "capacity=" + capacity +
                ", recordCount=" + records.size() +
                ", records=" + records +
                '}';
    }
}
