package com.aikg.service.parser;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.ss.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import com.aikg.model.node.KnowledgeNode;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.parser.OpenAPIV3Parser;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses uploaded documents (PDF, Word, Excel) into plain text.
 * Returns structured data with page numbers for source evidence tracking.
 * Supports converting Strict OOXML files in-memory to standard OOXML for Apache POI compatibility.
 */
@Service
public class DocumentParserService {

    private static final Logger log = LoggerFactory.getLogger(DocumentParserService.class);

    /**
     * Parse a document and return a list of page texts.
     * Each entry in the list corresponds to one page (or logical section).
     */
    public List<PageText> parse(File file, String originalFilename) throws IOException {
        if (originalFilename == null) {
            throw new IllegalArgumentException("File has no name");
        }

        String ext = originalFilename.substring(originalFilename.lastIndexOf('.') + 1).toLowerCase();
        return switch (ext) {
            case "pdf" -> parsePdf(new FileInputStream(file));
            case "docx" -> parseWord(new FileInputStream(file));
            case "xlsx", "xls" -> parseExcel(new FileInputStream(file));
            case "txt", "md" -> parseText(new FileInputStream(file));
            default -> throw new IllegalArgumentException("Unsupported file type: " + ext);
        };
    }

    /** Parse PDF — extracts text page by page */
    private List<PageText> parsePdf(InputStream inputStream) throws IOException {
        List<PageText> pages = new ArrayList<>();
        try (PDDocument document = Loader.loadPDF(inputStream.readAllBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            int totalPages = document.getNumberOfPages();
            for (int i = 1; i <= totalPages; i++) {
                stripper.setStartPage(i);
                stripper.setEndPage(i);
                String text = stripper.getText(document).trim();
                if (!text.isEmpty()) {
                    pages.add(new PageText(i, text));
                }
            }
        }
        log.info("Parsed PDF: {} pages extracted", pages.size());
        return pages;
    }

    /** Parse Word (.docx) — extracts paragraphs grouped as pages */
    private List<PageText> parseWord(InputStream inputStream) throws IOException {
        byte[] bytes = inputStream.readAllBytes();
        try {
            return parseWordFromStream(new ByteArrayInputStream(bytes));
        } catch (Exception e) {
            if (isStrictOoxmlException(e)) {
                log.info("Detected Strict OOXML file. Converting namespaces in memory...");
                byte[] convertedBytes = convertStrictToTransitionalOoxml(bytes);
                return parseWordFromStream(new ByteArrayInputStream(convertedBytes));
            }
            throw new IOException("Failed to parse Word document: " + e.getMessage(), e);
        }
    }

    private List<PageText> parseWordFromStream(InputStream inputStream) throws IOException {
        List<PageText> pages = new ArrayList<>();
        try (XWPFDocument document = new XWPFDocument(inputStream)) {
            StringBuilder currentPage = new StringBuilder();
            int pageNum = 1;
            int paraCount = 0;

            for (XWPFParagraph paragraph : document.getParagraphs()) {
                String text = paragraph.getText().trim();
                if (!text.isEmpty()) {
                    currentPage.append(text).append("\n");
                    paraCount++;

                    // Group ~30 paragraphs as one "page" for chunking
                    if (paraCount >= 30) {
                        pages.add(new PageText(pageNum++, currentPage.toString().trim()));
                        currentPage = new StringBuilder();
                        paraCount = 0;
                    }
                }
            }
            // Remaining text
            if (!currentPage.isEmpty()) {
                pages.add(new PageText(pageNum, currentPage.toString().trim()));
            }
        }
        log.info("Parsed Word: {} sections extracted", pages.size());
        return pages;
    }

    /** Parse Excel (.xlsx) — each sheet becomes a "page" */
    private List<PageText> parseExcel(InputStream inputStream) throws IOException {
        byte[] bytes = inputStream.readAllBytes();
        try {
            return parseExcelFromStream(new ByteArrayInputStream(bytes));
        } catch (Exception e) {
            if (isStrictOoxmlException(e)) {
                log.info("Detected Strict OOXML file. Converting namespaces in memory...");
                byte[] convertedBytes = convertStrictToTransitionalOoxml(bytes);
                return parseExcelFromStream(new ByteArrayInputStream(convertedBytes));
            }
            throw new IOException("Failed to parse Excel document: " + e.getMessage(), e);
        }
    }

    private List<PageText> parseExcelFromStream(InputStream inputStream) throws IOException {
        List<PageText> pages = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(inputStream)) {
            DataFormatter formatter = new DataFormatter();
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                StringBuilder sb = new StringBuilder();
                sb.append("Sheet: ").append(sheet.getSheetName()).append("\n\n");

                for (Row row : sheet) {
                    StringBuilder rowText = new StringBuilder();
                    for (Cell cell : row) {
                        String value = getCellValueAsString(cell, formatter);
                        if (!value.isEmpty()) {
                            if (!rowText.isEmpty()) rowText.append(" | ");
                            rowText.append(value);
                        }
                    }
                    if (!rowText.isEmpty()) {
                        sb.append(rowText).append("\n");
                    }
                }

                String text = sb.toString().trim();
                if (!text.isEmpty()) {
                    pages.add(new PageText(i + 1, text));
                }
            }
        }
        log.info("Parsed Excel: {} sheets extracted", pages.size());
        return pages;
    }

    private String getCellValueAsString(Cell cell, DataFormatter formatter) {
        if (cell == null) return "";
        try {
            return formatter.formatCellValue(cell).trim();
        } catch (Exception e) {
            try {
                return cell.getStringCellValue().trim();
            } catch (Exception ex) {
                return cell.toString().trim();
            }
        }
    }

    /** Parse plain text / markdown */
    private List<PageText> parseText(InputStream inputStream) throws IOException {
        String text = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        return List.of(new PageText(1, text.trim()));
    }

    private boolean isStrictOoxmlException(Throwable e) {
        while (e != null) {
            if (e.getMessage() != null && (e.getMessage().contains("Strict OOXML") 
                    || e.getMessage().contains("ST_CellType")
                    || e.getMessage().contains("Cannot get a NUMERIC"))) {
                return true;
            }
            e = e.getCause();
        }
        return false;
    }

    /**
     * Converts Strict OOXML XML namespaces (http://purl.oclc.org/ooxml/) to Transitional OOXML
     * (http://schemas.openxmlformats.org/) in-memory to allow Apache POI to parse Strict Word/Excel files.
     * Also converts Strict Excel Date cell type (t="d") to standard string cell type (t="str").
     */
    private byte[] convertStrictToTransitionalOoxml(byte[] inputBytes) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(inputBytes));
             ZipOutputStream zos = new ZipOutputStream(baos)) {

            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                ZipEntry newEntry = new ZipEntry(entry.getName());
                zos.putNextEntry(newEntry);

                byte[] entryBytes = zis.readAllBytes();
                if (entry.getName().endsWith(".xml") || entry.getName().endsWith(".rels")) {
                    String content = new String(entryBytes, StandardCharsets.UTF_8);
                    content = content.replace("http://purl.oclc.org/ooxml/officeDocument/relationships",
                                              "http://schemas.openxmlformats.org/officeDocument/2006/relationships")
                             .replace("http://purl.oclc.org/ooxml/wordprocessingml/",
                                      "http://schemas.openxmlformats.org/wordprocessingml/2006/")
                             .replace("http://purl.oclc.org/ooxml/spreadsheetml/",
                                      "http://schemas.openxmlformats.org/spreadsheetml/2006/")
                             .replace("http://purl.oclc.org/ooxml/drawingml/",
                                      "http://schemas.openxmlformats.org/drawingml/2006/")
                             .replace("http://purl.oclc.org/ooxml/officeDocument/",
                                      "http://schemas.openxmlformats.org/officeDocument/2006/")
                             .replace(" t=\"d\"", " t=\"str\"")
                             .replace(" t='d'", " t='str'");
                    zos.write(content.getBytes(StandardCharsets.UTF_8));
                } else {
                    zos.write(entryBytes);
                }
                zos.closeEntry();
            }
            zos.finish();
        }
        return baos.toByteArray();
    }

    /**
     * Extracts structured API nodes directly from an OpenAPI specification file.
     */
    public List<KnowledgeNode> extractOpenApiNodes(File file, String projectId, String documentId) {
        List<KnowledgeNode> nodes = new ArrayList<>();
        try {
            OpenAPI openAPI = new OpenAPIV3Parser().read(file.getAbsolutePath());
            if (openAPI != null && openAPI.getPaths() != null) {
                for (Map.Entry<String, PathItem> entry : openAPI.getPaths().entrySet()) {
                    String path = entry.getKey();
                    PathItem pathItem = entry.getValue();

                    Map<String, Operation> operations = new HashMap<>();
                    if (pathItem.getGet() != null) operations.put("GET", pathItem.getGet());
                    if (pathItem.getPost() != null) operations.put("POST", pathItem.getPost());
                    if (pathItem.getPut() != null) operations.put("PUT", pathItem.getPut());
                    if (pathItem.getDelete() != null) operations.put("DELETE", pathItem.getDelete());

                    for (Map.Entry<String, Operation> opEntry : operations.entrySet()) {
                        String method = opEntry.getKey();
                        Operation operation = opEntry.getValue();

                        KnowledgeNode node = new KnowledgeNode();
                        node.setBusinessId(method + " " + path);
                        node.setName(operation.getSummary() != null ? operation.getSummary() : node.getBusinessId());
                        node.setDescription(operation.getDescription());
                        node.setType("API");
                        node.setProjectId(projectId);
                        node.setConfidence(1.0);
                        node.setStatus("FACT");
                        nodes.add(node);
                    }
                }
            }
        } catch (Exception e) {
            log.error("Failed to parse OpenAPI file: {}", e.getMessage());
        }
        return nodes;
    }

    /**
     * Extracts DATABASE_TABLE nodes directly from a SQL DDL script.
     */
    public List<KnowledgeNode> extractSqlNodes(File file, String projectId, String documentId) {
        List<KnowledgeNode> nodes = new ArrayList<>();
        try {
            String sqlContent = new String(new FileInputStream(file).readAllBytes(), StandardCharsets.UTF_8);
            
            // Basic regex to find "CREATE TABLE [IF NOT EXISTS] table_name"
            Pattern pattern = Pattern.compile("CREATE\\s+TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?([\\w\\.\\`\\[\\]]+)", Pattern.CASE_INSENSITIVE);
            Matcher matcher = pattern.matcher(sqlContent);
            
            while (matcher.find()) {
                String tableName = matcher.group(1).replace("`", "").replace("[", "").replace("]", "");
                KnowledgeNode node = new KnowledgeNode();
                node.setBusinessId(tableName.toUpperCase());
                node.setName(tableName);
                node.setDescription("Database table extracted from SQL DDL.");
                node.setType("DATABASE_TABLE");
                node.setProjectId(projectId);
                node.setConfidence(1.0);
                node.setStatus("FACT");
                nodes.add(node);
            }
        } catch (Exception e) {
            log.error("Failed to parse SQL file: {}", e.getMessage());
        }
        return nodes;
    }

    /**
     * Represents extracted text from one page/section of a document.
     */
    public record PageText(int pageNumber, String text) {}
}

