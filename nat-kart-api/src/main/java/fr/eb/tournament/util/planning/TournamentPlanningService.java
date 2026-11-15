package fr.eb.tournament.util.planning;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * Service for tournament planning generation and optimization.
 * Implements the same algorithm as the PowerShell script rencontres.ps1
 */
@Slf4j
@RequiredArgsConstructor
public class TournamentPlanningService {

    public static final double CUBIC_PENALTY_EXPONENT = 3.0;
    public static final double PENALTY_WEIGHT_FACTOR = 100.0;
    public static final int MAX_SWAP_SELECTION_ATTEMPTS = 10;
    public static final int MAX_COLLISION_PAIRS_CANDIDATES = 20;

    private final TournamentConfig config;
    private final Random random = new Random();

    // ══════════════════════════════════════════════════════════════════════
    // PLANNING GENERATION
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Generates an initial planning with balanced player distribution.
     */
    public Planning generateInitialPlanning() {
        Planning planning = new Planning();

        // Shuffle players
        List<Integer> shuffledPlayers = new ArrayList<>();
        for (int i = 1; i <= config.getNbJoueurs(); i++) {
            shuffledPlayers.add(i);
        }
        Collections.shuffle(shuffledPlayers, random);

        int nbSessions = config.getNbSessions();
        int playersPerSession = config.getNbJoueurs() / nbSessions;
        int remainder = config.getNbJoueurs() % nbSessions;

        // Distribute players across sessions
        List<List<Integer>> sessionGroups = new ArrayList<>();
        int index = 0;

        for (int s = 0; s < nbSessions; s++) {
            int nbPlayersThisSession = playersPerSession;
            if (s < remainder) {
                nbPlayersThisSession++;
            }

            List<Integer> playersInSession = new ArrayList<>();
            for (int i = 0; i < nbPlayersThisSession; i++) {
                playersInSession.add(shuffledPlayers.get(index++));
            }
            sessionGroups.add(playersInSession);
        }

        // Create planning structure for each console
        for (Console console : config.getConsoles()) {
            Map<Integer, List<List<Integer>>> consoleSessions = new HashMap<>();

            for (int session = 0; session < nbSessions; session++) {
                int sessionIdx = (session + config.getConsoles().indexOf(console)) % nbSessions;
                List<Integer> playersInSession = sessionGroups.get(sessionIdx);

                List<List<Integer>> groups = new ArrayList<>();

                int nbGroupsNeeded = (int) Math.ceil((double) playersInSession.size() / console.getJoueursParPartie());
                int nbActiveGroups = Math.min(nbGroupsNeeded, console.getNbGroupes());

                int idx = 0;
                int playersRemaining = playersInSession.size();

                for (int g = 0; g < nbActiveGroups; g++) {
                    int groupsRemaining = nbActiveGroups - g;
                    int playersInGroup = (int) Math.ceil((double) playersRemaining / groupsRemaining);
                    playersInGroup = Math.min(playersInGroup, console.getJoueursParPartie());

                    List<Integer> group = new ArrayList<>();
                    for (int j = 0; j < playersInGroup && idx < playersInSession.size(); j++) {
                        group.add(playersInSession.get(idx++));
                    }

                    groups.add(group);
                    playersRemaining -= playersInGroup;
                }

                // Fill empty groups
                while (groups.size() < console.getNbGroupes()) {
                    groups.add(new ArrayList<>());
                }

                consoleSessions.put(session, groups);
            }

            planning.getStructure().put(console.getNom(), consoleSessions);
        }

        return planning;
    }

    // ══════════════════════════════════════════════════════════════════════
    // VALIDATION
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Validates that a planning respects all constraints.
     */
    public boolean validatePlanning(Planning planning) {
        int nbSessions = config.getNbSessions();

        // Check: each session must have all players exactly once
        for (int session = 0; session < nbSessions; session++) {
            Set<Integer> playersInSession = new HashSet<>();

            for (Console console : config.getConsoles()) {
                List<List<Integer>> groups = planning.getSessionGroupes(console.getNom(), session);
                for (List<Integer> group : groups) {
                    for (Integer player : group) {
                        if (playersInSession.contains(player)) {
                            return false; // Player plays twice in same session
                        }
                        playersInSession.add(player);
                    }
                }
            }

            if (playersInSession.size() != config.getNbJoueurs()) {
                return false; // Not all players in session
            }
        }

        // Check: each player plays exactly once on each console
        for (int player = 1; player <= config.getNbJoueurs(); player++) {
            for (Console console : config.getConsoles()) {
                int count = 0;
                for (int session = 0; session < nbSessions; session++) {
                    List<List<Integer>> groups = planning.getSessionGroupes(console.getNom(), session);
                    for (List<Integer> group : groups) {
                        if (group.contains(player)) {
                            count++;
                        }
                    }
                }
                if (count != 1) {
                    return false; // Player doesn't play exactly once on this console
                }
            }
        }

        return true;
    }

