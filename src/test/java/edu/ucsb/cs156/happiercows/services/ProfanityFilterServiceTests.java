package edu.ucsb.cs156.happiercows.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import edu.ucsb.cs156.happiercows.entities.BannedWord;
import edu.ucsb.cs156.happiercows.models.CensorResult;
import edu.ucsb.cs156.happiercows.repositories.BannedWordRepository;

@ExtendWith(SpringExtension.class)
@Import(ProfanityFilterService.class)
@ContextConfiguration
public class ProfanityFilterServiceTests {

    @MockBean
    BannedWordRepository bannedWordRepository;

    @Autowired
    ProfanityFilterService profanityFilterService;

    private void banned(String... words) {
        List<BannedWord> bannedWords = List.of(words).stream()
            .map(word -> BannedWord.builder().word(word).build())
            .toList();
        when(bannedWordRepository.findAll()).thenReturn(bannedWords);
    }

    private void assertCensored(String message, String expectedText, String expectedBannedWord) {
        assertEquals(new CensorResult(expectedText, expectedBannedWord), profanityFilterService.censor(message));
    }

    private void assertUnchanged(String message) {
        assertCensored(message, message, null);
    }

    @Test
    public void nullMessageIsUnchanged() {
        banned("heck");
        assertUnchanged(null);
    }

    @Test
    public void emptyMessageIsUnchanged() {
        banned("heck");
        assertUnchanged("");
    }

    @Test
    public void messageIsUnchangedWhenThereAreNoBannedWords() {
        banned();
        assertUnchanged("Hello world!");
    }

    @Test
    public void messageIsUnchangedWhenNoBannedWordAppears() {
        banned("heck");
        assertUnchanged("Hello world!");
    }

    @Test
    public void matchingIgnoresCase() {
        banned("heck");
        assertCensored("what the heck", "what the ****", "heck");
        assertCensored("what the HECK!", "what the ****!", "heck");
        assertCensored("What the HeCk", "What the ****", "heck");
    }

    @Test
    public void matchingIgnoresCaseOfAccentedLetters() {
        banned("éclair");
        assertCensored("one ÉCLAIR, please", "one ******, please", "éclair");
    }

    @Test
    public void everyOccurrenceIsCensored() {
        banned("heck");
        assertCensored("heck and more heck", "**** and more ****", "heck");
    }

    @Test
    public void reportsTheBannedWordThatWasFound() {
        banned("heck", "darn");
        assertCensored("oh darn", "oh ****", "darn");
        assertCensored("oh heck", "oh ****", "heck");
    }

    @Test
    public void everyBannedWordIsCensoredAndTheLongestIsReported() {
        banned("darn", "golly", "heck");
        assertCensored("heck, golly, darn", "****, *****, ****", "golly");
    }

    @Test
    public void bannedWordInsideALongerWordIsNotCensored() {
        banned("ass");
        assertCensored("class assignment bass ass", "class assignment bass ***", "ass");
    }

    @Test
    public void digitsAndUnderscoresCountAsPartOfAWord() {
        banned("darn");
        assertUnchanged("darn1 1darn darn_ _darn darn_it");
    }

    @Test
    public void accentedLettersCountAsPartOfAWord() {
        banned("darn");
        assertUnchanged("darné édarn");
    }

    @Test
    public void punctuationNextToAWordDoesNotPreventAMatch() {
        banned("darn");
        assertCensored("(darn) \"darn\" darn-darn?!", "(****) \"****\" ****-****?!", "darn");
    }

    @Test
    public void phraseMatchesWithAnyWhitespaceAndKeepsIt() {
        banned("silly goose");
        assertCensored("you silly goose", "you ***** *****", "silly goose");
        assertCensored("you silly  \t goose", "you *****  \t *****", "silly goose");
        assertUnchanged("you sillygoose, so silly");
    }

    @Test
    public void phraseIsMatchedBeforeAShorterWordInsideIt() {
        banned("darn", "darn it");
        assertCensored("oh darn it, darn", "oh **** **, ****", "darn it");
    }

    @Test
    public void regexCharactersInABannedWordAreMatchedLiterally() {
        banned("d.rn", "a+b");
        assertCensored("darn d.rn aab a+b", "darn **** aab ***", "d.rn");
    }

    @Test
    public void dollarSignsAndBackslashesInTheMessageAreKept() {
        banned("darn");
        assertCensored("$1 \\ darn $0", "$1 \\ **** $0", "darn");
    }
}
