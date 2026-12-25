package com.studentrecords.util;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class CsvWriterTest {
    @Test
    void quotesUnicodeAndNeutralizesFormulas() {
        assertThat(CsvWriter.escape("Léa, \"Li\"")).isEqualTo("\"Léa, \"\"Li\"\"\"");
        for (String formula : new String[]{"-2+1", "\t=1", "+2", " @SUM(A1)"}) {
            assertThat(CsvWriter.escape(formula)).isEqualTo("'" + formula);
        }
    }
}
