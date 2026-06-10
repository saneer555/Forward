package com.forwardos.worker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.domain.Template;
import com.forwardos.domain.Tenant;
import com.forwardos.domain.enums.ProcessingStep;
import com.forwardos.domain.enums.TenantTier;
import com.forwardos.orchestrator.DocumentStateService;
import com.forwardos.repository.TemplateRepository;
import com.forwardos.repository.TenantRepository;
import com.forwardos.storage.B2StorageService;
import com.forwardos.upload.FileStorageService;
import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfPage;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.kernel.pdf.canvas.PdfCanvas;
import com.itextpdf.kernel.pdf.extgstate.PdfExtGState;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.TextAlignment;
import net.sf.jasperreports.engine.*;
import net.sf.jasperreports.engine.JREmptyDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Real PDF generation worker — renders JasperReports templates or falls back to iText7 simple layout.
 * Applies watermark for STARTER tier tenants. Uploads result to Backblaze B2.
 */
@Component
public class RealGenerationWorker {

    private static final Logger log = LoggerFactory.getLogger(RealGenerationWorker.class);

    private final DocumentStateService stateService;
    private final TemplateRepository templateRepository;
    private final TenantRepository tenantRepository;
    private final B2StorageService b2StorageService;
    private final FileStorageService fileStorageService;
    private final ObjectMapper objectMapper;

    public RealGenerationWorker(DocumentStateService stateService,
                                  TemplateRepository templateRepository,
                                  TenantRepository tenantRepository,
                                  B2StorageService b2StorageService,
                                  FileStorageService fileStorageService,
                                  ObjectMapper objectMapper) {
        this.stateService = stateService;
        this.templateRepository = templateRepository;
        this.tenantRepository = tenantRepository;
        this.b2StorageService = b2StorageService;
        this.fileStorageService = fileStorageService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = "forwardos.document-generation")
    public void processGeneration(String stateIdStr) {
        Long stateId = Long.parseLong(stateIdStr);
        long startMs = System.currentTimeMillis();
        log.info("[GENERATION] Processing state={}", stateId);

        try {
            DocumentProcessingState state = stateService.findById(stateId)
                    .orElseThrow(() -> new IllegalArgumentException("State not found: " + stateId));

            Tenant tenant = tenantRepository.findById(state.getTenantId())
                    .orElseThrow(() -> new IllegalStateException("Tenant not found: " + state.getTenantId()));
            TenantTier tier = tenant.getTier();

            JsonNode extractedNode = objectMapper.readTree(state.getExtractedData());
            String templateId = extractedNode.path("_matched_template_id").asText("");
            String docType = extractedNode.path("_doc_type").asText("BILL_OF_LADING");

            byte[] pdfBytes = generatePdf(templateId, docType, extractedNode, state.getDocumentId());

            // Apply watermark for STARTER tier
            if (tier == TenantTier.STARTER) {
                pdfBytes = applyWatermark(pdfBytes, "ForwardOS — Starter Plan");
                log.info("[GENERATION] state={} watermark applied (STARTER tier)", stateId);
            }

            // Upload to B2 or local filesystem
            String generatedUrl = uploadGeneratedPdf(pdfBytes, state.getTenantId(), state.getDocumentId());

            // Advance to COMPLETED and store generated URL
            DocumentProcessingState completed = stateService.advanceStep(stateId, ProcessingStep.COMPLETED, null, null);
            completed.setGeneratedFileUrl(generatedUrl);

            long durationMs = System.currentTimeMillis() - startMs;
            log.info("[GENERATION] state={} COMPLETED in {}ms url={}", stateId, durationMs, generatedUrl);

        } catch (Exception e) {
            log.error("[GENERATION] state={} failed: {}", stateId, e.getMessage(), e);
            stateService.failStep(stateId, "Document generation failed: " + e.getMessage());
        }
    }

    private byte[] generatePdf(String templateId, String docType, JsonNode data, UUID documentId) throws Exception {
        // Try to load JRXML from database
        if (!templateId.isBlank() && !templateId.equals("BUILTIN_DEFAULT") && !templateId.startsWith("DEFAULT_")) {
            try {
                UUID tId = UUID.fromString(templateId);
                Optional<Template> tmpl = templateRepository.findById(tId);
                if (tmpl.isPresent()) {
                    String jrxml = tmpl.get().getJasperTemplate();
                    if (jrxml.startsWith("<?xml") || jrxml.startsWith("<jasperReport")) {
                        return renderJrxml(jrxml, data);
                    }
                }
            } catch (Exception e) {
                log.warn("[GENERATION] Failed to load template {}: {}", templateId, e.getMessage());
            }
        }

        // Fallback: generate a simple PDF using iText7
        return generateSimplePdf(docType, data, documentId);
    }

