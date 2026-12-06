
package game;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

public record MovieCharacter(
        String id,
        String name,
        List<String> aliases,
        String image,
        List<String> phrases) {

    public boolean matches(String answer) {
        String normalized = normalize(answer);

        return normalize(name).equals(normalized)
                || aliases.stream()
                .anyMatch(alias -> normalize(alias).equals(normalized));
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }
}
