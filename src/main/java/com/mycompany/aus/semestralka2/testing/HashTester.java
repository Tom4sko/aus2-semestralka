
package com.mycompany.aus.semestralka2.testing;

import com.mycompany.aus.semestralka2.hashing.DynamicHashFile;
import com.mycompany.aus.semestralka2.model.Record;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class HashTester {
    private final DynamicHashFile file;
    private final Map<Integer, String> expected;
    private final List<Integer> insertedKeys;
    private final Random random;
    private int successfulInserts;
    private int successfulFinds;
    private int failedFinds;

    public HashTester(int blockCapacity, long seed) {
        this.file = new DynamicHashFile(blockCapacity);
        this.expected = new HashMap<>();
        this.insertedKeys = new ArrayList<>();
        this.random = new Random(seed);
    }

    public void runTests(int operationCount) {
        System.out.println("========== HASH TESTER ==========");
        System.out.println("Počet operácií: " + operationCount);
        for (int i = 0; i < operationCount; i++) {
            int operation = random.nextInt(100);
            if (operation < 60) {
                testInsert();
            } else {
                testFind();
            }
        }
        printResults();
        file.printFile();
    }

    private void testInsert() {
        int key;
        do {
            key = random.nextInt();
        } while (expected.containsKey(key));
        String data = "Data_" + key;
        file.insert(key, data);
        expected.put(key, data);
        insertedKeys.add(key);
        successfulInserts++;
    }

    private void testFind() {
        int key;
        if (!insertedKeys.isEmpty() && random.nextBoolean()) {
            int index = random.nextInt(insertedKeys.size());
            key = insertedKeys.get(index);
        } else {
            do {
                key = random.nextInt();
            } while (expected.containsKey(key));
        }

        Record actual = file.find(key);
        String expectedData = expected.get(key);

        if (expectedData == null) {
            if (actual != null) {
                throw new AssertionError(
                        "Kľúč " + key + " nemal byť nájdený.");
            }
            failedFinds++;
        } else {
            if (actual == null || !actual.getData().equals(expectedData)) {
                throw new AssertionError(
                        "Nesprávny výsledok vyhľadávania pre kľúč " + key);
            }
            successfulFinds++;
        }
    }

    private void printResults() {
        System.out.println("\n========== TEST RESULTS ==========");
        System.out.println("Úspešné vloženia: " + successfulInserts);
        System.out.println("Úspešné vyhľadania: " + successfulFinds);
        System.out.println("Neúspešné vyhľadania: " + failedFinds);
        System.out.println("Počet uložených záznamov: " + expected.size());
        System.out.println("=================================");
        System.out.println("Všetky testy prebehli úspešne.");
    }

    public static void main(String[] args) {
        HashTester tester = new HashTester(3, 42L);
        tester.runTests(1000);
    }
}
