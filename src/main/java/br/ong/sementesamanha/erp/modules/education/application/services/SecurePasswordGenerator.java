package br.ong.sementesamanha.erp.modules.education.application.services;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Component
public class SecurePasswordGenerator {

    private static final String UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijklmnopqrstuvwxyz";
    private static final String DIGITS = "0123456789";
    private static final String SYMBOLS = "!@#$%^&*()-_=+";
    private static final String ALL = UPPER + LOWER + DIGITS + SYMBOLS;

    private final SecureRandom secureRandom = new SecureRandom();

    public String generate(int length) {
        int finalLength = Math.max(length, 12);
        List<Character> chars = new ArrayList<>(finalLength);

        chars.add(UPPER.charAt(secureRandom.nextInt(UPPER.length())));
        chars.add(LOWER.charAt(secureRandom.nextInt(LOWER.length())));
        chars.add(DIGITS.charAt(secureRandom.nextInt(DIGITS.length())));
        chars.add(SYMBOLS.charAt(secureRandom.nextInt(SYMBOLS.length())));

        for (int i = chars.size(); i < finalLength; i++) {
            chars.add(ALL.charAt(secureRandom.nextInt(ALL.length())));
        }

        Collections.shuffle(chars, secureRandom);
        StringBuilder password = new StringBuilder(finalLength);
        for (char c : chars) {
            password.append(c);
        }
        return password.toString();
    }

    public String generateDefault() {
        return generate(16);
    }
}
