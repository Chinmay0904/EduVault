package com.studentrecords.util;

import java.io.IOException;
import java.io.Writer;

/** Minimal RFC 4180 CSV writer (quoting, double-quote escaping, CRLF rows). */
public final class CsvWriter {

    private static final String LINE_END = "\r\n";

    private CsvWriter() {
    }

    public static void writeRow(Writer writer, String... values) throws IOException {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                writer.write(',');
            }
            writer.write(escape(values[i]));
        }
        writer.write(LINE_END);
    }

    /**
     * Neutralises CSV formula injection: cells starting with =, +, - or @ are prefixed
     * with a single quote so spreadsheets treat them as text.
     */
    static String escape(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String safe = value;
        String trimmed = value.stripLeading();
        if (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0) {
            safe = "'" + safe;
        }
        if (safe.indexOf('"') >= 0) {
            safe = safe.replace("\"", "\"\"");
        }
        if (safe.indexOf(',') >= 0 || safe.indexOf('"') >= 0 || safe.indexOf('\n') >= 0 || safe.indexOf('\r') >= 0) {
            return "\"" + safe + "\"";
        }
        return safe;
    }
}
