package edu.ucsb.cs156.happiercows.services;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.ucsb.cs156.happiercows.documents.DocumentFormat;
import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.ConsentElement;
import edu.ucsb.cs156.happiercows.models.ConsentBriefingContent;
import edu.ucsb.cs156.happiercows.utilities.PacificTimeUtils;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

public class ConsentBriefingFileServiceTests {

    private final ObjectMapper mapper = new ObjectMapper();
    private final ConsentBriefing briefing = new ConsentBriefing();
    private ConsentBriefingFileService service;

    @BeforeEach
    void setUp() throws Exception {
        service = new ConsentBriefingFileService(mapper);
        briefing.setId(12);
        ConsentBriefingContent content = briefing.getContent();
        content.setTitle("HappyCows Research Study");
        int number = 1;
        for (ConsentElement element : List.of(content.getElement1(), content.getElement2(), content.getElement3(),
                content.getElement4(), content.getElement5(), content.getElement6(), content.getElement7(),
                content.getElement8(), content.getElement9())) {
            element.setText("text " + number++);
        }
    }

    private static String text(ResponseEntity<byte[]> file) {
        return new String(file.getBody(), StandardCharsets.UTF_8);
    }

    private String committeeText() throws Exception {
        return text(service.forCommittee(briefing, DocumentFormat.MARKDOWN));
    }

    private static final String BETA_NOTICE = "Beta test mode: this briefing is for testing the software only.";

    @Test
    void the_file_for_the_committee_has_everything_that_players_will_read() throws Exception {
        String today = LocalDate.now(PacificTimeUtils.ZONE)
                .format(DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US));

