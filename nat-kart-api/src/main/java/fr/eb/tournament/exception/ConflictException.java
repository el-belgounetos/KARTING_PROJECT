package fr.eb.tournament.exception;

/**
 * The request is well formed but the current state of the tournament refuses it.
 * Results in HTTP 409 when handled by GlobalExceptionHandler: its message is shown to the organiser.
 */
public class ConflictException extends IllegalStateException {

    public ConflictException(String message) {
        super(message);
    }
}
