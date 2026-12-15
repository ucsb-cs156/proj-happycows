package edu.ucsb.cs156.happiercows.models;

import lombok.AllArgsConstructor;
import lombok.Data;

/** The result of checking a chat message for banned words. */
@Data
@AllArgsConstructor
public class CensorResult {
    /** The message with banned words replaced by asterisks. */
    private String text;

    /** The banned word that was found (the longest, if there were several), or null if there was none. */
    private String bannedWord;
}
