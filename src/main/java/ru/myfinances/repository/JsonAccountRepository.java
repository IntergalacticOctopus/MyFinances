package ru.myfinances.repository;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import ru.myfinances.domain.Account;

public class JsonAccountRepository implements AccountRepository, AutoCloseable {

    private final Path file;
    private final FileChannel lockChannel;

    public JsonAccountRepository(Path directory) throws IOException {
        Files.createDirectories(directory);
        file = directory.resolve("accounts.json");
        lockChannel = FileChannel.open(directory.resolve("accounts.lock"),
            StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            FileLock lock = lockChannel.tryLock();
            if (lock == null) {
                throw new IOException("Это хранилище уже открыто другим процессом.");
            }
        } catch (IOException | RuntimeException e) {
            lockChannel.close();
            throw e;
        }
    }

    @Override
    public Map<String, Account> load() throws IOException {
        if (Files.notExists(file)) {
            return new LinkedHashMap<>();
        }
        return new LinkedHashMap<>(JsonFiles.read(file, Database.class).accounts());
    }

    @Override
    public void save(Map<String, Account> accounts) throws IOException {
        Path temp = Files.createTempFile(file.getParent(), "accounts-", ".tmp");
        try {
            Files.write(temp, JsonFiles.encode(new Database(1, accounts)));
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    @Override
    public void close() throws IOException {
        lockChannel.close();
    }

    private record Database(int version, Map<String, Account> accounts) {

        private Database {
            if (version != 1 || accounts == null || accounts.values().stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException("Некорректное хранилище.");
            }
        }
    }
}
