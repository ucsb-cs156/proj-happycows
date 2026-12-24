package edu.ucsb.cs156.happiercows.repositories;

import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.models.PossibleOwner;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends CrudRepository<User, Long> {
  Optional<User> findByEmail(String email);

  /** One page of all users, for the admins' Users page (see issue #490) */
  Page<User> findAll(Pageable pageable);

  /**
   * One page of the users whose email address, first name, last name or full
   * name contains the given text, ignoring case. Pass the same text four
   * times. As in proj-courses (see issue #490).
   */
  Page<User> findByEmailContainingIgnoreCaseOrGivenNameContainingIgnoreCaseOrFamilyNameContainingIgnoreCaseOrFullNameContainingIgnoreCase(
      String email, String givenName, String familyName, String fullName, Pageable pageable);

  /**
   * Finds everyone who can own a course or game, and everyone who owns one
   * already, even if they are no longer an instructor or an admin. It reads
   * only the columns that it needs, because loading a User also loads all of
   * the games that the user has joined.
   */
  @Query("""
      SELECT new edu.ucsb.cs156.happiercows.models.PossibleOwner(
          u.id, u.fullName, u.email,
          CASE WHEN u.admin = true OR u.instructor = true THEN true ELSE false END)
      FROM users u
      WHERE u.admin = true OR u.instructor = true
          OR u.id IN (SELECT c.ownerId FROM courses c)
          OR u.id IN (SELECT g.ownerId FROM game g)
          OR u.id IN (SELECT b.ownerId FROM consent_briefings b)
      ORDER BY u.fullName, u.email
      """)
  List<PossibleOwner> findPossibleOwners();
}
