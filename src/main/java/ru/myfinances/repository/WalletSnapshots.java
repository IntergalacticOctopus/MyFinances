package ru.myfinances.repository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import ru.myfinances.domain.Wallet;

public class WalletSnapshots {

    public void exportWallet(Path path, String owner, Wallet wallet) throws IOException {
        byte[] data = JsonFiles.encode(new Snapshot(1, owner, wallet));
        Files.write(path, data, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    }

    public Wallet importWallet(Path path, String owner) throws IOException {
        Snapshot snapshot = JsonFiles.read(path, Snapshot.class);
        if (!owner.equals(snapshot.owner())) {
            throw new IllegalArgumentException("Снимок принадлежит другому пользователю.");
        }
        return snapshot.wallet();
    }

    private record Snapshot(int version, String owner, Wallet wallet) {

        private Snapshot {
            if (version != 1 || owner == null || wallet == null) {
                throw new IllegalArgumentException("Некорректный формат снимка.");
            }
        }
    }
}