    // ══════════════════════════════════════════════════════════════════════
    // SCORING
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Counts encounters between all player pairs.
     */
    public Map<String, Integer> calculateEncounters(Planning planning) {
        Map<String, Integer> encounters = new HashMap<>();

        for (Console console : config.getConsoles()) {
            for (int session = 0; session < config.getNbSessions(); session++) {
                List<List<Integer>> groups = planning.getSessionGroupes(console.getNom(), session);

                for (List<Integer> group : groups) {
                    // Count all pairs in this group
                    for (int i = 0; i < group.size(); i++) {
                        for (int j = i + 1; j < group.size(); j++) {
                            int p1 = Math.min(group.get(i), group.get(j));
                            int p2 = Math.max(group.get(i), group.get(j));
                            String key = p1 + "-" + p2;

                            encounters.put(key, encounters.getOrDefault(key, 0) + 1);
                        }
                    }
                }
            }
        }

        return encounters;
    }

    /**
     * Calculates the score of a planning based on encounter distribution.
     * Iterates only over non-zero encounters and derives zero-encounter pairs in O(1).
     */
    public ScoreResult calculateScore(Map<String, Integer> encounters) {
        double score = 0;
        Map<Integer, Integer> distribution = new HashMap<>();
        int collisions = 0;
        int maxEncounters = 0;
        int nonZeroPairs = 0;

        for (int count : encounters.values()) {
            if (count <= 0) {
                continue;
            }
            nonZeroPairs++;
            distribution.put(count, distribution.getOrDefault(count, 0) + 1);

            if (count > 1) {
                collisions += (count - 1);
            }

            if (count > maxEncounters) {
                maxEncounters = count;
            }

            // Cubic penalty for repeated encounters
            score += Math.pow(count, CUBIC_PENALTY_EXPONENT) * PENALTY_WEIGHT_FACTOR;
        }

        int totalPairs = config.getNbJoueurs() * (config.getNbJoueurs() - 1) / 2;
        int zeroPairs = Math.max(0, totalPairs - nonZeroPairs);
        if (zeroPairs > 0) {
            distribution.put(0, zeroPairs);
        }

        return new ScoreResult(score, distribution, collisions, maxEncounters);
    }

    // ══════════════════════════════════════════════════════════════════════
    // OPTIMIZATION - SWAP ALGORITHMS
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Swap1: Exchange players between two non-empty groups in the same session.
     */
    public Planning swap1IntraSession(Planning planning) {
        Planning nouveau = planning.copy();

        // Filter consoles with multiple groups
        List<Console> validConsoles = config.getConsoles().stream()
                .filter(c -> c.getNbGroupes() > 1)
                .toList();

        if (validConsoles.isEmpty()) {
            return nouveau;
        }

        Console console = validConsoles.get(random.nextInt(validConsoles.size()));
        int session = random.nextInt(config.getNbSessions());
        List<List<Integer>> sessionGroups = nouveau.getSessionGroupes(console.getNom(), session);

        List<Integer> nonEmptyIndices = new ArrayList<>();
        for (int g = 0; g < sessionGroups.size(); g++) {
            if (!sessionGroups.get(g).isEmpty()) {
                nonEmptyIndices.add(g);
            }
        }
        if (nonEmptyIndices.size() < 2) {
            return nouveau;
        }

        int pick1 = random.nextInt(nonEmptyIndices.size());
        int pick2 = random.nextInt(nonEmptyIndices.size() - 1);
        if (pick2 >= pick1) {
            pick2++;
        }

        List<Integer> group1 = sessionGroups.get(nonEmptyIndices.get(pick1));
        List<Integer> group2 = sessionGroups.get(nonEmptyIndices.get(pick2));

        int idx1 = random.nextInt(group1.size());
        int idx2 = random.nextInt(group2.size());

        int temp = group1.get(idx1);
        group1.set(idx1, group2.get(idx2));
        group2.set(idx2, temp);

        return nouveau;
    }

