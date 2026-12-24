package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgMonfParseRow;
import com.femsq.database.util.FemsqMoney;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

/**
 * Парсер помесячного Excel агента по якорям Access LdM (C2 §6.5).
 *
 * <p>Якоря: колонка кода/имени ({@code codeColumn}/{@code nameColumn} или авто «Код…»),
 * подстрока {@code limColumn}; маска кода {@code ???-???????}; суммы от колонки лимита
 * со смещением {@code sumFirst} (16 Q+M или 12 M). §6.6.9.9 / ADR 016.
 */
@Component
public class IpgMonfExcelParser {

    /** Разрешённые колонки кода и имени/stCost. */
    public record ResolvedCodeName(
            int codeCol0,
            int nameCol0,
            boolean codeAuto,
            boolean nameDefaultNeighbor) {
    }

    /** Access {@code ???-???????}: 3 символа + 7 цифр (часто {@code NNN-NNNNNNN}). */
    private static final Pattern CODE_MASK = Pattern.compile(
            "^\\d{3}-\\d{7}$");

    /** Подобъект / объект в составе стройки: {@code NNN-NNNNNNN.*}. */
    private static final Pattern CODE_OBJ = Pattern.compile(
            "^\\d{3}-\\d{7}\\..+");

    private static final Pattern HDR_TOTAL = Pattern.compile(
            ".*(итого|всего).*",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final String[] CODE_ANCHORS = {
            "Код стройки",
            "Код объекта/стройки",
            "Код объекта (ИУС)",
            "Код ИП",
            "Код"
    };

    private final DataFormatter formatter = new DataFormatter(Locale.ROOT);

    /**
     * Разбор файла по конфигу Monf (legacy: mask-hits + отсев costIts).
     *
     * @param filePath     путь xlsx
     * @param sheetHint    имя листа или null/blank → авто
     * @param limColumn     подстрока заголовка колонки лимита (обязательна)
     * @param quarter       true = 16 чисел Q+M
     * @param sumFirst      смещение первой суммы от колонки лимита (≥0)
     * @param costItsNames  имена направлений затрат (точный match Access) — отсев
     * @param branchColumn  якорь колонки филиала; null/blank → филиалы не читаются (§6.9.3)
     */
    public ParseOutcome parse(
            Path filePath,
            String sheetHint,
            String limColumn,
            boolean quarter,
            int sumFirst,
            Set<String> costItsNames,
            String branchColumn) {
        Objects.requireNonNull(filePath, "filePath");
        if (limColumn == null || limColumn.isBlank()) {
            throw new IpgMonfExcelException("Не задан якорь колонки лимита (limColumn)");
        }
        if (sumFirst < 0) {
            throw new IpgMonfExcelException("sumFirst не может быть отрицательным: " + sumFirst);
        }
        if (!Files.isRegularFile(filePath)) {
            throw new IpgMonfExcelException("Файл Excel не найден: " + filePath);
        }
        Set<String> costNames = costItsNames != null ? costItsNames : Set.of();
        double previousRatio = ZipSecureFile.getMinInflateRatio();
        ZipSecureFile.setMinInflateRatio(0.0);
        try (InputStream inputStream = Files.newInputStream(filePath);
             Workbook workbook = WorkbookFactory.create(inputStream)) {
            Sheet sheet = selectSheet(workbook, sheetHint);
            return parseSheet(sheet, limColumn.trim(), quarter, sumFirst, costNames, branchColumn);
        } catch (IpgMonfExcelException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new IpgMonfExcelException("Не удалось прочитать Excel: " + filePath, exception);
        } catch (Exception exception) {
            throw new IpgMonfExcelException(
                    "Ошибка разбора Monf Excel: " + filePath + " — " + exception.getMessage(),
                    exception);
        } finally {
            ZipSecureFile.setMinInflateRatio(previousRatio);
        }
    }

    /**
     * Колбэк хода разбора листа (heartbeat UI).
     */
    @FunctionalInterface
    public interface StagingProgress {
        /**
         * @param phase          чтение|…
         * @param excelRow1Based текущая строка Excel (1-based)
         * @param mainCount      накоплено main
         * @param revCount       накоплено rev
         */
        void onProgress(String phase, int excelRow1Based, int mainCount, int revCount);
    }

    /**
     * Колбэки разбора по окнам fSh (одно открытие книги).
     */
    public interface WindowStagingCallbacks {
        /** Перед разбором окна {@code index} (0-based). */
        void onWindowBegin(int index, int startRow1Based, int endRow1Based);

        /**
         * Пульс внутри окна.
         *
         * @param windowIndex индекс окна
         * @param phase       чтение|…
         */
        void onProgress(
                int windowIndex,
                String phase,
                int excelRow1Based,
                int mainCount,
                int revCount);

        /** После разбора окна (счётчики только этого окна). */
        void onWindowEnd(
                int index,
                int mainCount,
                int revCount,
                int objSkipped,
                int zeroLimSkipped);
    }

    /**
     * Разбор для кнопки «Разобрать» (§6.10 §4.5): без отсева costIts;
     * main = MASK|пустой код при lim≠0; rev = прочий код при lim≠0; OBJ/lim0 — счётчики.
     */
    public StagingOutcome parseStaging(
            Path filePath,
            String sheetHint,
            String limColumn,
            boolean quarter,
            int sumFirst,
            String branchColumn) {
        return parseStaging(filePath, sheetHint, limColumn, quarter, sumFirst, branchColumn, null, null);
    }

    /**
     * Как {@link #parseStaging(Path, String, String, boolean, int, String)}, плюс окна fSh и прогресс.
     *
     * @param windows  пары [start,end] 1-based inclusive; null/пусто → весь лист
     * @param progress nullable heartbeat
     */
    public StagingOutcome parseStaging(
            Path filePath,
            String sheetHint,
            String limColumn,
            boolean quarter,
            int sumFirst,
            String branchColumn,
            List<int[]> windows,
            StagingProgress progress) {
        return parseStagingWindows(
                filePath,
                sheetHint,
                limColumn,
                quarter,
                sumFirst,
                branchColumn,
                windows,
                progress == null
                        ? null
                        : new WindowStagingCallbacks() {
                            @Override
                            public void onWindowBegin(int index, int startRow1Based, int endRow1Based) {
                                // no-op
                            }

                            @Override
                            public void onProgress(
                                    int windowIndex,
                                    String phase,
                                    int excelRow1Based,
                                    int mainCount,
                                    int revCount) {
                                progress.onProgress(phase, excelRow1Based, mainCount, revCount);
                            }

                            @Override
                            public void onWindowEnd(
                                    int index,
                                    int mainCount,
                                    int revCount,
                                    int objSkipped,
                                    int zeroLimSkipped) {
                                // no-op
                            }
                        });
    }

    /**
     * Извлечение строк cost ∈ окон AGG (C2 §6.6.9.5e): имя/код/limYear без фильтра fSh.
     *
     * <p>Каждая excel-строка попадает в <strong>первое</strong> окно, где {@code start≤row≤end}.
     * Пустые строки и подобъекты ({@code CODE_OBJ}) пропускаются; zero-lim с именем — сохраняются.
     *
     * @param windows пары [start,end,aggKey] 1-based; {@code aggKey} → {@code iilmarAgg}
     */
    public List<AggExtractLine> extractAggCostWindows(
            Path filePath,
            String sheetHint,
            String limColumn,
            List<int[]> windows) {
        return extractAggCostWindows(filePath, sheetHint, limColumn, null, null, windows);
    }

    /**
     * Как {@link #extractAggCostWindows(Path, String, String, List)} с явными колонками кода/имени.
     */
    public List<AggExtractLine> extractAggCostWindows(
            Path filePath,
            String sheetHint,
            String limColumn,
            String codeColumn,
            String nameColumn,
            List<int[]> windows) {
        return extractAggCostWindows(
                filePath, sheetHint, limColumn, codeColumn, nameColumn, false, 1, windows);
    }

    /**
     * Строки окон агрегации: год, 12 месяцев и роль {@code COST|TOTAL} (§6.11.9.1).
     *
     * @param quarter  true = 16 клеток Q+M, как у строек
     * @param sumFirst смещение первой суммы от колонки лимита
     */
    public List<AggExtractLine> extractAggCostWindows(
            Path filePath,
            String sheetHint,
            String limColumn,
            String codeColumn,
            String nameColumn,
            boolean quarter,
            int sumFirst,
            List<int[]> windows) {
        Objects.requireNonNull(filePath, "filePath");
        Objects.requireNonNull(windows, "windows");
        if (limColumn == null || limColumn.isBlank()) {
            throw new IpgMonfExcelException("Не задан якорь колонки лимита (limColumn)");
        }
        if (sumFirst < 0) {
            throw new IpgMonfExcelException("sumFirst не может быть отрицательным: " + sumFirst);
        }
        if (windows.isEmpty()) {
            return List.of();
        }
        if (!Files.isRegularFile(filePath)) {
            throw new IpgMonfExcelException("Файл Excel не найден: " + filePath);
        }
        double previousRatio = ZipSecureFile.getMinInflateRatio();
        ZipSecureFile.setMinInflateRatio(0.0);
        try (InputStream inputStream = Files.newInputStream(filePath);
             Workbook workbook = WorkbookFactory.create(inputStream)) {
            Sheet sheet = selectSheet(workbook, sheetHint);
            ResolvedCodeName cols = resolveCodeName(sheet, codeColumn, nameColumn);
            int codeCol = cols.codeCol0();
            int nameCol = cols.nameCol0();
            int limCol = findLimColumn(sheet, limColumn.trim());
            if (limCol < 0) {
                throw new IpgMonfExcelException(
                        "На листе «" + sheet.getSheetName()
                                + "» не найден якорь лимита «" + limColumn + "»");
            }
            int firstSumOffsetFromCode = (limCol - codeCol) + sumFirst;
            int lastRowIdx = sheet.getLastRowNum();
            List<AggExtractLine> out = new ArrayList<>();
            Set<Integer> seenExcel = new java.util.HashSet<>();
            for (int[] w : windows) {
                if (w == null || w.length < 3) {
                    continue;
                }
                int start = Math.max(1, w[0]);
                int end = Math.max(start, w[1]);
                int aggKey = w[2];
                for (int excelRow = start; excelRow <= end; excelRow++) {
                    if (!seenExcel.add(excelRow)) {
                        continue;
                    }
                    int r = excelRow - 1;
                    if (r > lastRowIdx) {
                        break;
                    }
                    Row row = sheet.getRow(r);
                    if (row == null) {
                        continue;
                    }
                    String codeRaw = cellText(row.getCell(codeCol));
                    String code = codeRaw != null ? codeRaw.trim() : null;
                    if (code != null && !code.isEmpty() && CODE_OBJ.matcher(code).matches()) {
                        continue;
                    }
                    // AggRow.iilmarCode nvarchar(64): шапка/проза в колонке кода (014 AF) —
                    // не код стройки; обнуляем, иначе BatchUpdate truncate.
                    if (code != null && code.length() > 64) {
                        code = null;
                    }
                    String name = cellText(row.getCell(nameCol));
                    if (name != null) {
                        name = name.trim();
                        if (name.length() > 512) {
                            name = name.substring(0, 512);
                        }
                    }
                    boolean blankCode = code == null || code.isBlank();
                    boolean blankName = name == null || name.isBlank();
                    if (blankCode && blankName) {
                        continue;
                    }
                    BigDecimal limYear = cellMoney(row.getCell(limCol));
                    List<BigDecimal> months = new ArrayList<>(12);
                    List<BigDecimal> quarters = new ArrayList<>(4);
                    readSums(row, codeCol, firstSumOffsetFromCode, quarter, quarters, months);
                    String role = isHdrTotal(blankCode ? null : code, blankName ? null : name)
                            ? com.femsq.database.model.ImpIpgLoadMonfAggRowInsert.ROLE_TOTAL
                            : com.femsq.database.model.ImpIpgLoadMonfAggRowInsert.ROLE_COST;
                    out.add(new AggExtractLine(
                            aggKey,
                            excelRow,
                            blankName ? null : name,
                            blankCode ? null : code,
                            limYear == null ? null : FemsqMoney.roundMln(limYear),
                            months,
                            role));
                }
            }
            out.sort((a, b) -> Integer.compare(a.excelRow(), b.excelRow()));
            return List.copyOf(out);
        } catch (IpgMonfExcelException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new IpgMonfExcelException("Не удалось прочитать Excel: " + filePath, exception);
        } catch (Exception exception) {
            throw new IpgMonfExcelException(
                    "Ошибка extract AggRow Excel: " + filePath + " — " + exception.getMessage(),
                    exception);
        } finally {
            ZipSecureFile.setMinInflateRatio(previousRatio);
        }
    }

    /**
     * Разбор ∈ окон fSh: книга открывается один раз; каждое окно — отдельный проход по диапазону.
     *
     * @param windows   пары [start,end] 1-based; пусто/null → весь лист как одно «окно»
     * @param callbacks nullable; {@code onWindow*} вызываются по каждому окну
     */
    public StagingOutcome parseStagingWindows(
            Path filePath,
            String sheetHint,
            String limColumn,
            boolean quarter,
            int sumFirst,
            String branchColumn,
            List<int[]> windows,
            WindowStagingCallbacks callbacks) {
        return parseStagingWindows(
                filePath, sheetHint, limColumn, quarter, sumFirst, branchColumn,
                null, null, windows, callbacks);
    }

    /**
     * Как {@link #parseStagingWindows(Path, String, String, boolean, int, String, List, WindowStagingCallbacks)}
     * с явными колонками кода/имени (§6.6.9.9).
     */
    public StagingOutcome parseStagingWindows(
            Path filePath,
            String sheetHint,
            String limColumn,
            boolean quarter,
            int sumFirst,
            String branchColumn,
            String codeColumn,
            String nameColumn,
            List<int[]> windows,
            WindowStagingCallbacks callbacks) {
        Objects.requireNonNull(filePath, "filePath");
        if (limColumn == null || limColumn.isBlank()) {
            throw new IpgMonfExcelException("Не задан якорь колонки лимита (limColumn)");
        }
        if (sumFirst < 0) {
            throw new IpgMonfExcelException("sumFirst не может быть отрицательным: " + sumFirst);
        }
        if (!Files.isRegularFile(filePath)) {
            throw new IpgMonfExcelException("Файл Excel не найден: " + filePath);
        }
        double previousRatio = ZipSecureFile.getMinInflateRatio();
        ZipSecureFile.setMinInflateRatio(0.0);
        try (InputStream inputStream = Files.newInputStream(filePath);
             Workbook workbook = WorkbookFactory.create(inputStream)) {
            Sheet sheet = selectSheet(workbook, sheetHint);
            List<int[]> effective = (windows == null || windows.isEmpty())
                    ? List.of(new int[] {1, sheet.getLastRowNum() + 1})
                    : windows;
            List<StagingLine> main = new ArrayList<>();
            List<StagingLine> rev = new ArrayList<>();
            int objSkipped = 0;
            int zeroLimSkipped = 0;
            int codeCol1 = -1;
            int limCol1 = -1;
            String sheetName = sheet.getSheetName();
            for (int i = 0; i < effective.size(); i++) {
                int[] w = effective.get(i);
                int start = w[0];
                int end = w[1];
                if (callbacks != null) {
                    callbacks.onWindowBegin(i, start, end);
                }
                final int windowIndex = i;
                StagingOutcome part = parseSheetStagingRange(
                        sheet,
                        limColumn.trim(),
                        quarter,
                        sumFirst,
                        branchColumn,
                        codeColumn,
                        nameColumn,
                        start,
                        end,
                        callbacks == null
                                ? null
                                : (phase, excelRow, mainCnt, revCnt) -> callbacks.onProgress(
                                        windowIndex, phase, excelRow, mainCnt, revCnt));
                if (callbacks != null) {
                    callbacks.onWindowEnd(
                            i,
                            part.mainRows().size(),
                            part.revRows().size(),
                            part.objSkipped(),
                            part.zeroLimSkipped());
                }
                main.addAll(part.mainRows());
                rev.addAll(part.revRows());
                objSkipped += part.objSkipped();
                zeroLimSkipped += part.zeroLimSkipped();
                codeCol1 = part.codeColumn1Based();
                limCol1 = part.limColumn1Based();
                sheetName = part.sheetName();
            }
            int outOfWindow = countOutOfWindows(sheet.getLastRowNum() + 1, effective);
            return new StagingOutcome(
                    sheetName,
                    codeCol1,
                    limCol1,
                    List.copyOf(main),
                    List.copyOf(rev),
                    objSkipped,
                    zeroLimSkipped,
                    outOfWindow);
        } catch (IpgMonfExcelException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new IpgMonfExcelException("Не удалось прочитать Excel: " + filePath, exception);
        } catch (Exception exception) {
            throw new IpgMonfExcelException(
                    "Ошибка разбора Monf Excel (staging): " + filePath + " — " + exception.getMessage(),
                    exception);
        } finally {
            ZipSecureFile.setMinInflateRatio(previousRatio);
        }
    }

    private ParseOutcome parseSheet(
            Sheet sheet,
            String limColumn,
            boolean quarter,
            int sumFirst,
            Set<String> costNames,
            String branchColumn) {
        return parseSheet(sheet, limColumn, quarter, sumFirst, costNames, branchColumn, null, null);
    }

    private ParseOutcome parseSheet(
            Sheet sheet,
            String limColumn,
            boolean quarter,
            int sumFirst,
            Set<String> costNames,
            String branchColumn,
            String codeColumn,
            String nameColumn) {
        ResolvedCodeName cols = resolveCodeName(sheet, codeColumn, nameColumn);
        int codeCol = cols.codeCol0();
        int nameCol = cols.nameCol0();
        int limCol = findLimColumn(sheet, limColumn);
        int branchCol = findBranchColumn(sheet, branchColumn);
        if (limCol < 0) {
            throw new IpgMonfExcelException(
                    "На листе «" + sheet.getSheetName()
                            + "» не найден якорь лимита «" + limColumn + "»");
        }
        int ddOffset = limCol - codeCol;
        int firstSumOffsetFromCode = ddOffset + sumFirst;

        List<ImpIpgMonfParseRow> loaded = new ArrayList<>();
        List<ImpIpgMonfParseRow> skippedRows = new ArrayList<>();
        int codeHits = 0;
        int lastRow = sheet.getLastRowNum();
        for (int r = 0; r <= lastRow; r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            String code = cellText(row.getCell(codeCol));
            if (code == null || !CODE_MASK.matcher(code.trim()).matches()) {
                continue;
            }
            codeHits++;
            String cstCode = code.trim();
            String name = cellText(row.getCell(nameCol));
            String branchLabel = branchCol >= 0 ? cellText(row.getCell(branchCol)) : null;
            BigDecimal limYear = cellMoney(row.getCell(limCol));
            List<BigDecimal> quarters = new ArrayList<>(4);
            List<BigDecimal> months = new ArrayList<>(12);
            readSums(row, codeCol, firstSumOffsetFromCode, quarter, quarters, months);
            if (limYear == null || limYear.compareTo(BigDecimal.ZERO) == 0) {
                skippedRows.add(new ImpIpgMonfParseRow(
                        r + 1,
                        cstCode,
                        name,
                        FemsqMoney.roundMln(limYear),
                        copyNullable(quarters),
                        copyNullable(months),
                        true,
                        "ZERO_LIM",
                        branchLabel));
                continue;
            }
            if (name != null && (costNames.contains(name.trim())
                    || costNames.contains(MonfCostNamedRoleFix.normalizeName(name)))) {
                skippedRows.add(new ImpIpgMonfParseRow(
                        r + 1,
                        cstCode,
                        name,
                        FemsqMoney.roundMln(limYear),
                        copyNullable(quarters),
                        copyNullable(months),
                        true,
                        "COST",
                        branchLabel));
                continue;
            }
            loaded.add(new ImpIpgMonfParseRow(
                    r + 1,
                    cstCode,
                    name,
                    FemsqMoney.roundMln(limYear),
                    copyNullable(quarters),
                    copyNullable(months),
                    false,
                    null,
                    branchLabel));
        }
        return new ParseOutcome(
                sheet.getSheetName(),
                codeCol + 1,
                limCol + 1,
                codeHits,
                skippedRows.size(),
                List.copyOf(loaded),
                List.copyOf(skippedRows));
    }

    /**
     * Построчная классификация ∈ [{@code startRow1Based}…{@code endRow1Based}] для persist Row / RowRev.
     *
     * @param progress nullable; счётчики main/rev — только этого диапазона
     */
    private StagingOutcome parseSheetStagingRange(
            Sheet sheet,
            String limColumn,
            boolean quarter,
            int sumFirst,
            String branchColumn,
            String codeColumn,
            String nameColumn,
            int startRow1Based,
            int endRow1Based,
            StagingProgress progress) {
        ResolvedCodeName cols = resolveCodeName(sheet, codeColumn, nameColumn);
        int codeCol = cols.codeCol0();
        int nameCol = cols.nameCol0();
        int limCol = findLimColumn(sheet, limColumn);
        int branchCol = findBranchColumn(sheet, branchColumn);
        if (limCol < 0) {
            throw new IpgMonfExcelException(
                    "На листе «" + sheet.getSheetName()
                            + "» не найден якорь лимита «" + limColumn + "»");
        }
        int firstSumOffsetFromCode = (limCol - codeCol) + sumFirst;
        List<StagingLine> main = new ArrayList<>();
        List<StagingLine> rev = new ArrayList<>();
        int objSkipped = 0;
        int zeroLimSkipped = 0;
        int lastRowIdx = sheet.getLastRowNum();
        int from = Math.max(1, startRow1Based);
        int to = Math.max(from, endRow1Based);
        long lastPulseMs = 0L;
        for (int excelRow = from; excelRow <= to; excelRow++) {
            int r = excelRow - 1;
            if (r > lastRowIdx) {
                break;
            }
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            String codeRaw = cellText(row.getCell(codeCol));
            String code = codeRaw != null ? codeRaw.trim() : null;
            String name = cellText(row.getCell(nameCol));
            String branchLabel = branchCol >= 0 ? cellText(row.getCell(branchCol)) : null;
            BigDecimal limYear = cellMoney(row.getCell(limCol));
            List<BigDecimal> quarters = new ArrayList<>(4);
            List<BigDecimal> months = new ArrayList<>(12);
            readSums(row, codeCol, firstSumOffsetFromCode, quarter, quarters, months);
            boolean limNz = limYear != null && limYear.compareTo(BigDecimal.ZERO) != 0;
            if (code != null && CODE_OBJ.matcher(code).matches()) {
                objSkipped++;
                continue;
            }
            if (!limNz) {
                if ((code != null && !code.isBlank()) || (name != null && !name.isBlank())) {
                    zeroLimSkipped++;
                }
                continue;
            }
            BigDecimal lim = FemsqMoney.roundMln(limYear);
            List<BigDecimal> qCopy = copyNullable(quarters);
            List<BigDecimal> mCopy = copyNullable(months);
            if (code == null || code.isBlank()) {
                main.add(new StagingLine(
                        excelRow, null, name, lim, qCopy, mCopy, branchLabel, "DETAIL", null));
            } else if (CODE_MASK.matcher(code).matches()) {
                main.add(new StagingLine(
                        excelRow, code, name, lim, qCopy, mCopy, branchLabel, "PENDING", null));
            } else {
                String reason = isHdrTotal(code, name) ? "HDR_TOTAL" : "OTHER_CODE";
                rev.add(new StagingLine(
                        excelRow, code, name, lim, qCopy, mCopy, branchLabel, "REV", reason));
            }
            long now = System.currentTimeMillis();
            if (progress != null && (excelRow % 250 == 0 || now - lastPulseMs >= 2000L)) {
                progress.onProgress("чтение", excelRow, main.size(), rev.size());
                lastPulseMs = now;
            }
        }
        if (progress != null) {
            progress.onProgress("чтение", to, main.size(), rev.size());
        }
        return new StagingOutcome(
                sheet.getSheetName(),
                codeCol + 1,
                limCol + 1,
                List.copyOf(main),
                List.copyOf(rev),
                objSkipped,
                zeroLimSkipped,
                0);
    }

    /**
     * Число строк листа 1…{@code lastExcelRow}, не покрытых ни одним окном.
     */
    private static int countOutOfWindows(int lastExcelRow, List<int[]> windows) {
        if (windows == null || windows.isEmpty() || lastExcelRow < 1) {
            return 0;
        }
        int out = 0;
        for (int excelRow = 1; excelRow <= lastExcelRow; excelRow++) {
            boolean in = false;
            for (int[] w : windows) {
                if (w != null && w.length >= 2 && excelRow >= w[0] && excelRow <= w[1]) {
                    in = true;
                    break;
                }
            }
            if (!in) {
                out++;
            }
        }
        return out;
    }

    /**
     * Признак итоговой/сводной строки для RowRev.
     */
    private static boolean isHdrTotal(String code, String name) {
        if (code != null && HDR_TOTAL.matcher(code).matches()) {
            return true;
        }
        return name != null && HDR_TOTAL.matcher(name).matches();
    }

    /**
     * Читает Q/M с строки (Access OffsetInt).
     */
    private void readSums(
            Row row,
            int codeCol,
            int firstSumOffsetFromCode,
            boolean quarter,
            List<BigDecimal> quarters,
            List<BigDecimal> months) {
        if (quarter) {
            // Access: Q1,M1,M2,M3, Q2,M4… — 16 клеток от OffsetInt
            for (int i = 0; i < 16; i++) {
                BigDecimal v = cellMoney(row.getCell(codeCol + firstSumOffsetFromCode + i));
                if (i % 4 == 0) {
                    quarters.add(v);
                } else {
                    months.add(v);
                }
            }
        } else {
            for (int i = 0; i < 12; i++) {
                months.add(cellMoney(row.getCell(codeCol + firstSumOffsetFromCode + i)));
            }
        }
        while (months.size() < 12) {
            months.add(null);
        }
        while (quarter && quarters.size() < 4) {
            quarters.add(null);
        }
    }

    private Sheet selectSheet(Workbook workbook, String sheetHint) {
        if (sheetHint != null && !sheetHint.isBlank()) {
            Sheet sheet = workbook.getSheet(sheetHint.trim());
            if (sheet == null) {
                throw new IpgMonfExcelException("Лист не найден: «" + sheetHint + "»");
            }
            return sheet;
        }
        Sheet best = null;
        for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
            Sheet sheet = workbook.getSheetAt(i);
            if (findCodeColumn(sheet) >= 0) {
                best = sheet;
                // prefer name containing sql (агентские выгрузки)
                String name = sheet.getSheetName().toLowerCase(Locale.ROOT);
                if (name.contains("sql") || name.contains("план")) {
                    return sheet;
                }
            }
        }
        if (best != null) {
            return best;
        }
        if (workbook.getNumberOfSheets() == 0) {
            throw new IpgMonfExcelException("В книге нет листов");
        }
        return workbook.getSheetAt(0);
    }

