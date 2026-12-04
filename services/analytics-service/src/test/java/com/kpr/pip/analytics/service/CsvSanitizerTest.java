package com.kpr.pip.analytics.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CsvSanitizerTest {

    @Test
    void neutralizesFormulaInjectionPrefixesAndSanitizesNewlines() {
        assertEquals("\"'=CMD('calc')\"", CsvSanitizer.formatCell("=CMD('calc')"));
        assertEquals("\"'+SUM(A1:A2)\"", CsvSanitizer.formatCell("+SUM(A1:A2)"));
        assertEquals("\"'-1+1\"", CsvSanitizer.formatCell("-1+1"));
        assertEquals("\"'@SUM(1,1)\"", CsvSanitizer.formatCell("@SUM(1,1)"));
        assertEquals("\"'\t=1\"", CsvSanitizer.formatCell("\t=1"));
        assertEquals("\"'   =HYPERLINK()\"", CsvSanitizer.formatCell("   =HYPERLINK()"));
        assertEquals("\"Hello \"\"World\"\" Line2\"", CsvSanitizer.formatCell("Hello \"World\"\nLine2"));
        assertEquals("\"\"", CsvSanitizer.formatCell(null));
    }
}
