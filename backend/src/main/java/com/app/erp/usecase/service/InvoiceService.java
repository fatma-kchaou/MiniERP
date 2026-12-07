package com.app.erp.usecase.service;

import com.app.erp.config.CompanyInfoProperties;
import com.app.erp.domain.Sale;
import com.app.erp.domain.SaleItem;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.itextpdf.layout.properties.HorizontalAlignment;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.time.format.DateTimeFormatter;

@Service
public class InvoiceService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DecimalFormat MONEY3 = new DecimalFormat("0.000");

    private final CompanyInfoProperties companyInfo;

    public InvoiceService(CompanyInfoProperties companyInfo) {
        this.companyInfo = companyInfo;
    }

    public byte[] generateInvoicePdf(Sale sale) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            PdfWriter writer = new PdfWriter(baos);
            PdfDocument pdfDoc = new PdfDocument(writer);
            Document document = new Document(pdfDoc);

            // Header (two-column layout to mirror Angular view)
            Table header = new Table(UnitValue.createPercentArray(new float[]{3, 2}));
            header.setWidth(UnitValue.createPercentValue(100));

            // Company info (left)
            Paragraph companyTitle = new Paragraph(companyInfo.getName() != null ? companyInfo.getName() : "ERP-Lite")
                    .setFontSize(24)
                    .setBold();
            Paragraph companyAddr = new Paragraph(companyInfo.getAddress() != null ? companyInfo.getAddress() : "")
                    .setFontSize(10);
            Paragraph companyLine2 = new Paragraph("MF: " + safe(companyInfo.getNif()) + " | RC: " + safe(companyInfo.getRc()) + " | Capital: " + safe(companyInfo.getCapital()))
                    .setFontSize(9);
            Paragraph companyLine3 = new Paragraph("Tél: " + safe(companyInfo.getPhone()) + " | Email: " + safe(companyInfo.getEmail()))
                    .setFontSize(9);

            Cell leftHeader = new Cell().add(companyTitle).add(companyAddr).add(companyLine2).add(companyLine3).setBorder(null);

            // Invoice details (right)
            Paragraph factureTitle = new Paragraph("Facture")
                    .setFontSize(18)
                    .setBold()
                    .setTextAlignment(TextAlignment.RIGHT);
            Paragraph numPar = new Paragraph("Facture n° : " + (sale.getInvoiceNumber() != null ? sale.getInvoiceNumber() : ("INV-" + sale.getId())))
                    .setFontSize(12)
                    .setTextAlignment(TextAlignment.RIGHT);
            Paragraph datePar = new Paragraph("Date : " + sale.getSaleDate().format(DATE_FORMATTER))
                    .setFontSize(12)
                    .setTextAlignment(TextAlignment.RIGHT);
            Paragraph statusPar = new Paragraph("Statut : " + safe(sale.getStatus()))
                    .setFontSize(12)
                    .setTextAlignment(TextAlignment.RIGHT);

            Cell rightHeader = new Cell().add(factureTitle).add(numPar).add(datePar).add(statusPar).setBorder(null);
            header.addCell(leftHeader);
            header.addCell(rightHeader);
            document.add(header);

            // Client block below header (if exists)
            if (sale.getClient() != null) {
                Paragraph clientBlock = new Paragraph("Facturé à :\n" + safe(sale.getClient().getName())
                        + (sale.getClient().getEmail() != null ? "\n" + sale.getClient().getEmail() : "")
                        + (sale.getClient().getFiscalNumber() != null ? "\nMF Client: " + sale.getClient().getFiscalNumber() : ""))
                        .setFontSize(11);
                document.add(new Paragraph("\n"));
                document.add(clientBlock);
            }

            // Divider line
            document.add(new Paragraph(" ").setBorderBottom(new com.itextpdf.layout.borders.SolidBorder(new DeviceRgb(220, 220, 220), 1)));

            // Items Table
            document.add(new Paragraph("\n"));
            Table table = new Table(UnitValue.createPercentArray(new float[]{4, 1, 2, 1.5f, 1.5f, 2}));
            table.setWidth(UnitValue.createPercentValue(100));

            // Table Headers with light background
            DeviceRgb headerBg = new DeviceRgb(248, 249, 250); // #f8f9fa
            table.addHeaderCell(styledHeaderCell("Désignation", headerBg));
            table.addHeaderCell(styledHeaderCell("Qté", headerBg));
            table.addHeaderCell(styledHeaderCell("PU HT", headerBg));
            table.addHeaderCell(styledHeaderCell("TVA %", headerBg));
            table.addHeaderCell(styledHeaderCell("Montant TVA", headerBg));
            table.addHeaderCell(styledHeaderCell("Total TTC", headerBg));

            // Table Rows
            for (SaleItem item : sale.getItems()) {
                table.addCell(new Cell().add(new Paragraph(item.getProduct().getName())).setBorderBottom(new com.itextpdf.layout.borders.SolidBorder(new DeviceRgb(238, 238, 238), 1)));
                table.addCell(new Cell().add(new Paragraph(String.valueOf(item.getQuantity()))).setTextAlignment(TextAlignment.CENTER).setBorderBottom(new com.itextpdf.layout.borders.SolidBorder(new DeviceRgb(238, 238, 238), 1)));
                table.addCell(new Cell().add(new Paragraph(MONEY3.format(item.getUnitPrice()) + " TND")).setTextAlignment(TextAlignment.RIGHT).setBorderBottom(new com.itextpdf.layout.borders.SolidBorder(new DeviceRgb(238, 238, 238), 1)));
                table.addCell(new Cell().add(new Paragraph(item.getVatRate() != null ? MONEY3.format(item.getVatRate().multiply(new BigDecimal("100"))) + "%" : "0%"))).setTextAlignment(TextAlignment.RIGHT).setBorderBottom(new com.itextpdf.layout.borders.SolidBorder(new DeviceRgb(238, 238, 238), 1));
                table.addCell(new Cell().add(new Paragraph(item.getVatAmount() != null ? MONEY3.format(item.getVatAmount()) + " TND" : "0.000 TND")).setTextAlignment(TextAlignment.RIGHT).setBorderBottom(new com.itextpdf.layout.borders.SolidBorder(new DeviceRgb(238, 238, 238), 1)));
                table.addCell(new Cell().add(new Paragraph(item.getTotalTtc() != null ? MONEY3.format(item.getTotalTtc()) + " TND" : MONEY3.format(item.getSubTotal()) + " TND")).setTextAlignment(TextAlignment.RIGHT).setBorderBottom(new com.itextpdf.layout.borders.SolidBorder(new DeviceRgb(238, 238, 238), 1)));
            }

            document.add(table);

            // Totals section
            document.add(new Paragraph("\n"));
            Table totals = new Table(UnitValue.createPercentArray(new float[]{4, 2}));
            totals.setWidth(UnitValue.createPercentValue(60));
            totals.setHorizontalAlignment(HorizontalAlignment.RIGHT);

            // Left column: labels (left aligned), Right column: values (right aligned, with currency suffix)
            totals.addCell(new Cell().add(new Paragraph("Sous-total HT").setBold()).setTextAlignment(TextAlignment.LEFT));
            totals.addCell(new Cell().add(new Paragraph(MONEY3.format(nonNull(sale.getTotalHt())) + " TND")).setTextAlignment(TextAlignment.RIGHT));

            totals.addCell(new Cell().add(new Paragraph("Total TVA").setBold()).setTextAlignment(TextAlignment.LEFT));
            totals.addCell(new Cell().add(new Paragraph(MONEY3.format(nonNull(sale.getTotalTva())) + " TND")).setTextAlignment(TextAlignment.RIGHT));

            totals.addCell(new Cell().add(new Paragraph("Timbre fiscal").setBold()).setTextAlignment(TextAlignment.LEFT));
            totals.addCell(new Cell().add(new Paragraph(MONEY3.format(nonNull(sale.getStampDuty())) + " TND")).setTextAlignment(TextAlignment.RIGHT));

            if (nonNull(sale.getDiscountTotal()).compareTo(BigDecimal.ZERO) > 0) {
                totals.addCell(new Cell().add(new Paragraph("Remise").setBold()).setTextAlignment(TextAlignment.LEFT));
                totals.addCell(new Cell().add(new Paragraph(MONEY3.format(nonNull(sale.getDiscountTotal())) + " TND")).setTextAlignment(TextAlignment.RIGHT));
            }

            totals.addCell(new Cell().add(new Paragraph("TOTAL TTC").setBold()).setTextAlignment(TextAlignment.LEFT));
            totals.addCell(new Cell().add(new Paragraph(MONEY3.format(nonNull(sale.getTotalTtc())) + " TND")).setTextAlignment(TextAlignment.RIGHT).setBold());

            document.add(totals);

            document.add(new Paragraph("\nArrêtée la présente facture à la somme de indiqué ")
                    .setFontSize(10));

            // Footer
            document.add(new Paragraph("\n\n"));
            document.add(new Paragraph("Merci pour votre confiance !")
                    .setFontSize(10)
                    .setTextAlignment(TextAlignment.CENTER)
                    .setItalic());

            document.close();
            return baos.toByteArray();

        } catch (Exception e) {
            throw new RuntimeException("Failed to generate PDF invoice", e);
        }
    }

    private BigDecimal nonNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    // Helper for styled header cells
    private Cell styledHeaderCell(String text, DeviceRgb bg) {
        return new Cell().add(new Paragraph(text).setBold()).setBackgroundColor(bg).setBorderBottom(new com.itextpdf.layout.borders.SolidBorder(new DeviceRgb(220, 220, 220), 1));
    }

    private String safe(Object o) {
        return o == null ? "" : o.toString();
    }
}