    private int findCodeColumn(Sheet sheet) {
        int scanRows = Math.min(sheet.getLastRowNum(), 30);
        for (String anchor : CODE_ANCHORS) {
            int col = findHeaderContaining(sheet, scanRows, anchor, "Код".equals(anchor));
            if (col >= 0) {
                return col;
            }
        }
        return -1;
    }

    /**
     * Код и имя/stCost: явные ссылки оператора или legacy автопоиск + сосед.
     */
    ResolvedCodeName resolveCodeName(Sheet sheet, String codeColumn, String nameColumn) {
        int scanRows = Math.min(sheet.getLastRowNum(), 30);
        boolean codeAuto = codeColumn == null || codeColumn.isBlank();
        int codeCol = MonfExcelColumnRef.resolve(
                sheet, codeColumn, () -> findCodeColumn(sheet), scanRows);
        if (codeCol < 0) {
            throw new IpgMonfExcelException(
                    "На листе «" + sheet.getSheetName()
                            + "» не найдена колонка кода"
                            + (codeAuto ? " (автопоиск «Код…»)" : " «" + codeColumn.trim() + "»"));
        }
        boolean nameBlank = nameColumn == null || nameColumn.isBlank();
        int nameCol;
        boolean nameDefaultNeighbor;
        if (nameBlank) {
            nameCol = codeCol + 1;
            nameDefaultNeighbor = true;
        } else {
            nameCol = MonfExcelColumnRef.resolve(sheet, nameColumn, () -> codeCol + 1, scanRows);
            nameDefaultNeighbor = false;
            if (nameCol < 0) {
                throw new IpgMonfExcelException(
                        "На листе «" + sheet.getSheetName()
                                + "» не найдена колонка имени/stCost «" + nameColumn.trim() + "»");
            }
        }
        return new ResolvedCodeName(codeCol, nameCol, codeAuto, nameDefaultNeighbor);
    }

