package edu.ucsb.cs156.happiercows.documents;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.util.List;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STStyleType;

/**
 * Writes a document as a Word document. The title and the headings have styles,
 * so that Word lists them in its navigation pane, and screen readers find them.
 */
class WordDocument {

    private static final String FONT = "Arial";
    private static final String TITLE_STYLE = "Heading1";
    private static final String HEADING_STYLE = "Heading2";

    private WordDocument() {}

    static byte[] write(List<DocumentBlock> blocks) throws IOException {
        try (XWPFDocument document = new XWPFDocument(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            document.createStyles();
            addHeadingStyle(document, TITLE_STYLE, "heading 1", 0);
            addHeadingStyle(document, HEADING_STYLE, "heading 2", 1);
            blocks.forEach(block -> addBlock(document, block));
            document.write(bytes);
            return bytes.toByteArray();
        }
    }

    private static void addHeadingStyle(XWPFDocument document, String id, String name, int level) {
        CTStyle style = CTStyle.Factory.newInstance();
        style.setStyleId(id);
        style.setType(STStyleType.PARAGRAPH);
        style.addNewName().setVal(name);
        style.addNewQFormat();
        style.addNewPPr().addNewOutlineLvl().setVal(BigInteger.valueOf(level));
        document.getStyles().addStyle(new XWPFStyle(style));
    }

    private static void addBlock(XWPFDocument document, DocumentBlock block) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setSpacingAfter(160);
        XWPFRun run = paragraph.createRun();
        run.setFontFamily(FONT);
        switch (block.kind()) {
            case NOTE -> {
                run.setFontSize(9);
                run.setItalic(true);
            }
            case TITLE -> {
                paragraph.setStyle(TITLE_STYLE);
                run.setFontSize(18);
                run.setBold(true);
            }
            case HEADING -> {
                paragraph.setStyle(HEADING_STYLE);
                paragraph.setKeepNext(true);
                run.setFontSize(13);
                run.setBold(true);
            }
            case TEXT -> run.setFontSize(11);
        }
        List<String> lines = block.lines();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                run.addBreak();
            }
            run.setText(lines.get(i), i);
        }
    }
}
