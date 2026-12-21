package edu.ucsb.cs156.happiercows.documents;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Writes a document as Markdown. Its text is not Markdown, so characters that
 * mean something there get a backslash, and a line that ends gets one too, which
 * keeps the line break.
 */
class MarkdownDocument {

    private MarkdownDocument() {}

    static byte[] write(List<DocumentBlock> blocks) {
        return blocks.stream()
                .map(MarkdownDocument::block)
                .collect(Collectors.joining("\n\n", "", "\n"))
                .getBytes(StandardCharsets.UTF_8);
    }

    private static String block(DocumentBlock block) {
        return switch (block.kind()) {
            case NOTE -> "> " + text(block).replace("\n", "\n> ");
            case TITLE -> "# " + text(block);
            case HEADING -> "## " + text(block);
            case TEXT -> text(block);
        };
    }

    private static String text(DocumentBlock block) {
        String text = block.lines().stream().map(MarkdownDocument::line).collect(Collectors.joining("\\\n"));
        // An empty line starts a new paragraph. Markdown would ignore any more
        // of them, so the others get a space that it keeps.
        return text.replace("\\\n\\\n", "\n\n").replace("\n\\\n", "\n&nbsp;\n\n");
    }

    private static String line(String line) {
        String text = line.strip();
        String indent = "&nbsp;".repeat(line.isBlank() ? 0 : line.indexOf(text));
        return indent + text
                .replaceAll("([\\\\`*_\\[\\]<>#&~|])", "\\\\$1")
                // "- ", "+ " and "1. " would start a list, and "---" or "===" a line or a heading
                .replaceAll("^([-+=])", "\\\\$1")
                .replaceAll("^(\\d+)([.)])(?=\\s|$)", "$1\\\\$2");
    }
}
