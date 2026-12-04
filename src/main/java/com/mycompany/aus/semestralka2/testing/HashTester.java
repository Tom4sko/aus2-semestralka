package com.mycompany.aus.semestralka2.testing;

import com.mycompany.aus.semestralka2.hashing.DynamicHashFile;
import com.mycompany.aus.semestralka2.model.BinaryData;
import com.mycompany.aus.semestralka2.model.Record;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

public class HashTester {

    private static final String DATA_PATH = "data.bin";
    private static final String TRIE_PATH = "data.trie";
    private static final int BLOCK_FACTOR = 3;

    public void runMergeTest() {

        System.out.println("\n======================================");
        System.out.println("       TEST DYNAMIC HASH FILE");
        System.out.println("======================================");

        try (DynamicHashFile<ByteArrayData> file =
                     new DynamicHashFile<>(
                             DATA_PATH,
                             TRIE_PATH,
                             BLOCK_FACTOR,
                             ByteArrayData::new)) {

            System.out.println("Blokovací faktor: " + file.getBlockFactor());
            System.out.println("\n========== INSERT ==========");

            for (int i = 1; i <= 20; i++) {
                file.insert(i, generateData(i));
                System.out.println("Insert " + i + ": OK");
            }

            file.printFile();

            System.out.println("\n========== FIND ==========");
            checkFind(file, 1, 20);

            System.out.println("\n========== DELETE 1-7 ==========");

            for (int i = 1; i <= 7; i++) {
                System.out.println("Delete " + i + ": " + file.delete(i));
            }

            file.printFile();

            System.out.println("\n========== DELETE 8-15 ==========");

            for (int i = 8; i <= 15; i++) {
                System.out.println("Delete " + i + ": " + file.delete(i));
            }

            file.printFile();

            System.out.println("\n========== CHECK RECORDS ==========");
            checkRecords(file);

            System.out.println("\nFind 100: " + file.find(100));
            System.out.println("Delete 100: " + file.delete(100));

            printStatistics(file);
        }

        System.out.println("\n========== REOPEN FILE ==========");

        try (DynamicHashFile<ByteArrayData> file =
                     DynamicHashFile.load(
                             DATA_PATH,
                             TRIE_PATH,
                             ByteArrayData::new)) {

            file.printFile();

            System.out.println("\n========== CHECK AFTER REOPEN ==========");
            checkRecords(file);
        }

        System.out.println("\n======================================");
        System.out.println("           TEST FINISHED");
        System.out.println("======================================");
    }

    private void checkFind(
            DynamicHashFile<ByteArrayData> file,
            int from,
            int to
    ) {
        boolean success = true;

        for (int i = from; i <= to; i++) {
            Record<ByteArrayData> record = file.find(i);

            if (record == null || !Arrays.equals(
                    record.getData().getData(),
                    generateData(i).getData()
            )) {
                System.out.println("Find " + i + ": FAILED");
                success = false;
            }
        }

        System.out.println(
                success
                        ? "Všetky záznamy boli úspešne nájdené."
                        : "Kontrola nájdenia záznamov zlyhala."
        );
    }

    private void checkRecords(DynamicHashFile<ByteArrayData> file) {

        boolean success = true;

        for (int i = 1; i <= 15; i++) {
            if (file.find(i) != null) {
                System.out.println("ERROR: Záznam " + i + " stále existuje.");
                success = false;
            }
        }

        for (int i = 16; i <= 20; i++) {
            Record<ByteArrayData> record = file.find(i);

            if (record == null) {
                System.out.println("ERROR: Záznam " + i + " neexistuje.");
                success = false;
                continue;
            }

            if (!Arrays.equals(
                    record.getData().getData(),
                    generateData(i).getData()
            )) {
                System.out.println("ERROR: Nesprávne dáta záznamu " + i + ".");
                success = false;
            }
        }

        System.out.println(
                success
                        ? "Všetky kontroly prešli úspešne."
                        : "Niektoré kontroly zlyhali."
        );
    }

    private void printStatistics(DynamicHashFile<ByteArrayData> file) {

        System.out.println("\n========== STATISTICS ==========");
        System.out.println("Počet čítaní: " + file.getReadCount());
        System.out.println("Počet zápisov: " + file.getWriteCount());
        System.out.println("Počet blokov: " + file.getBlockCount());
        System.out.println("Voľné bloky: " + file.getFreeBlockCount());
    }

    private ByteArrayData generateData(int key) {

        ByteBuffer buffer = ByteBuffer.allocate(8)
                .order(ByteOrder.LITTLE_ENDIAN);

        buffer.putInt(key);
        buffer.put(new byte[]{
                (byte) 0xAA,
                (byte) 0xBB,
                (byte) 0xCC,
                (byte) 0xDD
        });

        return new ByteArrayData(buffer.array());
    }

    public static class ByteArrayData implements BinaryData {

    public static final int DATA_SIZE = 8;

    private byte[] data = new byte[DATA_SIZE];

    public ByteArrayData() {}

    public ByteArrayData(byte[] data) {
        if (data.length != DATA_SIZE) {
            throw new IllegalArgumentException("Dáta musia mať presne " + DATA_SIZE + " bajtov.");
        }
        this.data = data.clone();
    }

    public byte[] getData() {
        return data.clone();
    }

    @Override
    public int getSizeInBytes() {
        return DATA_SIZE;
    }

    @Override
    public void writeTo(ByteBuffer buffer) {
        buffer.put(data);
    }

    @Override
    public void readFrom(ByteBuffer buffer) {
        data = new byte[DATA_SIZE];
        buffer.get(data);
    }

    @Override
public String toString() {
    int value = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).getInt();
    return "value=" + value;
}
}
}
