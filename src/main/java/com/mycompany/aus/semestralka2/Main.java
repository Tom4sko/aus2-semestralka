package com.mycompany.aus.semestralka2;

import com.mycompany.aus.semestralka2.testing.HashTester;

public class Main {
    public static void main(String[] args) {
        HashTester tester = new HashTester(3, 42L);
        tester.runTests(1000);
    }
}