        assertEquals("""
                > HappyCows consent briefing 12, downloaded on %s. It is not approved yet.\\
                > This note is not part of the briefing.

                # HappyCows Research Study

                ## 46.116(b)(1): Research purpose, expected duration, procedures, and experimental procedures

                text 1

                ## 46.116(b)(2): Reasonably foreseeable risks or discomforts

                text 2

                ## 46.116(b)(3): Expected benefits

                text 3

                ## 46.116(b)(4): Alternative procedures or courses of treatment

                text 4

                ## 46.116(b)(5): Confidentiality of records

                text 5

                ## 46.116(b)(6): Treatment, compensation, and further information for research-related injury

                text 6

                ## 46.116(b)(7): Research and participant-rights contacts

                text 7

                ## 46.116(b)(8): Voluntary participation and the right to withdraw

                text 8

                ## 46.116(b)(9): Use or sharing of information in future research

                text 9

                ## May the data from your play in this game be used for research?

                ☐ Yes, my data may be used for research.\\
                ☐ No, my data may not be used for research.

                Your full name, as your signature: %s

                Either way, you join the game, and nothing in it is different. You can change your decision at any time \
                on your profile page: click your email address in the upper right corner (on a phone or a small screen, \
                it is in the menu, ☰).
                """.formatted(today, "\\_".repeat(30)), committeeText());
    }

    @Test
    void a_file_of_an_approved_briefing_has_its_reference() throws Exception {
        briefing.setBetaTestMode(false);
        briefing.setProtocolReference("Protocol 2026-123");

        String line = "\n\nApproved protocol or exemption reference: Protocol 2026-123\n\n# HappyCows Research Study\n\n";
        assertTrue(committeeText().contains(". It is approved: Protocol 2026-123.\\\n"), committeeText());
        assertTrue(committeeText().contains(line), committeeText());
        String forPlayer = text(service.forPlayer(briefing, DocumentFormat.MARKDOWN));
        assertTrue(forPlayer.contains(line), forPlayer);
        assertFalse(forPlayer.contains("Beta test mode"), forPlayer);
    }

    @Test
    void a_player_s_copy_of_a_test_says_that_it_is_a_test() throws Exception {
        String forPlayer = text(service.forPlayer(briefing, DocumentFormat.MARKDOWN));

        assertTrue(forPlayer.contains(". This is a copy for you to keep.\\\n"), forPlayer);
        assertTrue(forPlayer.contains("\n\n" + BETA_NOTICE), forPlayer);
        assertFalse(forPlayer.contains("reference"), forPlayer);
    }

    @Test
    void sections_that_do_not_apply_or_are_empty_say_so() throws Exception {
        ConsentBriefingContent content = briefing.getContent();
        content.getElement1().setNotApplicable(true);
        content.getElement2().setText(" ");
        content.getElement3().setText(null);
        content.setElement4(null);
        content.setTitle(null);

        String text = committeeText();

        assertTrue(text.contains("\n\n# Consent Briefing\n\n"), text);
        assertTrue(text.contains("experimental procedures\n\nNot applicable.\n\n"), text);
        assertTrue(text.contains("discomforts\n\nNo information provided.\n\n"), text);
        assertTrue(text.contains("benefits\n\nNo information provided.\n\n"), text);
        assertTrue(text.contains("treatment\n\nNo information provided.\n\n"), text);
    }

    @Test
    void a_briefing_without_content_has_only_empty_sections() throws Exception {
        briefing.setContent(null);

        String text = committeeText();

        assertTrue(text.contains("\n\n# Consent Briefing\n\n"), text);
        assertEquals(10, text.split("No information provided\\.", -1).length);
    }

    @ParameterizedTest
    @EnumSource(DocumentFormat.class)
    void characters_that_a_file_cannot_have_are_left_out(DocumentFormat format) throws Exception {
        briefing.getContent().getElement1().setText("a\u0000b\u000bc\uFFFE\uD800d\te\nf 🐄");

        ResponseEntity<byte[]> file = service.forCommittee(briefing, format);

        assertEquals(format.mediaType, file.getHeaders().getContentType().toString());
        assertTrue(file.getBody().length > 1000);
        if (format == DocumentFormat.MARKDOWN) {
            assertTrue(text(file).contains("\n\nabcd\te\\\nf 🐄\n\n"), text(file));
        }
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            HappyCows Research Study, consent-briefing-12-happycows-research-study.pdf
            '  Étude: vaches/heureuses?! ', consent-briefing-12-etude-vaches-heureuses.pdf
            研究, consent-briefing-12.pdf
            , consent-briefing-12-consent-briefing.pdf
            '  ', consent-briefing-12-consent-briefing.pdf
            1234567890 234567890 234567890 234567890 234567890 23456789 end, \
            consent-briefing-12-1234567890-234567890-234567890-234567890-234567890-23456789.pdf
            """)
    void a_file_is_named_after_the_briefing(String title, String fileName) throws Exception {
        briefing.getContent().setTitle(title);

        assertEquals("attachment; filename=" + fileName, service.forCommittee(briefing, DocumentFormat.PDF)
                .getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION));
        assertArrayEquals("%PDF".getBytes(),
                java.util.Arrays.copyOf(service.forCommittee(briefing, DocumentFormat.PDF).getBody(), 4));
    }

    // The page and the files must have the same words. frontend/src/tests has a
    // test like this one too, because CI runs only the tests of the side that changed.
    @Test
    void the_page_for_players_has_the_same_words() throws Exception {
        Path frontend = Path.of("frontend/src/main");
        String source = "";
        for (String file : List.of("components/ConsentBriefings/consentBriefingFields.js",
                "components/ConsentBriefings/ConsentBriefingView.jsx",
                "components/ConsentDecisions/SignatureField.jsx", "pages/GameConsentBriefingPage.jsx")) {
            source += Files.readString(frontend.resolve(file)).replace("{\" \"}", " ").replaceAll("\\s+", " ");
        }

        JsonNode words = mapper.readTree(getClass().getResourceAsStream("/consent-form-words.json"));
        for (JsonNode section : words.get("sections")) {
            String label = section.asText().replaceFirst("^46\\.116\\(b\\)\\(\\d\\): ", "");
            assertTrue(source.contains("\"" + label + "\""), label);
        }
        for (String key : List.of("notApplicable", "noInformation", "betaNotice", "protocolReference", "question",
                "yes", "no", "signature")) {
            assertTrue(source.contains(words.get(key).asText()), key);
        }
        for (String sentence : words.get("eitherWay").asText().split("(?<=different\\.) ")) {
            assertTrue(source.contains(sentence), sentence);
        }
    }
}
