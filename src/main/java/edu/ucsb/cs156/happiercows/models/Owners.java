package edu.ucsb.cs156.happiercows.models;

import java.util.List;
import java.util.Map;

/**
 * Who owns what, for admins.
 *
 * @param people  everyone who can own a course or game, or owns one already
 * @param courses the id of the owner of each course, by course id. Courses
 *                with no owner are left out.
 * @param games   the same, for games
 * @param briefings the owner of each consent briefing, by briefing id
 */
public record Owners(
        List<PossibleOwner> people, Map<Long, Long> courses, Map<Long, Long> games, Map<Long, Long> briefings) {
}
