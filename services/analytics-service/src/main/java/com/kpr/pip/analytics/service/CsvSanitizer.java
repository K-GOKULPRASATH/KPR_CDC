package com.kpr.pip.analytics.service;

/**
 * Neutralizes spreadsheet DDE formula injection and applies RFC 4180 CSV escaping.
 */
public final class CsvSanitizer {

    private CsvSanitizer() {
    }

    public static String formatCell(Object rawValue) {
        if (rawValue == null) {
            return "\"\"";
        }
        String normalized = rawValue.toString()
            .replace("\r\n", " ")
            .replace('\n', ' ')
            .replace('\r', ' ');

        String neutralized = neutralizeFormula(normalized);
        String escaped = neutralized.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }

    public static String neutralizeFormula(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        char first = value.charAt(0);
        String trimmedStart = stripLeadingSpaces(value);
        char firstNonSpace = trimmedStart.isEmpty() ? '\0' : trimmedStart.charAt(0);

        if (isFormulaPrefix(first) || isFormulaPrefix(firstNonSpace)) {
            return "'" + value;
        }
        return value;
    }

    private static boolean isFormulaPrefix(char ch) {
        return ch == '=' || ch == '+' || ch == '-' || ch == '@' || ch == '\t' || ch == '\r';
    }

    private static String stripLeadingSpaces(String value) {
        int idx = 0;
        while (idx < value.length() && value.charAt(idx) == ' ') {
            idx++;
        }
        return value.substring(idx);
    }

    public static String formatRow(Object... cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(formatCell(cells[i]));
        }
        sb.append("\r\n");
        return sb.toString();
    }
}
