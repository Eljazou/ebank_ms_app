package com.example.statementservice.web;

import com.example.statementservice.domain.OperationType;
import com.example.statementservice.domain.Statement;
import com.example.statementservice.domain.StatementLine;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.text.NumberFormat;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

/** Relevé au format PDF (téléchargé depuis Angular). */
@Component
public class StatementPdfRenderer {

    private static final Locale FR = Locale.FRANCE;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", FR);
    private static final Color PRIMARY = new Color(37, 99, 235);
    private static final Color LIGHT = new Color(241, 245, 249);

    public byte[] render(Statement s) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 40, 40, 40, 40);
        PdfWriter.getInstance(document, out);
        document.open();

        Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, PRIMARY);
        Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
        Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10);
        Font muted = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.GRAY);

        document.add(new Paragraph("ebank - Relevé de compte", title));
        document.add(new Paragraph(monthLabel(s.getPeriod()), bold));
        document.add(new Paragraph(" "));
        document.add(new Paragraph("Titulaire : " + nullToDash(s.getCustomerName()), normal));
        document.add(new Paragraph("Compte : " + s.getAccountId() + " (" + nullToDash(s.getAccountType()) + ")", normal));
        document.add(new Paragraph(" "));

        PdfPTable totals = new PdfPTable(4);
        totals.setWidthPercentage(100);
        for (String header : new String[]{"Solde d'ouverture", "Total débits", "Total crédits", "Solde de clôture"}) {
            totals.addCell(cell(header, bold, LIGHT));
        }
        totals.addCell(cell(money(s.getOpeningBalance()), normal, null));
        totals.addCell(cell("- " + money(s.getTotalDebits()), normal, null));
        totals.addCell(cell("+ " + money(s.getTotalCredits()), normal, null));
        totals.addCell(cell(money(s.getClosingBalance()), bold, null));
        document.add(totals);
        document.add(new Paragraph(" "));

        document.add(new Paragraph("Opérations du mois (" + s.getOperationCount() + ")", bold));
        document.add(new Paragraph(" "));
        PdfPTable table = new PdfPTable(new float[]{3, 5, 2.5f, 2.5f});
        table.setWidthPercentage(100);
        for (String header : new String[]{"Date", "Libellé", "Débit", "Crédit"}) {
            table.addCell(cell(header, bold, LIGHT));
        }
        ZoneId zone = ZoneId.systemDefault();
        for (StatementLine line : s.getLines()) {
            table.addCell(cell(DATE.format(line.getOccurredAt().atZone(zone)), normal, null));
            table.addCell(cell(nullToDash(line.getDescription()), normal, null));
            table.addCell(cell(line.getType() == OperationType.DEBIT ? money(line.getAmount()) : "", normal, null));
            table.addCell(cell(line.getType() == OperationType.CREDIT ? money(line.getAmount()) : "", normal, null));
        }
        document.add(table);
        document.add(new Paragraph(" "));
        document.add(new Paragraph("Relevé généré le " + DATE.format(s.getGeneratedAt().atZone(zone))
                + " par le traitement Spring Batch monthlyStatementJob. Données fictives de démonstration.", muted));
        document.close();
        return out.toByteArray();
    }

    private static PdfPCell cell(String text, Font font, Color background) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(5);
        cell.setBorderColor(new Color(226, 232, 240));
        if (background != null) cell.setBackgroundColor(background);
        return cell;
    }

    static String money(double amount) {
        NumberFormat format = NumberFormat.getNumberInstance(FR);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return format.format(amount).replace('\u202f', ' ').replace('\u00a0', ' ') + " MAD";
    }

    static String monthLabel(String period) {
        YearMonth month = YearMonth.parse(period);
        String name = month.getMonth().getDisplayName(TextStyle.FULL, FR);
        return "Période : " + Character.toUpperCase(name.charAt(0)) + name.substring(1) + " " + month.getYear();
    }

    private static String nullToDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}