    private int findLimColumn(Sheet sheet, String limColumn) {
        int scanRows = Math.min(sheet.getLastRowNum(), 30);
        return findHeaderContaining(sheet, scanRows, limColumn, false);
    }

    /**
     * Колонка филиала по якорю Monf (§6.9.3); -1 если якорь пуст или не найден.
     */
    private int findBranchColumn(Sheet sheet, String branchColumn) {
        if (branchColumn == null || branchColumn.isBlank()) {
            return -1;
        }
        int scanRows = Math.min(sheet.getLastRowNum(), 30);
        return findHeaderContaining(sheet, scanRows, branchColumn.trim(), false);
    }

    /**
     * Ищет первую ячейку в первых {@code scanRows}, содержащую текст (или exact для whole).
     *
     * @return 0-based column или -1
     */
    private int findHeaderContaining(Sheet sheet, int scanRows, String needle, boolean whole) {
        String target = needle.toLowerCase(Locale.ROOT);
        for (int r = 0; r <= scanRows; r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            short last = row.getLastCellNum();
            if (last < 0) {
                continue;
            }
            for (int c = 0; c < last; c++) {
                String text = cellText(row.getCell(c));
                if (text == null) {
                    continue;
                }
                String norm = text.replace('\n', ' ').trim().toLowerCase(Locale.ROOT);
                if (whole) {
                    if (norm.equals(target)) {
                        return c;
                    }
                } else if (norm.contains(target)) {
                    return c;
                }
            }
        }
        return -1;
    }

