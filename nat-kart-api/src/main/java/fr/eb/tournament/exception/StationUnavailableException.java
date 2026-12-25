package fr.eb.tournament.exception;

/**
 * A station did not answer, or gave something unreadable. The message is meant for the organiser.
 */
public class StationUnavailableException extends RuntimeException {

    public StationUnavailableException(String message) {
        super(message);
    }

    public StationUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
