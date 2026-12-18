package edu.ucsb.cs156.happiercows.errors;

/**
 * Thrown when the current user may not manage a course: change or delete it,
 * or manage its students, staff or participation grades. See
 * {@link edu.ucsb.cs156.happiercows.services.CourseAccessService#canManageCourse}.
 */
public class CourseManagementDeniedException extends RuntimeException {
    public CourseManagementDeniedException(Long courseId) {
        super(courseId == null
                ? "Only an admin can manage students or staff who are not in a course"
                : "You cannot manage the course with id %d".formatted(courseId));
    }
}
