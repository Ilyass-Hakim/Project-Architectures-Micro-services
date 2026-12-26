package org.emsi.Statement_Service.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

import org.emsi.Statement_Service.clients.CustomerRestClient;
import org.emsi.Statement_Service.dto.StatementDTO;
import org.emsi.Statement_Service.dto.StatementLineDTO;
import org.emsi.Statement_Service.model.Customer;
import org.springframework.stereotype.Service;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

@Service
public class StatementPdfService {

    private static final Locale FRENCH = Locale.FRANCE;
    private static final Color INK = new Color(0x13, 0x1f, 0x40);
    private static final Color BRAND = new Color(0x31, 0x57, 0xe5);
    private static final Color MUTED = new Color(0x69, 0x76, 0x8f);
    private static final Color SOFT = new Color(0xef, 0xf4, 0xff);
    private static final Color HEAD = new Color(0xf4, 0xf6, 0xfc);
    private static final Color RULE = new Color(0xe6, 0xea, 0xf3);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter ISSUED = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    private final CustomerRestClient customers;

    public StatementPdfService(CustomerRestClient customers) {
        this.customers = customers;
    }

    public byte[] render(StatementDTO statement) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 42, 42, 40, 40);
        try {
            PdfWriter.getInstance(document, out);
            document.addTitle("Relevé de compte " + statement.period());
            document.addAuthor("E-Bank");
            document.open();
            document.add(header(statement));
            document.add(parties(statement));
            document.add(summary(statement));
            document.add(lines(statement));
            Paragraph footer = new Paragraph("%d opération%s sur la période. Montants exprimés en %s.".formatted(
                    statement.operationsCount(), statement.operationsCount() > 1 ? "s" : "", statement.currency()),
                    font(8, Font.NORMAL, MUTED));
            footer.setSpacingBefore(14);
            document.add(footer);
        } catch (Exception e) {
            throw new IllegalStateException("Statement " + statement.id() + " could not be rendered", e);
        } finally {
            if (document.isOpen()) document.close();
        }
        return out.toByteArray();
    }

    private PdfPTable header(StatementDTO statement) {
        PdfPTable table = table(new float[] {1, 1});
        Phrase brand = new Phrase();
        brand.add(new Chunk("E-Bank\n", font(20, Font.BOLD, BRAND)));
        brand.add(new Chunk("Relevé de compte", font(9, Font.NORMAL, MUTED)));
        Phrase period = new Phrase();
        period.add(new Chunk(monthLabel(statement.period()) + "\n", font(15, Font.BOLD, INK)));
        period.add(new Chunk("Édité le " + statement.generatedAt().format(ISSUED), font(8, Font.NORMAL, MUTED)));
        for (PdfPCell cell : new PdfPCell[] {cell(brand, Element.ALIGN_LEFT), cell(period, Element.ALIGN_RIGHT)}) {
            cell.setPaddingBottom(14);
            cell.setBorder(Rectangle.BOTTOM);
            cell.setBorderColorBottom(INK);
            cell.setBorderWidthBottom(1.5f);
            table.addCell(cell);
        }
        return table;
    }

    private PdfPTable parties(StatementDTO statement) {
        PdfPTable table = table(new float[] {1.3f, 2.2f, 0.6f});
        table.setSpacingBefore(14);
        Customer holder = holder(statement.customerId());
        table.addCell(cell(labelled("Titulaire", holder.name(), holder.email()), Element.ALIGN_LEFT));
        table.addCell(cell(labelled("Compte", "N° " + statement.accountId(), null), Element.ALIGN_LEFT));
        table.addCell(cell(labelled("Devise", statement.currency(), null), Element.ALIGN_LEFT));
        return table;
    }

    private PdfPTable summary(StatementDTO statement) {
        PdfPTable table = table(new float[] {1, 1, 1, 1});
        table.setSpacingBefore(16);
        String[] labels = {"Solde d'ouverture", "Total des crédits", "Total des débits", "Solde de clôture"};
        double[] values = {statement.openingBalance(), statement.totalCredit(), statement.totalDebit(), statement.closingBalance()};
        for (int i = 0; i < labels.length; i++) {
            PdfPCell cell = cell(labelled(labels[i], money(values[i]), null), Element.ALIGN_LEFT);
            cell.setBackgroundColor(SOFT);
            cell.setPadding(10);
            table.addCell(cell);
        }
        return table;
    }

    private PdfPTable lines(StatementDTO statement) {
        PdfPTable table = table(new float[] {1.2f, 3.4f, 1.4f, 1.4f, 1.6f});
        table.setSpacingBefore(18);
        table.setHeaderRows(1);
        String[] headings = {"Date", "Libellé", "Débit", "Crédit", "Solde"};
        for (int i = 0; i < headings.length; i++) {
            PdfPCell cell = cell(new Phrase(headings[i], font(8, Font.BOLD, MUTED)), i >= 2 ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            cell.setBackgroundColor(HEAD);
            table.addCell(cell);
        }
        balanceRow(table, "Solde d'ouverture", statement.openingBalance());
        for (StatementLineDTO line : statement.lines()) {
            boolean debit = "DEBIT".equals(line.type());
            row(table, line.operationDate().format(DAY), label(line),
                    debit ? money(line.amount()) : "", debit ? "" : money(line.amount()), money(line.balanceAfter()));
        }
        balanceRow(table, "Solde de clôture", statement.closingBalance());
        return table;
    }

    private void row(PdfPTable table, String... values) {
        for (int i = 0; i < values.length; i++) {
            PdfPCell cell = cell(new Phrase(values[i], font(9, Font.NORMAL, INK)), i >= 2 ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            cell.setBorder(Rectangle.BOTTOM);
            cell.setBorderColorBottom(RULE);
            table.addCell(cell);
        }
    }

    private void balanceRow(PdfPTable table, String label, double amount) {
        PdfPCell title = cell(new Phrase(label, font(9, Font.BOLD, INK)), Element.ALIGN_LEFT);
        title.setColspan(4);
        title.setBackgroundColor(HEAD);
        PdfPCell value = cell(new Phrase(money(amount), font(9, Font.BOLD, INK)), Element.ALIGN_RIGHT);
        value.setBackgroundColor(HEAD);
        table.addCell(title);
        table.addCell(value);
    }

    private Customer holder(Long customerId) {
        try {
            Customer customer = customers.findCustomerById(customerId);
            if (customer != null) return customer;
        } catch (RuntimeException ignored) {
        }
        return new Customer(customerId, "Client n° " + customerId, null);
    }

    private static Phrase labelled(String label, String value, String detail) {
        Phrase phrase = new Phrase();
        phrase.add(new Chunk(label + "\n", font(8, Font.NORMAL, MUTED)));
        phrase.add(new Chunk(value, font(10, Font.BOLD, INK)));
        if (detail != null) phrase.add(new Chunk("\n" + detail, font(8, Font.NORMAL, MUTED)));
        return phrase;
    }

    private static String label(StatementLineDTO line) {
        if (line.description() != null && !line.description().isBlank()) return line.description();
        return "DEBIT".equals(line.type()) ? "Opération au débit" : "Opération au crédit";
    }

    private static PdfPTable table(float[] widths) {
        PdfPTable table = new PdfPTable(widths);
        table.setWidthPercentage(100);
        return table;
    }

    private static PdfPCell cell(Phrase phrase, int alignment) {
        PdfPCell cell = new PdfPCell(phrase);
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setHorizontalAlignment(alignment);
        cell.setPadding(6);
        return cell;
    }

    private static Font font(float size, int style, Color color) {
        return new Font(Font.HELVETICA, size, style, color);
    }

    static String money(double amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(FRENCH);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        symbols.setMinusSign('-');
        return new DecimalFormat("#,##0.00", symbols).format(amount);
    }

    static String monthLabel(String period) {
        YearMonth month = YearMonth.parse(period);
        String name = month.getMonth().getDisplayName(TextStyle.FULL, FRENCH);
        return Character.toUpperCase(name.charAt(0)) + name.substring(1) + " " + month.getYear();
    }
}
