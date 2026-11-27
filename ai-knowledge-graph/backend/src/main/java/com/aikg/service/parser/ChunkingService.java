package com.aikg.service.parser;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Chunks document text for RAG embedding and LLM processing.
 * Uses configurable chunk size and overlap.
 */
@Service
public class ChunkingService {

    @Value("${aikg.extraction.chunk-size:2000}")
    private int chunkSize;

    @Value("${aikg.extraction.chunk-overlap:200}")
    private int chunkOverlap;

    /**
     * Split text into overlapping chunks for processing.
     */
    public List<TextChunk> chunk(String text, String documentName, int pageNumber) {
        List<TextChunk> chunks = new ArrayList<>();

        if (text == null || text.isBlank()) {
            return chunks;
        }

        // If text is smaller than chunk size, return as single chunk
        if (text.length() <= chunkSize) {
            chunks.add(new TextChunk(0, text, documentName, pageNumber));
            return chunks;
        }

        int start = 0;
        int chunkIndex = 0;
        while (start < text.length()) {
            int end = Math.min(start + chunkSize, text.length());

            // Try to break at a sentence boundary (supports English '.', Japanese '。', newlines)
            if (end < text.length()) {
                int lastPeriod = text.lastIndexOf('.', end);
                int lastJpPeriod = text.lastIndexOf('。', end);
                int lastNewline = text.lastIndexOf('\n', end);
                int breakPoint = Math.max(Math.max(lastPeriod, lastJpPeriod), lastNewline);
                if (breakPoint > start + chunkSize / 2) {
                    end = breakPoint + 1;
                }
            }

            String chunk = text.substring(start, end).trim();
            if (!chunk.isEmpty()) {
                chunks.add(new TextChunk(chunkIndex++, chunk, documentName, pageNumber));
            }

            if (end >= text.length()) {
                break;
            }

            // Next chunk starts with overlap, but ensure we always move forward
            int nextStart = end - chunkOverlap;
            start = Math.max(start + 1, nextStart);
        }

        return chunks;
    }

    /**
     * Chunk multiple pages into a flat list of text chunks.
     * Maintains a global chunk index across all pages.
     */
    public List<TextChunk> chunkPages(List<DocumentParserService.PageText> pages, String documentName) {
        List<TextChunk> allChunks = new ArrayList<>();
        int globalIndex = 0;
        for (DocumentParserService.PageText page : pages) {
            List<TextChunk> pageChunks = chunk(page.text(), documentName, page.pageNumber());
            for (TextChunk c : pageChunks) {
                // Re-create with global index
                allChunks.add(new TextChunk(globalIndex++, c.text(), c.documentName(), c.pageNumber()));
            }
        }
        return allChunks;
    }

    /**
     * Represents a chunk of text with its source location.
     */
    public record TextChunk(
            int index,
            String text,
            String documentName,
            int pageNumber
    ) {}
}
