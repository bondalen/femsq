package com.femsq.web.ipg.excel;

import java.util.Locale;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.function.IntSupplier;
import org.apache.poi.ss.usermodel.Sheet;

/**
 * Разрешение ссылки на колонку Excel для Monf (§6.6.9.9 / ADR 016).
 *
 * <p>Форматы: буква ({@code AF}), 1-based номер ({@code 32}), подстрока заголовка
 * (как {@code limColumn}). Пусто → {@code autoFind}.
 */
public final class MonfExcelColumnRef {

    private MonfExcelColumnRef() {
    }

    /**
     * 0-based индекс колонки или −1, если не найдена.
     *
     * @param sheet        лист
     * @param ref          ссылка оператора; null/blank → autoFind
     * @param autoFind     поставщик 0-based индекса (−1 = нет)
     * @param headerScanRows макс. строк заголовка для режима подстроки
     */
    public static int resolve(
            Sheet sheet,
            String ref,
            IntSupplier autoFind,
            int headerScanRows) {
        Objects.requireNonNull(sheet, "sheet");
        Objects.requireNonNull(autoFind, "autoFind");
        if (ref == null || ref.isBlank()) {
            return autoFind.getAsInt();
        }
        String trimmed = ref.trim();
        OptionalInt letterOrNum = parseLetterOrNumber(trimmed);
        if (letterOrNum.isPresent()) {
            return letterOrNum.getAsInt();
        }
        return findHeaderContaining(sheet, headerScanRows, trimmed);
    }

    /**
     * Буква Excel ({@code A}…{@code XFD}) или 1-based номер → 0-based.
     */
    public static OptionalInt parseLetterOrNumber(String ref) {
        if (ref == null || ref.isBlank()) {
            return OptionalInt.empty();
        }
        String t = ref.trim();
        if (t.matches("^\\d+$")) {
            int oneBased = Integer.parseInt(t);
            if (oneBased < 1) {
                throw new IpgMonfExcelException("Номер колонки должен быть ≥1: " + t);
            }
            return OptionalInt.of(oneBased - 1);
        }
        if (t.matches("(?i)^[A-Z]+$")) {
            return OptionalInt.of(lettersToIndex0(t.toUpperCase(Locale.ROOT)));
        }
        return OptionalInt.empty();
    }

    /**
     * 0-based → буква ({@code A}, {@code AF}).
     */
    public static String toLetters(int col0) {
        if (col0 < 0) {
            return "?";
        }
        int n = col0 + 1;
        StringBuilder sb = new StringBuilder();
        while (n > 0) {
            int rem = (n - 1) % 26;
            sb.insert(0, (char) ('A' + rem));
            n = (n - 1) / 26;
        }
        return sb.toString();
    }

    static int lettersToIndex0(String letters) {
        int n = 0;
        for (int i = 0; i < letters.length(); i++) {
            char ch = letters.charAt(i);
            if (ch < 'A' || ch > 'Z') {
                throw new IpgMonfExcelException("Некорректная буква колонки: " + letters);
            }
            n = n * 26 + (ch - 'A' + 1);
        }
        return n - 1;
    }

    private static int findHeaderContaining(Sheet sheet, int scanRows, String needle) {
        String target = needle.toLowerCase(Locale.ROOT);
        int max = Math.min(sheet.getLastRowNum(), Math.max(0, scanRows));
        for (int r = 0; r <= max; r++) {
            var row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            short last = row.getLastCellNum();
            if (last < 0) {
                continue;
            }
            for (int c = 0; c < last; c++) {
                var cell = row.getCell(c);
                if (cell == null) {
                    continue;
                }
                String text = cell.toString();
                if (text == null || text.isBlank()) {
                    continue;
                }
                String norm = text.replace('\n', ' ').trim().toLowerCase(Locale.ROOT);
                if (norm.contains(target)) {
                    return c;
                }
            }
        }
        return -1;
    }
}
