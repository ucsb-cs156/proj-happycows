package edu.ucsb.cs156.happiercows.repositories;

import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.models.PossibleOwner;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends CrudRepository<User, Long> {
  Optional<User> findByEmail(String email);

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
      ORDER BY u.fullName, u.email
      """)
  List<PossibleOwner> findPossibleOwners();
}