    private String cellText(Cell cell) {
        if (cell == null) {
            return null;
        }
        String text = formatter.formatCellValue(cell);
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }

    /**
     * Копия списка с nullable-элементами ({@link List#copyOf} их запрещает).
     */
    private static List<BigDecimal> copyNullable(List<BigDecimal> values) {
        return Collections.unmodifiableList(new ArrayList<>(values));
    }

    private BigDecimal cellMoney(Cell cell) {
        if (cell == null) {
            return null;
        }
        CellType type = cell.getCellType();
        if (type == CellType.FORMULA) {
            type = cell.getCachedFormulaResultType();
        }
        if (type == CellType.NUMERIC) {
            return FemsqMoney.roundMln(BigDecimal.valueOf(cell.getNumericCellValue()));
        }
        if (type == CellType.STRING) {
            String raw = cell.getStringCellValue();
            if (raw == null || raw.isBlank()) {
                return null;
            }
            String normalized = raw.trim().replace('\u00a0', ' ').replace(" ", "").replace(',', '.');
            try {
                return FemsqMoney.roundMln(new BigDecimal(normalized));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    /**
     * Исход разбора одного листа.
     *
     * @param rows         корни стройки (не skipped) — контракт §6.5
     * @param skippedRows  mask-hits с ZERO_LIM / COST — для ProgPrep A
     */
    public record ParseOutcome(
            String sheetName,
            int codeColumn1Based,
            int limColumn1Based,
            int codeHits,
            int skippedCount,
            List<ImpIpgMonfParseRow> rows,
            List<ImpIpgMonfParseRow> skippedRows) {

        public ParseOutcome {
            rows = rows == null ? List.of() : List.copyOf(rows);
            skippedRows = skippedRows == null ? List.of() : List.copyOf(skippedRows);
        }

        /**
         * Совместимость со старыми вызовами без skippedRows.
         */
        public ParseOutcome(
                String sheetName,
                int codeColumn1Based,
                int limColumn1Based,
                int codeHits,
                int skippedCount,
                List<ImpIpgMonfParseRow> rows) {
            this(sheetName, codeColumn1Based, limColumn1Based, codeHits, skippedCount, rows, List.of());
        }

        public int loadedCount() {
            return rows.size();
        }

        public List<ImpIpgMonfParseRow> rowsView() {
            return Collections.unmodifiableList(rows);
        }

        /**
         * Все mask-hits (корни + skipped), по порядку Excel.
         */
        public List<ImpIpgMonfParseRow> allMaskHits() {
            List<ImpIpgMonfParseRow> all = new ArrayList<>(rows.size() + skippedRows.size());
            all.addAll(rows);
            all.addAll(skippedRows);
            all.sort((a, b) -> Integer.compare(a.rowNo(), b.rowNo()));
            return List.copyOf(all);
        }
    }

    /**
     * Строка Excel ∈ AGG для persist {@code impIpgLoadMonfAggRow} (§6.6.9.5e).
     *
     * @param aggKey   FK окна
     * @param excelRow 1-based
     * @param name     имя (trim) или null
     * @param code     код или null
     * @param limYear  lim год млн ₽ (scale 8) или null
     */
    public record AggExtractLine(
            int aggKey,
            int excelRow,
            String name,
            String code,
            BigDecimal limYear,
            List<BigDecimal> months,
            String role) {

        /**
         * Компактный конструктор: 12 месяцев и роль COST по умолчанию.
         */
        public AggExtractLine {
            months = com.femsq.database.model.ImpIpgLoadMonfAggRowInsert.copyMonths(months);
            if (role == null || role.isBlank()) {
                role = com.femsq.database.model.ImpIpgLoadMonfAggRowInsert.ROLE_COST;
            }
        }

        /**
         * Совместимый конструктор без месяцев.
         */
        public AggExtractLine(
                int aggKey,
                int excelRow,
                String name,
                String code,
                BigDecimal limYear) {
            this(
                    aggKey,
                    excelRow,
                    name,
                    code,
                    limYear,
                    null,
                    com.femsq.database.model.ImpIpgLoadMonfAggRowInsert.ROLE_COST);
        }

        /**
         * Строка «Всего» агента.
         */
        public boolean isAgentTotal() {
            return com.femsq.database.model.ImpIpgLoadMonfAggRowInsert.ROLE_TOTAL.equals(role);
        }
    }

    /**
     * Строка кандидата staging («Разобрать»).
     *
     * @param role       PENDING | DETAIL | REV
     * @param revReason  OTHER_CODE | HDR_TOTAL для REV; иначе null
     */
    public record StagingLine(
            int rowNo,
            String code,
            String name,
            BigDecimal limYear,
            List<BigDecimal> quarters,
            List<BigDecimal> months,
            String branchLabel,
            String role,
            String revReason) {
        public StagingLine {
            quarters = quarters == null ? List.of() : copyNullable(quarters);
            months = months == null ? List.of() : copyNullable(months);
        }
    }

    /**
     * Исход parseStaging: main → Row, rev → RowRev.
     *
     * @param outOfWindowSkipped строки вне fSh (если окна заданы)
     */
    public record StagingOutcome(
            String sheetName,
            int codeColumn1Based,
            int limColumn1Based,
            List<StagingLine> mainRows,
            List<StagingLine> revRows,
            int objSkipped,
            int zeroLimSkipped,
            int outOfWindowSkipped) {
        public StagingOutcome {
            mainRows = mainRows == null ? List.of() : List.copyOf(mainRows);
            revRows = revRows == null ? List.of() : List.copyOf(revRows);
        }
    }
}
