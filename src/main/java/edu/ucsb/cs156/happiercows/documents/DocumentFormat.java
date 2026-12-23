package edu.ucsb.cs156.happiercows.documents;

import java.io.IOException;
import java.util.List;

/** The formats that a document can be downloaded in (see issue #511). */
public enum DocumentFormat {
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", WordDocument::write),
    PDF("pdf", "application/pdf", PdfDocument::write),
    MARKDOWN("md", "text/markdown;charset=UTF-8", MarkdownDocument::write);

    private interface Writer {
        byte[] write(List<DocumentBlock> blocks) throws IOException;
    }

    /** What the name of the file ends with, without a dot */
    public final String extension;
    public final String mediaType;
    private final Writer writer;

    DocumentFormat(String extension, String mediaType, Writer writer) {
        this.extension = extension;
        this.mediaType = mediaType;
        this.writer = writer;
    }

    public byte[] write(List<DocumentBlock> blocks) throws IOException {
        return writer.write(blocks);
    }
}
