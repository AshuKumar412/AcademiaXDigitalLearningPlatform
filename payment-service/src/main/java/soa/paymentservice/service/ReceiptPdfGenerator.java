package soa.paymentservice.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import soa.paymentservice.model.Payment;

public final class ReceiptPdfGenerator {

    private static final Color NAVY = new Color(15, 23, 42);
    private static final Color INDIGO = new Color(79, 70, 229);
    private static final Color SLATE_BG = new Color(248, 250, 252);
    private static final Color BORDER = new Color(226, 232, 240);
    private static final Color MUTED = new Color(100, 116, 139);
    private static final Color EMERALD = new Color(5, 150, 105);

    private ReceiptPdfGenerator() {
    }

    public static byte[] buildReceiptPdf(
            Payment payment,
            String receiptNumber,
            String studentId,
            String studentName,
            String courseName) {

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 48, 48, 48, 48);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            // Header Banner
            PdfPTable header = new PdfPTable(2);
            header.setWidthPercentage(100);
            header.setWidths(new float[]{65f, 35f});

            Font brandFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 22, Color.WHITE);
            Font taglineFont = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(199, 210, 254));
            PdfPCell brandCell = new PdfPCell();
            brandCell.setBackgroundColor(NAVY);
            brandCell.setBorder(Rectangle.NO_BORDER);
            brandCell.setPadding(20);
            brandCell.addElement(new Paragraph("AcademiaX", brandFont));
            brandCell.addElement(new Paragraph("Your Future. Your Courses. Your Success.", taglineFont));

            Font titleRightFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.WHITE);
            Font subRightFont = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(203, 213, 225));
            PdfPCell rightCell = new PdfPCell();
            rightCell.setBackgroundColor(NAVY);
            rightCell.setBorder(Rectangle.NO_BORDER);
            rightCell.setPadding(20);
            rightCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            Paragraph rTitle = new Paragraph("OFFICIAL FEE RECEIPT", titleRightFont);
            rTitle.setAlignment(Element.ALIGN_RIGHT);
            Paragraph rNum = new Paragraph(receiptNumber, subRightFont);
            rNum.setAlignment(Element.ALIGN_RIGHT);
            rightCell.addElement(rTitle);
            rightCell.addElement(rNum);

            header.addCell(brandCell);
            header.addCell(rightCell);
            doc.add(header);

            Paragraph spacer = new Paragraph(" ");
            spacer.setSpacingAfter(10);
            doc.add(spacer);

            // Details Table
            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{40f, 60f});

            String formattedDate = payment.getCreatedAt() != null
                    ? payment.getCreatedAt().format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm"))
                    : "N/A";
            String formattedAmount = "INR " + (payment.getAmount() != null ? payment.getAmount().toPlainString() : "0.00");

            addRow(table, "Receipt Number", receiptNumber, false);
            addRow(table, "Payment Status", payment.getPaymentStatus(), true);
            addRow(table, "Student Name", studentName != null && !studentName.isBlank() ? studentName : "Verified Student", false);
            addRow(table, "Student ID", studentId != null && !studentId.isBlank() ? studentId : "N/A", false);
            addRow(table, "Course Name", courseName != null && !courseName.isBlank() ? courseName : "Course Registration", false);
            addRow(table, "Enrollment ID", "#" + payment.getEnrollmentId(), false);
            addRow(table, "Transaction ID", payment.getTransactionId() != null ? payment.getTransactionId() : "N/A", false);
            addRow(table, "Payment Method", payment.getPaymentMethod() != null ? payment.getPaymentMethod() : "CARD", false);
            addRow(table, "Payment Date", formattedDate, false);
            addRow(table, "Amount Paid", formattedAmount, false);

            doc.add(table);

            Paragraph footerNote = new Paragraph(
                    "\nThis is an electronically generated tuition fee receipt issued by AcademiaX Higher Education Platform.\n"
                    + "For verification, reference Transaction ID: "
                    + (payment.getTransactionId() != null ? payment.getTransactionId() : String.valueOf(payment.getId())),
                    FontFactory.getFont(FontFactory.HELVETICA, 9, MUTED));
            footerNote.setSpacingBefore(24);
            doc.add(footerNote);

            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate PDF receipt: " + e.getMessage(), e);
        }
    }

    private static void addRow(PdfPTable table, String label, String value, boolean highlightGreen) {
        Font labelFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, MUTED);
        Font valFont = FontFactory.getFont(
                FontFactory.HELVETICA_BOLD, 10, highlightGreen ? EMERALD : NAVY);

        PdfPCell c1 = new PdfPCell(new Phrase(label, labelFont));
        c1.setBackgroundColor(SLATE_BG);
        c1.setBorderColor(BORDER);
        c1.setPadding(10);

        PdfPCell c2 = new PdfPCell(new Phrase(value != null ? value : "—", valFont));
        c2.setBackgroundColor(Color.WHITE);
        c2.setBorderColor(BORDER);
        c2.setPadding(10);

        table.addCell(c1);
        table.addCell(c2);
    }
}
