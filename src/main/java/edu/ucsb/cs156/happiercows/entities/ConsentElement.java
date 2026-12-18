package edu.ucsb.cs156.happiercows.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;

@Data
@Embeddable
public class ConsentElement {
    @Column(columnDefinition = "TEXT")
    private String text;
    private boolean notApplicable;

    public boolean isComplete() {
        return notApplicable || (text != null && !text.isBlank());
    }
}