    /**
     * Swap2: Exchange players between two different sessions.
     */
    public Planning swap2InterSessions(Planning planning, Map<String, Integer> encounters, boolean targetCollisions) {
        Planning nouveau = planning.copy();

        int s1 = random.nextInt(config.getNbSessions());
        int s2 = random.nextInt(config.getNbSessions());

        // Try to get different sessions
        int attempts = 0;
        while (s1 == s2 && attempts < MAX_SWAP_SELECTION_ATTEMPTS) {
            s2 = random.nextInt(config.getNbSessions());
            attempts++;
        }

        if (s1 == s2) {
            return nouveau;
        }

        // Select player A
        Integer playerA = null;

        if (targetCollisions && encounters != null) {
            // Target pairs with most collisions
            List<Map.Entry<String, Integer>> sortedPairs = encounters.entrySet().stream()
                    .filter(e -> e.getValue() > 1)
                    .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                    .limit(MAX_COLLISION_PAIRS_CANDIDATES)
                    .toList();

            if (!sortedPairs.isEmpty()) {
                Map.Entry<String, Integer> pair = sortedPairs.get(random.nextInt(sortedPairs.size()));
                String[] parts = pair.getKey().split("-");
                List<Integer> players = List.of(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
                playerA = players.get(random.nextInt(players.size()));
            }
        }

        if (playerA == null) {
            playerA = random.nextInt(config.getNbJoueurs()) + 1;
        }

        // Index player positions once for O(1) lookup across both sessions
        Position[] positionsS1 = indexSessionPositions(nouveau, s1);
        Position[] positionsS2 = indexSessionPositions(nouveau, s2);
        Position posAS1 = positionsS1[playerA];
        Position posAS2 = positionsS2[playerA];

        if (posAS1 == null || posAS2 == null) {
            return nouveau;
        }

        // Find compatible player B
        List<PlayerSwapCandidate> candidates = new ArrayList<>();

        for (int player = 1; player <= config.getNbJoueurs(); player++) {
            if (player == playerA) {
                continue;
            }

            Position posBS1 = positionsS1[player];
            Position posBS2 = positionsS2[player];

            if (posBS1 != null && posBS2 != null &&
                    posBS1.consoleName.equals(posAS2.consoleName) &&
                    posBS2.consoleName.equals(posAS1.consoleName)) {

                candidates.add(new PlayerSwapCandidate(player, posBS1, posBS2));
            }
        }

        if (candidates.isEmpty()) {
            return nouveau;
        }

        PlayerSwapCandidate choiceB = candidates.get(random.nextInt(candidates.size()));

        // Perform the swap
        List<Integer> groupAS1 = nouveau.getGroupe(posAS1.consoleName, s1, posAS1.groupIdx);
        List<Integer> groupAS2 = nouveau.getGroupe(posAS2.consoleName, s2, posAS2.groupIdx);
        List<Integer> groupBS1 = nouveau.getGroupe(choiceB.posS1.consoleName, s1, choiceB.posS1.groupIdx);
        List<Integer> groupBS2 = nouveau.getGroupe(choiceB.posS2.consoleName, s2, choiceB.posS2.groupIdx);

        groupAS1.set(posAS1.playerIdx, choiceB.player);
        groupAS2.set(posAS2.playerIdx, choiceB.player);
        groupBS1.set(choiceB.posS1.playerIdx, playerA);
        groupBS2.set(choiceB.posS2.playerIdx, playerA);

        return nouveau;
    }

    /**
     * Helper: Index all player positions in a session in a single linear pass.
     */
    private Position[] indexSessionPositions(Planning planning, int session) {
        Position[] positions = new Position[config.getNbJoueurs() + 1];
        for (Console console : config.getConsoles()) {
            List<List<Integer>> groups = planning.getSessionGroupes(console.getNom(), session);
            for (int g = 0; g < groups.size(); g++) {
                List<Integer> group = groups.get(g);
                for (int idx = 0; idx < group.size(); idx++) {
                    int player = group.get(idx);
                    if (player >= 1 && player <= config.getNbJoueurs()) {
                        positions[player] = new Position(console.getNom(), g, idx);
                    }
                }
            }
        }
        return positions;
    }

    /**
     * Helper class for player position.
     */
    private static class Position {
        String consoleName;
        int groupIdx;
        int playerIdx;

        Position(String consoleName, int groupIdx, int playerIdx) {
            this.consoleName = consoleName;
            this.groupIdx = groupIdx;
            this.playerIdx = playerIdx;
        }
    }

    /**
     * Helper class for swap candidates.
     */
    private static class PlayerSwapCandidate {
        int player;
        Position posS1;
        Position posS2;

        PlayerSwapCandidate(int player, Position posS1, Position posS2) {
            this.player = player;
            this.posS1 = posS1;
            this.posS2 = posS2;
        }
    }

    /**
     * Generates a collision-resistant SHA-256 hash for the planning to detect duplicates.
     */
    public String getPlanningHash(Planning planning) {
        StringBuilder sb = new StringBuilder();

        for (Console console : config.getConsoles()) {
            for (int s = 0; s < config.getNbSessions(); s++) {
                for (int g = 0; g < console.getNbGroupes(); g++) {
                    List<Integer> players = planning.getGroupe(console.getNom(), s, g);
                    sb.append(console.getNom()).append("|").append(s).append("|").append(g).append(":");
                    sb.append(String.join(",", players.stream().map(String::valueOf).toList()));
                    sb.append(";");
                }
            }
        }

        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            return String.valueOf(sb.toString().hashCode());
        }
    }
}
