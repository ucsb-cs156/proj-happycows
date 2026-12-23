package edu.ucsb.cs156.happiercows.documents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.ucsb.cs156.happiercows.documents.DocumentBlock.Kind;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Reads the files again with the libraries that other programs use. */
public class DocumentFormatTests {

    private static final List<DocumentBlock> BLOCKS = List.of(
            new DocumentBlock(Kind.NOTE, "About\nthis file"),
            new DocumentBlock(Kind.TITLE, "Cows & \"research\" <2026>"),
            new DocumentBlock(Kind.HEADING, "46.116(b)(1): Purpose"),
            new DocumentBlock(Kind.TEXT, "First — “line” ☰\r\n<b>second</b> & last"));

    // Markdown

    private static String markdown(DocumentBlock... blocks) throws Exception {
        return new String(DocumentFormat.MARKDOWN.write(List.of(blocks)), StandardCharsets.UTF_8);
    }

    /** What a program that displays Markdown makes of it, without the last line break */
    private static String displayed(String markdown) {
        return HtmlRenderer.builder().build().render(Parser.builder().build().parse(markdown)).strip();
    }

    @Test
    void markdown_has_every_kind_of_block() throws Exception {
        assertEquals("""
                > About\\
                > this file

                # Cows \\& "research" \\<2026\\>

                ## 46.116(b)(1): Purpose

                First — “line” ☰\\
                \\<b\\>second\\</b\\> \\& last
                """, markdown(BLOCKS.toArray(DocumentBlock[]::new)));
        assertEquals("""
                <blockquote>
                <p>About<br />
                this file</p>
                </blockquote>
                <h1>Cows &amp; &quot;research&quot; &lt;2026&gt;</h1>
                <h2>46.116(b)(1): Purpose</h2>
                <p>First — “line” ☰<br />
                &lt;b&gt;second&lt;/b&gt; &amp; last</p>""",
                displayed(markdown(BLOCKS.toArray(DocumentBlock[]::new))));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "# not a heading", "* not a list", "- not a list", "+ not a list", "1. not a list", "23) not a list", "4.",
        "=== not a heading", "--- not a line", "> not a quote", "`not code`", "_not_ *in* **italics**",
        "~~not~~ crossed out", "[not](a link)", "![not](a picture)", "back\\slash", "not | a | table", "3.5 cows"})
    void markdown_shows_the_characters_that_were_typed(String text) throws Exception {
        String expected = text.replace(">", "&gt;");
        assertEquals("<p>" + expected + "</p>", displayed(markdown(new DocumentBlock(Kind.TEXT, text))));
        // also after the first line
        assertEquals("<p>x<br />\n" + expected + "</p>", displayed(markdown(new DocumentBlock(Kind.TEXT, "x\n" + text))));
    }

    @Test
    void markdown_keeps_empty_lines_and_indents() throws Exception {
        String displayed = displayed(markdown(new DocumentBlock(Kind.TEXT, "one\n\ntwo\n\n\nthree\n  four\n   \nfive")));

        assertEquals("""
                <p>one</p>
                <p>two</p>
                <p>_</p>
                <p>three<br />
                __four</p>
                <p>five</p>""".replace('_', '\u00a0'), displayed);
    }

    // Word

    private static List<XWPFParagraph> word(List<DocumentBlock> blocks) throws Exception {
        return new XWPFDocument(new ByteArrayInputStream(DocumentFormat.DOCX.write(blocks))).getParagraphs();
    }

    @Test
    void word_has_every_block_with_its_text() throws Exception {
        List<XWPFParagraph> paragraphs = word(BLOCKS);

        assertEquals(List.of("About\nthis file", "Cows & \"research\" <2026>", "46.116(b)(1): Purpose",
                "First — “line” ☰\n<b>second</b> & last"), paragraphs.stream().map(XWPFParagraph::getText).toList());
        assertEquals(List.of("Arial 9 italic", "Arial 18 bold", "Arial 13 bold", "Arial 11"),
                paragraphs.stream().map(paragraph -> paragraph.getRuns().get(0))
                        .map(run -> run.getFontFamily() + " " + Math.round(run.getFontSizeAsDouble())
                                + (run.isItalic() ? " italic" : "") + (run.isBold() ? " bold" : ""))
                        .toList());
        assertTrue(paragraphs.stream().allMatch(paragraph -> paragraph.getSpacingAfter() == 160));
        assertEquals(List.of(false, false, true, false), paragraphs.stream().map(XWPFParagraph::isKeepNext).toList());
    }

    @ParameterizedTest
    @CsvSource({"1, Heading1, heading 1, 0", "2, Heading2, heading 2, 1"})
    void word_knows_the_title_and_the_headings(int index, String id, String name, int level) throws Exception {
        XWPFParagraph paragraph = word(BLOCKS).get(index);

        assertEquals(id, paragraph.getStyle());
        var style = paragraph.getDocument().getStyles().getStyle(id);
        assertEquals(name, style.getName());
        assertEquals("paragraph", style.getCTStyle().getType().toString());
        assertTrue(style.getCTStyle().isSetQFormat());
        assertEquals(level, style.getCTStyle().getPPr().getOutlineLvl().getVal().intValue());
    }

    // PDF

    private static PDDocument pdf(List<DocumentBlock> blocks) throws Exception {
        return Loader.loadPDF(DocumentFormat.PDF.write(blocks));
    }

    @Test
    void pdf_has_every_block_with_its_text() throws Exception {
        try (PDDocument document = pdf(BLOCKS)) {
            assertEquals("""
                    About
                    this file
                    Cows & "research" <2026>
                    46.116(b)(1): Purpose
                    First — “line” ☰
                    <b>second</b> & last""",
                    new PDFTextStripper().getText(document).lines().map(String::strip)
                            .filter(line -> !line.isEmpty()).collect(Collectors.joining("\n")));
        }
    }

    @Test
    void pdf_is_accessible_and_has_its_own_fonts() throws Exception {
        try (PDDocument document = pdf(BLOCKS)) {
            assertEquals("Cows & \"research\" <2026>", document.getDocumentInformation().getTitle());
            assertEquals("en", document.getDocumentCatalog().getLanguage());
            assertTrue(document.getDocumentCatalog().getMarkInfo().isMarked());

            StringBuilder fonts = new StringBuilder();
            new PDFTextStripper() {
                @Override
                protected void writeString(String text, List<TextPosition> positions) {
                    PDFont font = positions.get(0).getFont();
                    assertTrue(font.isEmbedded());
                    fonts.append(text.strip()).append(font.getName().endsWith("Bold") ? " bold\n" : "\n");
                }
            }.getText(document);
            assertTrue(fonts.toString().contains("46.116(b)(1): Purpose bold\n"), fonts.toString());
            assertFalse(fonts.toString().contains("last bold"), fonts.toString());
        }
    }

    // All of them

    @ParameterizedTest
    @CsvSource({
        "DOCX, docx, application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "PDF, pdf, application/pdf",
        "MARKDOWN, md, text/markdown;charset=UTF-8"})
    void each_format_has_an_extension_and_a_media_type(DocumentFormat format, String extension, String mediaType) {
        assertEquals(extension, format.extension);
        assertEquals(mediaType, format.mediaType);
    }
}
