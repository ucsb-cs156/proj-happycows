package edu.ucsb.cs156.happiercows.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.ucsb.cs156.happiercows.documents.DocumentBlock;
import edu.ucsb.cs156.happiercows.documents.DocumentBlock.Kind;
import edu.ucsb.cs156.happiercows.documents.DocumentFormat;
import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.ConsentElement;
import edu.ucsb.cs156.happiercows.models.ConsentBriefingContent;
import edu.ucsb.cs156.happiercows.utilities.PacificTimeUtils;
import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

/**
 * Makes a file of a consent briefing, for the Human Subjects Committee and for
 * players (see issue #511). It has the words that players see on the page where
 * they decide. They are in consent-form-words.json, and tests check that the
 * page has the same ones.
 */
@Service
public class ConsentBriefingFileService {

    private static final int MAX_TITLE_IN_FILE_NAME = 60;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US);

    record Words(
            List<String> sections,
            String notApplicable,
            String noInformation,
            String betaNotice,
            String protocolReference,
            String question,
            String yes,
            String no,
            String signature,
            String eitherWay) {}

    private final Words words;

    public ConsentBriefingFileService(ObjectMapper mapper) throws IOException {
        try (InputStream json = getClass().getResourceAsStream("/consent-form-words.json")) {
            words = mapper.readValue(json, Words.class);
        }
    }

    /**
     * What instructors and admins download. It doesn't have the notice about beta
     * test mode, because the committee needs the text that players will read once
     * the briefing is approved. The note at the top says that it isn't yet.
     */
    public ResponseEntity<byte[]> forCommittee(ConsentBriefing briefing, DocumentFormat format) throws IOException {
        String status = briefing.isBetaTestMode()
                ? "It is not approved yet."
                : "It is approved: %s.".formatted(briefing.getProtocolReference());
        return file(briefing, format, status, false);
    }

    /** What a player downloads: the same as on the page, also if it is only a test. */
    public ResponseEntity<byte[]> forPlayer(ConsentBriefing briefing, DocumentFormat format) throws IOException {
        return file(briefing, format, "This is a copy for you to keep.", briefing.isBetaTestMode());
    }

    private ResponseEntity<byte[]> file(
            ConsentBriefing briefing, DocumentFormat format, String status, boolean betaNotice) throws IOException {
        String today = LocalDate.ofInstant(Instant.now(), PacificTimeUtils.ZONE).format(DATE);
        List<DocumentBlock> blocks = new ArrayList<>();
        add(blocks, Kind.NOTE, "HappyCows consent briefing %d, downloaded on %s. %s\nThis note is not part of the briefing."
                .formatted(briefing.getId(), today, status));
        if (betaNotice) {
            add(blocks, Kind.TEXT, words.betaNotice);
        }
        addBriefing(blocks, briefing);
        addDecision(blocks);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=%s.%s".formatted(fileName(briefing), format.extension))
                .contentType(MediaType.parseMediaType(format.mediaType))
                .body(format.write(blocks));
    }

    private void addBriefing(List<DocumentBlock> blocks, ConsentBriefing briefing) {
        if (!briefing.isBetaTestMode()) {
            add(blocks, Kind.TEXT, words.protocolReference + " " + briefing.getProtocolReference());
        }
        ConsentBriefingContent content = content(briefing);
        add(blocks, Kind.TITLE, title(briefing));
        List<ConsentElement> elements = Arrays.asList(
                content.getElement1(), content.getElement2(), content.getElement3(),
                content.getElement4(), content.getElement5(), content.getElement6(),
                content.getElement7(), content.getElement8(), content.getElement9());
        for (int i = 0; i < elements.size(); i++) {
            add(blocks, Kind.HEADING, words.sections.get(i));
            add(blocks, Kind.TEXT, text(elements.get(i)));
        }
    }

    private String text(ConsentElement element) {
        if (element != null && element.isNotApplicable()) {
            return words.notApplicable;
        }
        return element == null || !element.isComplete() ? words.noInformation : element.getText();
    }

    private void addDecision(List<DocumentBlock> blocks) {
        add(blocks, Kind.HEADING, words.question);
        add(blocks, Kind.TEXT, "☐ %s\n☐ %s".formatted(words.yes, words.no));
        add(blocks, Kind.TEXT, words.signature + ": ______________________________");
        add(blocks, Kind.TEXT, words.eitherWay);
    }

    /** Leaves out the invisible control characters, which a PDF or Word document can't have. */
    private static void add(List<DocumentBlock> blocks, Kind kind, String text) {
        blocks.add(new DocumentBlock(kind, text.replaceAll("[\\p{Cc}\\p{Cs}\uFFFE\uFFFF&&[^\t\r\n]]", "")));
    }

    /** A briefing without any text may have no content at all. */
    private static ConsentBriefingContent content(ConsentBriefing briefing) {
        return briefing.getContent() == null ? new ConsentBriefingContent() : briefing.getContent();
    }

    private static String title(ConsentBriefing briefing) {
        String title = content(briefing).getTitle();
        return title == null || title.isBlank() ? "Consent Briefing" : title;
    }

    /** Such as consent-briefing-12-happycows-research-study, with only plain letters and digits. */
    private static String fileName(ConsentBriefing briefing) {
        String title = Normalizer.normalize(title(briefing), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .strip();
        String shortTitle = title.substring(0, Math.min(title.length(), MAX_TITLE_IN_FILE_NAME)).strip();
        return "consent-briefing-%d %s".formatted(briefing.getId(), shortTitle).strip().replace(' ', '-');
    }
}
