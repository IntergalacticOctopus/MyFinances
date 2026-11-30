package ru.myfinances.console;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record CommandLine(List<String> words) {

    private static final Pattern WORD = Pattern.compile("\\G\\s*(?:\"([^\"]*)\"|([^\\s\"]+))(?=\\s|$)");

    static CommandLine parse(String line) {
        String trimmed = line.strip();
        List<String> words = new ArrayList<>();
        Matcher matcher = WORD.matcher(trimmed);
        int end = 0;
        while (matcher.find()) {
            words.add(matcher.group(1) == null ? matcher.group(2) : matcher.group(1));
            end = matcher.end();
        }
        if (end != trimmed.length()) {
            throw new IllegalArgumentException("Проверьте двойные кавычки и пробелы между аргументами.");
        }
        return new CommandLine(words);
    }

    void expect(int min, int max, String usage) {
        int count = words.size() - 1;
        if (count < min || count > max) {
            throw new IllegalArgumentException("Формат команды: " + usage);
        }
    }

    String get(int index) {
        return words.get(index);
    }

    BigDecimal amount(int index) {
        String value = get(index).replace(',', '.');
        if (!value.matches("[0-9]+(?:\\.[0-9]{1,2})?")) {
            throw new IllegalArgumentException("Введите сумму в рублях, например 125.50.");
        }
        return new BigDecimal(value);
    }

    LocalDate date(int index) {
        try {
            return LocalDate.parse(get(index));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Дата должна быть в формате ГГГГ-ММ-ДД.");
        }
    }
}
