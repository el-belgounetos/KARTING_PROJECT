package fr.eb.tournament.config;

/**
 * The administration password is missing or unusable: the API must not start.
 * AdminPasswordFailureAnalyzer turns it into a message that says what to do.
 */
public class AdminPasswordException extends RuntimeException {

    public AdminPasswordException(String message) {
        super(message);
    }
}
