package ru.myfinances.repository;

import java.io.IOException;
import java.util.Map;

import ru.myfinances.domain.Account;

public interface AccountRepository {

    Map<String, Account> load() throws IOException;

    void save(Map<String, Account> accounts) throws IOException;
}
