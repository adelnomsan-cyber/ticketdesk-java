package de.ticketdesk.reports.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CsvSanitizerTest {

    @Test
    void neutralisesFormulaLeadingValues() {
        assertThat(CsvSanitizer.cell("=cmd|' /C calc'!A0")).startsWith("'=");
        assertThat(CsvSanitizer.cell("+49")).isEqualTo("'+49");
        assertThat(CsvSanitizer.cell("-1")).isEqualTo("'-1");
        assertThat(CsvSanitizer.cell("@SUM(A1)")).isEqualTo("'@SUM(A1)");
    }

    @Test
    void quotesSeparatorsAndQuotes() {
        assertThat(CsvSanitizer.cell("a,b")).isEqualTo("\"a,b\"");
        assertThat(CsvSanitizer.cell("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(CsvSanitizer.row("P1", 4, "n/a")).isEqualTo("P1,4,n/a");
        assertThat(CsvSanitizer.cell(null)).isEmpty();
    }
}
