package com.femsq.web.ipg.excel;

import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import com.femsq.database.model.ImpIpgLoadMonfSh;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * L1 «Окна схем» / чтение Excel для «Ход» Parse (читаемость §6.10.6.10).
 *
 * <p>Без сленга {@code main/rev/obj/zeroLim/fSh/RowRev} в summary.
 */
public final class MonfParseShHodLog {

    /** Заголовок L1. */
    public static final String TITLE = "Окна схем";

    private MonfParseShHodLog() {
    }

    /**
     * Сводный leaf после списка окон.
     */
    public static List<String> overviewLines(
            List<ImpIpgLoadMonfSh> schemes, Map<Integer, String> schemeNames) {
        Objects.requireNonNull(schemes, "schemes");
        Map<Integer, String> names = schemeNames == null ? Map.of() : schemeNames;
        List<String> lines = new ArrayList<>(1 + schemes.size());
        lines.add("Задано окон: " + schemes.size());
        List<ImpIpgLoadMonfSh> sorted = new ArrayList<>(schemes);
        sorted.sort(Comparator.comparingInt(ImpIpgLoadMonfSh::iilmsNum));
        for (ImpIpgLoadMonfSh sh : sorted) {
            lines.add("· " + windowTitle(sh, names));
        }
        return List.copyOf(lines);
    }

    /** L2 заголовок одного окна. */
    public static String windowTitle(ImpIpgLoadMonfSh sh, Map<Integer, String> schemeNames) {
        return "Окно " + sh.iilmsNum()
                + " · " + schemeName(sh, schemeNames)
                + " · строки Excel " + sh.iilmsStart() + "–" + sh.iilmsEnd();
    }

    /**
     * Closing одного окна (без вложенного «Чтение / разбор»).
     */
    public static String windowClosing(int taken, int rev, int zeroLim, int objSkipped) {
        StringBuilder sb = new StringBuilder();
        sb.append("Взято в таблицу: ").append(taken).append(" строк");
        if (rev > 0) {
            sb.append(" · на проверку: ").append(rev);
        }
        if (zeroLim > 0) {
            sb.append(" · пропущено с нулевым лимитом: ").append(zeroLim);
        }
        if (objSkipped > 0) {
            sb.append(" · отсеяно прочее: ").append(objSkipped);
        }
        return sb.toString();
    }

    /** Итог по всем окнам. */
    public static String totalsLine(
            int taken, int rev, int zeroLim, int objSkipped, int outOfWindow) {
        StringBuilder sb = new StringBuilder();
        sb.append("По всем окнам: в таблицу ").append(taken);
        if (rev > 0) {
            sb.append(" · на проверку ").append(rev);
        }
        if (zeroLim > 0) {
            sb.append(" · нулевой лимит ").append(zeroLim);
        }
        if (objSkipped > 0) {
            sb.append(" · отсеяно прочее ").append(objSkipped);
        }
        if (outOfWindow > 0) {
            sb.append(" · вне окон ").append(outOfWindow);
        }
        return sb.toString();
    }

    /** Заголовок L2 записи. */
    public static final String WRITE_TITLE = "Запись в промежуточную таблицу";

    public static String writeDone(int taken, int rev, String elapsed) {
        return "Запись: " + taken + " строк"
                + (rev > 0 ? " · на проверку " + rev : " · на проверку 0")
                + " · t=" + elapsed;
    }

    public static String writeClosing() {
        return "Запись выполнена";
    }

    /** Closing L1. */
    public static String schemesClosing(int taken) {
        return "Готово · " + taken + " строк в таблице разбора";
    }

    /** Closing L0 Разбор. */
    public static String parseClosing(int taken, int rev, String elapsed) {
        return "Разбор завершён · в таблице " + taken
                + " · на проверку " + rev
                + " · t=" + elapsed;
    }

    public static String progressLine(
            String phaseRu, int excelRow, int taken, int rev, String elapsed, String dotsHtml) {
        return "идёт · " + phaseRu
                + " · строка Excel≈" + excelRow
                + " · в таблицу≈" + taken
                + " · на проверку≈" + rev
                + " · t=" + elapsed
                + " " + dotsHtml;
    }

    static String schemeName(ImpIpgLoadMonfSh sh, Map<Integer, String> schemeNames) {
        String nm = schemeNames.get(sh.iilmsScheme());
        if (nm != null && !nm.isBlank()) {
            return ImpIpgLoadLogContext.esc(nm.trim());
        }
        return "схема #" + sh.iilmsScheme();
    }
}
