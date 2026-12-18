package edu.ucsb.cs156.happiercows.models;

import edu.ucsb.cs156.happiercows.entities.ConsentElement;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import lombok.Data;

@Data
@Embeddable
public class ConsentBriefingContent {
    private String title;

    @Embedded
    @AttributeOverrides({@AttributeOverride(name = "text", column = @Column(name = "element1_text", columnDefinition = "TEXT")),
            @AttributeOverride(name = "notApplicable", column = @Column(name = "element1_not_applicable"))})
    private ConsentElement element1 = new ConsentElement();
    @Embedded
    @AttributeOverrides({@AttributeOverride(name = "text", column = @Column(name = "element2_text", columnDefinition = "TEXT")),
            @AttributeOverride(name = "notApplicable", column = @Column(name = "element2_not_applicable"))})
    private ConsentElement element2 = new ConsentElement();
    @Embedded
    @AttributeOverrides({@AttributeOverride(name = "text", column = @Column(name = "element3_text", columnDefinition = "TEXT")),
            @AttributeOverride(name = "notApplicable", column = @Column(name = "element3_not_applicable"))})
    private ConsentElement element3 = new ConsentElement();
    @Embedded
    @AttributeOverrides({@AttributeOverride(name = "text", column = @Column(name = "element4_text", columnDefinition = "TEXT")),
            @AttributeOverride(name = "notApplicable", column = @Column(name = "element4_not_applicable"))})
    private ConsentElement element4 = new ConsentElement();
    @Embedded
    @AttributeOverrides({@AttributeOverride(name = "text", column = @Column(name = "element5_text", columnDefinition = "TEXT")),
            @AttributeOverride(name = "notApplicable", column = @Column(name = "element5_not_applicable"))})
    private ConsentElement element5 = new ConsentElement();
    @Embedded
    @AttributeOverrides({@AttributeOverride(name = "text", column = @Column(name = "element6_text", columnDefinition = "TEXT")),
            @AttributeOverride(name = "notApplicable", column = @Column(name = "element6_not_applicable"))})
    private ConsentElement element6 = new ConsentElement();
    @Embedded
    @AttributeOverrides({@AttributeOverride(name = "text", column = @Column(name = "element7_text", columnDefinition = "TEXT")),
            @AttributeOverride(name = "notApplicable", column = @Column(name = "element7_not_applicable"))})
    private ConsentElement element7 = new ConsentElement();
    @Embedded
    @AttributeOverrides({@AttributeOverride(name = "text", column = @Column(name = "element8_text", columnDefinition = "TEXT")),
            @AttributeOverride(name = "notApplicable", column = @Column(name = "element8_not_applicable"))})
    private ConsentElement element8 = new ConsentElement();
    @Embedded
    @AttributeOverrides({@AttributeOverride(name = "text", column = @Column(name = "element9_text", columnDefinition = "TEXT")),
            @AttributeOverride(name = "notApplicable", column = @Column(name = "element9_not_applicable"))})
    private ConsentElement element9 = new ConsentElement();

    public boolean isComplete() {
        return title != null && !title.isBlank()
                && complete(element1) && complete(element2) && complete(element3)
                && complete(element4) && complete(element5) && complete(element6)
                && complete(element7) && complete(element8) && complete(element9);
    }

    private boolean complete(ConsentElement element) {
        return element != null && element.isComplete();
    }
}
