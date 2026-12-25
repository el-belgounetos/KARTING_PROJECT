package fr.eb.tournament.discovery;

import java.util.List;

/**
 * One cup played on a station, as the live service gives it.
 *
 * @param requestId   identifier of this cup, always the same: it can only be counted once
 * @param consoleId   short name of the console in the live service, for example "snes"
 * @param consoleName name of the console in the live service
 * @param gameTitle   game played
 * @param cupName     name of the cup in the game
 * @param startedAt   date written by the station
 * @param raceCount   races that count
 * @param finished    false while the cup is being played, or when the game does not say that it is over
 * @param recorded    true once its points have been added to the players
 * @param results     one line for each person, the computer's karts are left out
 */
public record GameCupDTO(
        String requestId,
        String consoleId,
        String consoleName,
        String gameTitle,
        String cupName,
        String startedAt,
        int raceCount,
        boolean finished,
        boolean recorded,
        List<SlotResultDTO> results) {
}
