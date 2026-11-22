package com.mycompany.aus.semestralka2.hashing;

public class HashFunction {
    public String hash(int key) {
        String binary = Integer.toBinaryString(key);
        if (binary.length() == 32) {
            return binary;
        }

        StringBuilder result = new StringBuilder();

        for (int i = binary.length(); i < 32; i++) {
            result.append('0');
        }
        result.append(binary);
        return result.toString();
    }
}
