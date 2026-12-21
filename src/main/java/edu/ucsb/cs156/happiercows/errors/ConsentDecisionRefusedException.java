package edu.ucsb.cs156.happiercows.errors;

/** Thrown when a consent decision is incomplete, such as one without a signature. */
public class ConsentDecisionRefusedException extends RuntimeException {
    public ConsentDecisionRefusedException(String message) {
        super(message);
    }
}
