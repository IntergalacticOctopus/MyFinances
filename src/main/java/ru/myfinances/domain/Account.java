package ru.myfinances.domain;

import java.util.Objects;

public record Account(String salt, String passwordHash, Wallet wallet) {

    public Account {
        Objects.requireNonNull(salt);
        Objects.requireNonNull(passwordHash);
        Objects.requireNonNull(wallet);
    }

    public Account withWallet(Wallet replacement) {
        return new Account(salt, passwordHash, replacement);
    }
}
