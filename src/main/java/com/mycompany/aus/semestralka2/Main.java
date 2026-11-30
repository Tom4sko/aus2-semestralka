
package com.mycompany.aus.semestralka2;

import com.mycompany.aus.semestralka2.testing.HashTester;
import com.mycompany.aus.semestralka2.model.Serializer;

public class Main {

    public static void main(String[] args) {

        HashTester<byte[]> tester = new HashTester<>(
            "merge_test.bin",
            "merge_test.trie",
            128,
            Serializer.byteArray()
        );

        tester.runMergeTest();
    }
}
