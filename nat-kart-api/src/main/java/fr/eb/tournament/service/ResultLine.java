package fr.eb.tournament.service;

/**
 * What one player earned in one result.
 */
public record ResultLine(
        Long playerId,
        int points,
        boolean victory,
        String consoleName,
        String consolePicture,
        String cupName,
        String cupPicture) {
}
