package edu.ucsb.cs156.happiercows.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
import edu.ucsb.cs156.happiercows.enums.School;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.persistence.*;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Entity(name = "courses")
public class Course {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    private String code;
    private String name;
    private String term;

    @Enumerated(EnumType.STRING)
    private School school;

    // The id of the user who owns this course, or null if only admins can manage it.
    // It is left out of the JSON because players are sent courses too. Admins get
    // it from OwnersController.
    @JsonIgnore
    private Long ownerId;
}
