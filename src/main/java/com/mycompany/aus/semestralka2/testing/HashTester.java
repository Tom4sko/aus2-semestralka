
package com.mycompany.aus.semestralka2.testing;

import com.mycompany.aus.semestralka2.hashing.DynamicHashFile;
import com.mycompany.aus.semestralka2.model.Record;
import com.mycompany.aus.semestralka2.model.Serializer;

public class HashTester<T> {

    private final String dataPath;
    private final String triePath;
    private final int blockCapacity;
    private final Serializer<T> serializer;

    public HashTester(
            String dataPath,
            String triePath,
            int blockCapacity,
            Serializer<T> serializer
    ) {
        this.dataPath = dataPath;
        this.triePath = triePath;
        this.blockCapacity = blockCapacity;
        this.serializer = serializer;
    }

    public void runMergeTest() {

        System.out.println("\n======================================");
        System.out.println("       TEST DELETE + MERGE");
        System.out.println("======================================");

        try (DynamicHashFile<T> file = new DynamicHashFile<>(
                dataPath,
                triePath,
                blockCapacity,
                serializer
        )) {

            // 1. VLOZENIE 20 ZAZNAMOV
            System.out.println("\n========== INSERT 1-20 ==========");

            for (int i = 1; i <= 20; i++) {
                file.insert(i, generateData(i));
            }

            file.printFile();

            // 2. VYMAZANIE ZAZNAMOV 1-7
            System.out.println("\n========== DELETE 1-7 ==========");

            for (int i = 1; i <= 7; i++) {
                boolean deleted = file.delete(i);
                System.out.println("Delete " + i + ": " + deleted);
            }

            System.out.println("\n========== STAV PO DELETE 1-7 ==========");
            file.printFile();

            // 3. VYMAZANIE ZAZNAMOV 8-15
            System.out.println("\n========== DELETE 8-15 ==========");

            for (int i = 8; i <= 15; i++) {
                boolean deleted = file.delete(i);
                System.out.println("Delete " + i + ": " + deleted);
            }

            System.out.println("\n========== STAV PO DELETE 8-15 ==========");
            file.printFile();

            // 4. KONTROLA FIND
            System.out.println("\n========== KONTROLA FIND ==========");

            checkRecords(file);

            System.out.println("\n========== KONIEC TESTU ==========");

        }

        // 5. NACITANIE ZNOVU ZO SUBORU
        System.out.println("\n========== TEST PO OPATOVNOM NACITANI ==========");

        try (DynamicHashFile<T> file = DynamicHashFile.load(
                dataPath,
                triePath,
                serializer
        )) {

            file.printFile();

            checkRecords(file);
        }

        System.out.println("\n======================================");
        System.out.println("          TEST DOKONCENY");
        System.out.println("======================================");
    }

    private void checkRecords(DynamicHashFile<T> file) {

        boolean allCorrect = true;

        for (int i = 1; i <= 20; i++) {

            Record<T> record = file.find(i);

            if (i <= 15) {

                if (record != null) {
                    System.out.println("CHYBA: Zaznam " + i + " stale existuje!");
                    allCorrect = false;
                } else {
                    System.out.println("OK: Zaznam " + i + " neexistuje.");
                }

            } else {

                if (record == null) {
                    System.out.println("CHYBA: Zaznam " + i + " sa stratil!");
                    allCorrect = false;
                } else {
                    System.out.println("OK: Zaznam " + i + " existuje.");
                }
            }
        }

        System.out.println();

        if (allCorrect) {
            System.out.println("VSETKY KONTROLY PRESLI!");
        } else {
            System.out.println("TEST ZLYHAL!");
        }
    }

    private T generateData(int key) {
        byte[] data = new byte[8];

        data[0] = (byte) key;
        data[1] = (byte) (key >> 8);
        data[2] = (byte) (key >> 16);
        data[3] = (byte) (key >> 24);

        data[4] = (byte) 0xAA;
        data[5] = (byte) 0xBB;
        data[6] = (byte) 0xCC;
        data[7] = (byte) 0xDD;

        return (T) data;
    }

    public static void main(String[] args) {

        HashTester<String> tester = new HashTester<>(
                "merge_test.bin",
                "merge_test.trie",
                128,
                Serializer.string()
        );

        tester.runMergeTest();
    }
}
