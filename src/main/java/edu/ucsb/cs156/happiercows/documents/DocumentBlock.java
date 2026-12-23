package edu.ucsb.cs156.happiercows.documents;

import java.util.List;

/**
 * One part of a document, from top to bottom. The text is plain text: its line
 * breaks and all its characters should look the same in every format.
 */
public record DocumentBlock(Kind kind, String text) {

    public enum Kind {
        /** About the file, and not part of the document itself */
        NOTE,
        TITLE,
        HEADING,
        TEXT
    }

    /** The lines of the text, however they were ended */
    List<String> lines() {
        return text.lines().toList();
    }
}
