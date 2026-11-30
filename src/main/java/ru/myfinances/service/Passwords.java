package ru.myfinances.service;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import ru.myfinances.domain.Account;
import ru.myfinances.domain.Wallet;

final class Passwords {

    private static final SecureRandom RANDOM = new SecureRandom();

    private Passwords() {
    }

    static Account create(String password) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Пароль не может быть пустым.");
        }
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        String encodedSalt = Base64.getEncoder().encodeToString(salt);
        String hash = Base64.getEncoder().encodeToString(hash(password, salt));
        return new Account(encodedSalt, hash, new Wallet());
    }

    static boolean matches(String password, Account account) {
        byte[] salt = Base64.getDecoder().decode(account.salt());
        byte[] expected = Base64.getDecoder().decode(account.passwordHash());
        return MessageDigest.isEqual(expected, hash(password, salt));
    }

    private static byte[] hash(String password, byte[] salt) {
        var spec = new PBEKeySpec(password.toCharArray(), salt, 210_000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Не удалось вычислить хеш пароля.", e);
        } finally {
            spec.clearPassword();
        }
    }
}
