package edu.ucsb.cs156.happiercows.errors;

/**
 * Thrown when a page of a list is asked for with a page number, page size,
 * sort field or sort direction that the list does not allow. The message
 * says which values are allowed.
 */
public class InvalidPageRequestException extends RuntimeException {
    public InvalidPageRequestException(String message) {
        super(message);
    }
}
