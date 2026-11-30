package ru.myfinances.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Wallet {

    public static final String TRANSFERS = "Переводы";

    private final Set<String> categories = new LinkedHashSet<>();
    private final Map<String, BigDecimal> budgets = new LinkedHashMap<>();
    private final List<Operation> operations = new ArrayList<>();

    public Wallet() {
    }

    @JsonCreator
    public Wallet(@JsonProperty(value = "categories", required = true) List<String> categories,
                  @JsonProperty(value = "budgets", required = true) Map<String, BigDecimal> budgets,
                  @JsonProperty(value = "operations", required = true) List<Operation> operations) {
        categories.forEach(this::addCategory);
        budgets.forEach(this::setBudget);
        operations.forEach(this::record);
    }

    public Set<String> getCategories() {
        return Collections.unmodifiableSet(categories);
    }

    public Map<String, BigDecimal> getBudgets() {
        return Collections.unmodifiableMap(budgets);
    }

    public List<Operation> getOperations() {
        return Collections.unmodifiableList(operations);
    }

    public static String categoryName(String name) {
        if (name == null || name.isBlank() || !name.equals(name.strip())
            || name.chars().anyMatch(Character::isISOControl) || name.contains("\"")) {
            throw new IllegalArgumentException("Укажите название категории без кавычек и пробелов по краям.");
        }
        return name;
    }

    public void requireCategory(String name) {
        if (!categories.contains(name)) {
            throw new IllegalArgumentException("Категория не найдена: " + name);
        }
    }

    public void addCategory(String name) {
        if (!categories.add(categoryName(name))) {
            throw new IllegalArgumentException("Категория уже существует: " + name);
        }
    }

    public void renameCategory(String oldName, String newName) {
        requireCategory(oldName);
        if (oldName.equals(TRANSFERS)) {
            throw new IllegalArgumentException("Категория переводов имеет постоянное название.");
        }
        addCategory(newName);
        categories.remove(oldName);
        if (budgets.containsKey(oldName)) {
            budgets.put(newName, budgets.remove(oldName));
        }
        operations.replaceAll(op -> op.category().equals(oldName) ? op.withCategory(newName) : op);
    }

    public void removeCategory(String name) {
        requireCategory(name);
        if (budgets.containsKey(name) || operations.stream().anyMatch(op -> op.category().equals(name))) {
            throw new IllegalArgumentException("Удалить можно только пустую категорию без бюджета.");
        }
        categories.remove(name);
    }

    public void setBudget(String name, BigDecimal limit) {
        requireCategory(name);
        budgets.put(name, Money.positive(limit));
    }

    public void removeBudget(String name) {
        requireCategory(name);
        if (budgets.remove(name) == null) {
            throw new IllegalArgumentException("У категории нет бюджета: " + name);
        }
    }

    public void record(Operation operation) {
        requireCategory(operation.category());
        operations.add(operation);
    }

    public void recordTransfer(Operation operation) {
        categories.add(TRANSFERS);
        record(operation);
    }
}
