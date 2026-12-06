
package game;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class GameSession {

    public enum GuessResult {
        CORRECT,
        INCORRECT,
        ALREADY_SOLVED,
        INVALID
    }

    private static final int GAME_DURATION = 60;
    private static final int REQUIRED_CORRECT = 3;

    private final List<MovieCharacter> characters;

    private final Set<String> solvedPhrases = new HashSet<>();
    private final Map<String, Integer> attempts = new HashMap<>();

    private int characterIndex = 0;
    private int phraseIndex = 0;
    private int score = 0;

    private long startTime;
    private boolean started = false;
    private int remainingOnWin = 0;

    public GameSession(CharacterCatalog catalog) {
        this.characters = catalog.getCharacters();
    }

    public void start() {

        if (!started) {
            startTime = System.nanoTime();
            started = true;
        }
    }

    public MovieCharacter getCurrentCharacter() {
        return characters.get(characterIndex);
    }

    public String getCurrentPhrase() {
        return getCurrentCharacter().phrases().get(phraseIndex);
    }

    public String getCurrentPhraseId() {
        return getCurrentCharacter().id() + "-" + phraseIndex;
    }

    public GuessResult guess(String answer) {

        if (!started || isFinished()) {
            return GuessResult.INVALID;
        }

        if (answer == null || answer.isBlank()) {
            return GuessResult.INVALID;
        }

        String phraseId = getCurrentPhraseId();

        if (solvedPhrases.contains(phraseId)) {
            return GuessResult.ALREADY_SOLVED;
        }

        int attempt = attempts.merge(
                phraseId, 1, Integer::sum);

        if (getCurrentCharacter().matches(answer)) {

            int remaining = getRemainingSeconds();

            if (remaining == 0) {
                return GuessResult.INVALID;
            }

            solvedPhrases.add(phraseId);
            score += calculatePoints(attempt);

            if (hasWon()) {
                remainingOnWin = remaining;
            }

            return GuessResult.CORRECT;
        }

        return GuessResult.INCORRECT;
    }

    private int calculatePoints(int attempt) {

        return switch (attempt) {
            case 1 -> 100;
            case 2 -> 75;
            case 3 -> 50;
            default -> 25;
        };
    }

    public boolean more() {

        if (!started || isFinished()) {
            return false;
        }

        if (phraseIndex + 1 >=
                getCurrentCharacter().phrases().size()) {
            return false;
        }

        phraseIndex++;
        return true;
    }

    public void next() {

        if (!started || isFinished()) {
            return;
        }

        characterIndex =
                (characterIndex + 1) % characters.size();

        phraseIndex = 0;
    }

    public int getCorrectCount() {
        return solvedPhrases.size();
    }

    public int getAttempts() {
        return attempts.getOrDefault(getCurrentPhraseId(), 0);
    }

    public int getScore() {
        return score;
    }

    public int getRemainingSeconds() {

        if (!started) {
            return GAME_DURATION;
        }

        if (hasWon()) {
            return remainingOnWin;
        }

        long duration = TimeUnit.SECONDS.toNanos(GAME_DURATION);
        long elapsed = System.nanoTime() - startTime;

        long remaining = Math.max(0, duration - elapsed);

        return (int) Math.ceil(
                remaining / 1_000_000_000.0);
    }

    public boolean hasWon() {
        return getCorrectCount() >= REQUIRED_CORRECT;
    }

    public boolean hasLost() {
        return started
                && !hasWon()
                && getRemainingSeconds() == 0;
    }

    public boolean isFinished() {
        return hasWon() || hasLost();
    }
}
