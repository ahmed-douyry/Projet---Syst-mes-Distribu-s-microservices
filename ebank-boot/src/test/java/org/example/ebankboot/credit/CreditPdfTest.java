package org.example.ebankboot.credit;

import org.apache.pdfbox.Loader;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CreditPdfTest {
    @Test
    void exportsCompleteAmortizationAsPdf() throws Exception {
        CreditPolicy policy = new CreditPolicy(new BigDecimal("5000"), new BigDecimal("500000"), 12, 84, "4.5", "MAD");
        var quote = new CreditCalculator(policy).quote(new BigDecimal("100000"), 84);

        byte[] bytes = new CreditPdf().create(quote);

        assertThat(bytes).startsWith("%PDF".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        try (var document = Loader.loadPDF(bytes)) {
            assertThat(document.getNumberOfPages()).isGreaterThan(1);
        }
    }
}
