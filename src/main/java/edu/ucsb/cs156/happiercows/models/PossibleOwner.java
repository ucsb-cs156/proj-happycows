package edu.ucsb.cs156.happiercows.models;

/**
 * Somebody who can own courses and games, or who owns one already.
 *
 * @param canOwn false for an owner who is no longer an instructor or an admin
 */
public record PossibleOwner(long id, String fullName, String email, boolean canOwn) {
}
