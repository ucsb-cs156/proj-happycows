package edu.ucsb.cs156.happiercows.errors;

/**
 * Thrown when an admin may not make a file of research data for a game yet,
 * such as before its last date (see issue #447).
 */
public class ResearchDataRefusedException extends RuntimeException {
    public ResearchDataRefusedException(String message) {
        super(message);
    }
}
