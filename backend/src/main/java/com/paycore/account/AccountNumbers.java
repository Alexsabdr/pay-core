package com.paycore.account;

import java.security.SecureRandom;

/**
 * Generates 20-digit account numbers: balance account 40817 (individuals), currency code 810,
 * a check digit and a random tail. The check digit here is simplified and not the real bank key.
 */
public final class AccountNumbers {

    private static final SecureRandom RANDOM = new SecureRandom();

    private AccountNumbers() {}

    public static String next() {
        StringBuilder tail = new StringBuilder();
        for (int i = 0; i < 11; i++) tail.append(RANDOM.nextInt(10));
        String body = "40817810" + tail;
        return body.substring(0, 8) + checkDigit(body) + body.substring(8);
    }

    static int checkDigit(String digits) {
        int[] weights = {7, 1, 3};
        int sum = 0;
        for (int i = 0; i < digits.length(); i++) sum += (digits.charAt(i) - '0') * weights[i % 3];
        return (sum * 3) % 10;
    }

    public static boolean isWellFormed(String number) {
        return number != null && number.matches("\\d{20}");
    }
}
