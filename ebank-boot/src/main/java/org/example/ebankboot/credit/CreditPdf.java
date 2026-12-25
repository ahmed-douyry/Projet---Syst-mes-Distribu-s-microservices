package org.example.ebankboot.credit;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.Normalizer;

@Service
public class CreditPdf {
    public byte[] create(CreditCalculator.Quote quote) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            PDPageContentStream stream = new PDPageContentStream(document, page);
            int y = 790;
            String[] summary = {"eBank - Simulation indicative de credit", "Capital: " + quote.capital() + " " + quote.currency(),
                    "Duree: " + quote.months() + " mois", "Taux annuel: " + quote.annualRate() + " %",
                    "Mensualite: " + quote.monthlyPayment(), "Interets totaux: " + quote.totalInterest(),
                    "Total a rembourser: " + quote.totalRepayment(), "", "Echeance | Mensualite | Capital | Interets | Reste du"};
            for (String line : summary) { write(stream, font, 11, y, line); y -= 19; }
            for (CreditCalculator.Installment row : quote.schedule()) {
                if (y < 50) { stream.close(); page = new PDPage(PDRectangle.A4); document.addPage(page); stream = new PDPageContentStream(document, page); y = 790; }
                write(stream, font, 9, y, row.number() + " | " + row.payment() + " | " + row.principal() + " | " + row.interest() + " | " + row.remaining());
                y -= 16;
            }
            stream.close();
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) { throw new IllegalStateException("Export PDF indisponible.", exception); }
    }

    private void write(PDPageContentStream stream, PDType1Font font, int size, int y, String value) throws IOException {
        String ascii = Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^\\x20-\\x7E]", "?");
        stream.beginText(); stream.setFont(font, size); stream.newLineAtOffset(40, y); stream.showText(ascii); stream.endText();
    }
}
