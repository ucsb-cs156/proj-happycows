package edu.ucsb.cs156.happiercows.services;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.ConsentElement;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.models.ConsentBriefingContent;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class ConsentBriefingServiceTests {
    @Test
    void attachmentRequiresEveryElementAndHonorsOwnership() {
        ConsentBriefingRepository repository = mock(ConsentBriefingRepository.class);
        ConsentBriefingService service = new ConsentBriefingService(repository);
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setOwnerId(1);
        ConsentBriefingContent content = briefing.getContent();
        content.setTitle("Title");
        List<ConsentElement> elements = List.of(content.getElement1(), content.getElement2(), content.getElement3(),
                content.getElement4(), content.getElement5(), content.getElement6(), content.getElement7(),
                content.getElement8(), content.getElement9());
        elements.forEach(element -> element.setText("text"));
        when(repository.findForUpdate(1)).thenReturn(Optional.of(briefing));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThrows(ResponseStatusException.class, () -> service.lockForAttachment(1, 2, false));
        for (ConsentElement element : elements) {
            element.setText("  ");
            assertThrows(ResponseStatusException.class, () -> service.lockForAttachment(1, 1, false));
            element.setNotApplicable(true);
            assertTrue(content.isComplete());
            element.setText("text");
            element.setNotApplicable(false);
        }
        content.setElement1(null);
        assertThrows(ResponseStatusException.class, () -> service.lockForAttachment(1, 1, false));
        content.setElement1(elements.get(0));
        content.setTitle(" ");
        assertThrows(ResponseStatusException.class, () -> service.lockForAttachment(1, 1, false));
        content.setTitle("Title");
        assertTrue(service.lockForAttachment(1, 2, true).isLocked());
        verify(repository, times(1)).save(briefing);
        briefing.setContent(null);
        assertThrows(ResponseStatusException.class, () -> service.lockForAttachment(1, 1, false));
        assertThrows(EntityNotFoundException.class, () -> service.lockForAttachment(99, 1, false));
    }
}
