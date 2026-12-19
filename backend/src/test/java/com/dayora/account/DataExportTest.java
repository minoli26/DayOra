package com.dayora.account;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** E29-03: CSV files open correctly and safely in a spreadsheet. */
class DataExportTest {

    @Test
    void quotesTextAndDefusesFormulas() {
        assertThat(DataExport.cell("Tea")).isEqualTo("Tea");
        assertThat(DataExport.cell("Tea, \"plain\"")).isEqualTo("\"Tea, \"\"plain\"\"\"");
        assertThat(DataExport.cell("=HYPERLINK(1)")).isEqualTo("'=HYPERLINK(1)");
        assertThat(DataExport.cell("@SUM(A1,A2)")).isEqualTo("\"'@SUM(A1,A2)\"");
    }

    @Test
    void rowsWithDifferentFieldsShareOneHeader() throws Exception {
        ArrayNode rows = (ArrayNode) new ObjectMapper().readTree(
                "[{\"name\":\"තේ\",\"amount\":-5.50},{\"name\":null,\"done\":true}]");
        assertThat(DataExport.csv(rows)).isEqualTo("\uFEFFname,amount,done\r\nතේ,-5.5,\r\n,,true\r\n");
    }
}