    private byte[] renderJrxml(String jrxml, JsonNode data) throws Exception {
        JasperReport report = JasperCompileManager.compileReport(
                new ByteArrayInputStream(jrxml.getBytes()));

        Map<String, Object> params = new HashMap<>();
        data.fields().forEachRemaining(e -> params.put(e.getKey(), e.getValue().asText(null)));

        JasperPrint print = JasperFillManager.fillReport(report, params, new JREmptyDataSource());
        return JasperExportManager.exportReportToPdf(print);
    }

    private byte[] generateSimplePdf(String docType, JsonNode data, UUID documentId) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfWriter writer = new PdfWriter(out);
        PdfDocument pdfDoc = new PdfDocument(writer);
        Document document = new Document(pdfDoc);

        document.add(new Paragraph("ForwardOS — " + docType.replace("_", " "))
                .setFontSize(18)
                .setBold()
                .setTextAlignment(TextAlignment.CENTER));
        document.add(new Paragraph("Document ID: " + documentId)
                .setFontSize(10)
                .setTextAlignment(TextAlignment.CENTER));
        document.add(new Paragraph(" "));

        Table table = new Table(new float[]{200f, 300f});
        addRow(table, "Shipper",            data.path("shipper").asText("-"));
        addRow(table, "Consignee",          data.path("consignee").asText("-"));
        addRow(table, "Notify Party",       data.path("notify_party").asText("-"));
        addRow(table, "Vessel",             data.path("vessel").asText("-"));
        addRow(table, "Voyage",             data.path("voyage").asText("-"));
        addRow(table, "Port of Loading",    data.path("port_of_loading").asText("-"));
        addRow(table, "Port of Discharge",  data.path("port_of_discharge").asText("-"));
        addRow(table, "B/L Number",         data.path("bill_of_lading_no").asText("-"));
        addRow(table, "Container No.",      data.path("container_no").asText("-"));
        addRow(table, "Description",        data.path("description").asText("-"));
        addRow(table, "Gross Weight (kg)",  data.path("gross_weight_kg").asText("-"));
        addRow(table, "Measurement (CBM)",  data.path("measurement_cbm").asText("-"));
        addRow(table, "HS Code",            data.path("hs_code").asText("-"));
        addRow(table, "Invoice No.",        data.path("invoice_no").asText("-"));
        addRow(table, "Invoice Date",       data.path("invoice_date").asText("-"));
        addRow(table, "Total Value",
                data.path("total_value").asText("-") + " " + data.path("currency").asText(""));
        document.add(table);

        document.close();
        return out.toByteArray();
    }

    private void addRow(Table table, String label, String value) {
        table.addCell(new Cell().add(new Paragraph(label).setBold().setFontSize(9)));
        table.addCell(new Cell().add(new Paragraph(value != null ? value : "-").setFontSize(9)));
    }

    private byte[] applyWatermark(byte[] pdfBytes, String watermarkText) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            PdfDocument pdfDoc = new PdfDocument(
                    new PdfReader(new ByteArrayInputStream(pdfBytes)),
                    new PdfWriter(out));
            int pages = pdfDoc.getNumberOfPages();
            for (int i = 1; i <= pages; i++) {
                PdfPage page = pdfDoc.getPage(i);
                PdfCanvas canvas = new PdfCanvas(page.newContentStreamBefore(), page.getResources(), pdfDoc);
                PdfExtGState gs = new PdfExtGState();
                gs.setFillOpacity(0.15f);
                canvas.saveState()
                        .setExtGState(gs)
                        .beginText()
                        .setFontAndSize(PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD), 48)
                        .setColor(ColorConstants.GRAY, true)
                        .moveText(100, 400)
                        .showText(watermarkText)
                        .endText()
                        .restoreState();
            }
            pdfDoc.close();
            return out.toByteArray();
        } catch (Exception e) {
            log.warn("[GENERATION] Watermark failed, returning original PDF: {}", e.getMessage());
            return pdfBytes;
        }
    }

    private String uploadGeneratedPdf(byte[] pdfBytes, UUID tenantId, UUID documentId) {
        if (b2StorageService.isB2Enabled()) {
            String key = B2StorageService.generatedKey(tenantId, documentId);
            return b2StorageService.upload(key, pdfBytes, "application/pdf");
        } else {
            // Local fallback
            try {
                Path dir = Path.of(System.getProperty("java.io.tmpdir"), "forwardos", "generated", tenantId.toString());
                Files.createDirectories(dir);
                Path file = dir.resolve(documentId + "_" + System.currentTimeMillis() + ".pdf");
                Files.write(file, pdfBytes);
                log.info("[GENERATION] Saved PDF locally: {}", file);
                return file.toString();
            } catch (Exception e) {
                throw new RuntimeException("Failed to save generated PDF locally", e);
            }
        }
    }
}
