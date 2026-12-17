package edu.ucsb.cs156.happiercows.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;

import jakarta.persistence.*;
import java.sql.Types;
import java.time.Instant;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;

@Data
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@Entity(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;
    private String email;
    private String googleSub;
    @Column(columnDefinition = "TEXT")
    @JdbcTypeCode(Types.VARCHAR)
    private String pictureUrl;
    private String fullName;
    private String givenName;
    private String familyName;
    private boolean emailVerified;
    private String locale;
    private String hostedDomain;
    private boolean admin;
    private boolean instructor;
    private boolean suspended;
    private Instant chatCooldownUntil;

  @Builder.Default
  private Instant lastOnline = Instant.now();

  @ManyToMany(fetch = FetchType.EAGER, cascade = {CascadeType.PERSIST,CascadeType.REMOVE})
  @JoinTable(name = "farmer", 
    joinColumns = @JoinColumn(name = "user_id", referencedColumnName = "id"), 
    inverseJoinColumns = @JoinColumn(name = "game_id", referencedColumnName = "id"))
    private List<Game> game;

    @OneToMany(mappedBy = "user", cascade = CascadeType.REMOVE)
    @JsonIgnore
    private List<Farmer> joinedGame;


    @Override
    public String toString() {
        return String.format("User: id=%d email=%s", id, email);
    }
}
