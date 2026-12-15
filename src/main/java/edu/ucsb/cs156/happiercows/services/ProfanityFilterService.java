package edu.ucsb.cs156.happiercows.services;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import edu.ucsb.cs156.happiercows.entities.BannedWord;
import edu.ucsb.cs156.happiercows.models.CensorResult;
import edu.ucsb.cs156.happiercows.repositories.BannedWordRepository;

/**
 * Finds and censors banned words in chat messages.
 *
 * This is the only place that decides whether a message contains a banned word,
 * so that a message is censored exactly when its sender is put on a chat cooldown.
 *
 * - Matching ignores case, for accented letters too.
 * - Only whole words and phrases match: banning "ass" does not censor "class".
 * - A phrase matches with any amount of whitespace between its words.
 */
@Service("ProfanityFilterService")
public class ProfanityFilterService {

    // Letters (including accented ones), digits and underscore count as part of a word
    private static final String WORD_CHAR = "[\\p{L}\\p{N}_]";

    @Autowired
    BannedWordRepository bannedWordRepository;

    public CensorResult censor(String message) {
        if (message == null) {
            return new CensorResult(null, null);
        }

        String censored = message;
        String found = null;
        for (String bannedWord : loadBannedWords()) {
            Matcher matcher = patternFor(bannedWord).matcher(censored);
            if (matcher.find()) {
                // Whitespace inside a banned phrase is kept
                censored = matcher.replaceAll(match -> match.group().replaceAll("\\S", "*"));
                found = found == null ? bannedWord : found;
            }
        }

        return new CensorResult(censored, found);
    }

    // Longer entries are applied first so that a banned phrase such as "darn it"
    // is masked before a shorter banned word inside it.
    private List<String> loadBannedWords() {
        List<String> bannedWords = new ArrayList<>();
        for (BannedWord bannedWord : bannedWordRepository.findAll()) {
            bannedWords.add(bannedWord.getWord());
        }
        bannedWords.sort(Comparator.comparingInt(String::length).reversed());
        return bannedWords;
    }

    // Banned words are stored trimmed, with single spaces (see BannedWordsController)
    private static Pattern patternFor(String bannedWord) {
        String words = Arrays.stream(bannedWord.split(" "))
            .map(Pattern::quote)
            .collect(Collectors.joining("\\s+"));
        return Pattern.compile(
            "(?<!" + WORD_CHAR + ")" + words + "(?!" + WORD_CHAR + ")",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }
}
