package edu.ucsb.cs156.happiercows.documents;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Writes a document as a PDF, by way of HTML. It is an accessible PDF (PDF/UA),
 * which has its own fonts. They have the letters of most European languages, and
 * symbols such as ☰. A character that they don't have, such as an emoji, becomes #.
 */
class PdfDocument {

    private static final String FONT = "DejaVu Sans";
    private static final String STYLE = """
            @page { size: letter; margin: 0.9in 1in }
            body { font-family: '%s'; font-size: 10pt; line-height: 1.4 }
            h1 { font-size: 17pt } h2 { font-size: 12pt; page-break-after: avoid }
            h1, h2 { line-height: 1.25; margin: 1.2em 0 0.4em 0 }
            p { white-space: pre-wrap; margin: 0 0 0.8em 0 }
            .note { font-size: 8pt; border: 1px solid #999999; padding: 0.6em }
            """.formatted(FONT);

    private PdfDocument() {}

    static byte[] write(List<DocumentBlock> blocks) throws IOException {
        PdfRendererBuilder builder = new PdfRendererBuilder();
        builder.usePdfUaAccessibility(true);
        builder.useFont(() -> font("DejaVuSans.ttf"), FONT, 400, FontStyle.NORMAL, true);
        builder.useFont(() -> font("DejaVuSans-Bold.ttf"), FONT, 700, FontStyle.NORMAL, true);
        builder.withHtmlContent(html(blocks), null);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        builder.toStream(bytes);
        builder.run();
        return bytes.toByteArray();
    }

    private static InputStream font(String name) {
        return PdfDocument.class.getResourceAsStream("/fonts/" + name);
    }

    private static String html(List<DocumentBlock> blocks) {
        String title = blocks.stream()
                .filter(block -> block.kind() == DocumentBlock.Kind.TITLE)
                .map(PdfDocument::text)
                .collect(Collectors.joining());
        return """
                <html lang="en"><head><title>%s</title><meta name="description" content="%s"/><style>%s</style></head>
                <body>%s</body></html>"""
                .formatted(title, title, STYLE, blocks.stream().map(PdfDocument::block).collect(Collectors.joining()));
    }

    private static String block(DocumentBlock block) {
        String text = text(block);
        return switch (block.kind()) {
            case NOTE -> "<p class=\"note\">" + text + "</p>";
            case TITLE -> "<h1>" + text + "</h1>";
            case HEADING -> "<h2>" + text + "</h2>";
            case TEXT -> "<p>" + text + "</p>";
        };
    }

    private static String text(DocumentBlock block) {
        return String.join("\n", block.lines())
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
