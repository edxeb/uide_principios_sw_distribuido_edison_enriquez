
package game;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class Leaderboard {

    private final Path file;
    private final Map<String, Integer> scores = new HashMap<>();

    public Leaderboard(Path file) throws IOException {

        this.file = file;

        if (Files.exists(file)) {

            String content = Files.readString(
                    file, StandardCharsets.UTF_8);

            JSONArray array = new JSONArray(content);

            for (int i = 0; i < array.length(); i++) {

                JSONObject item = array.getJSONObject(i);

                scores.merge(
                        item.getString("name"),
                        item.getInt("score"),
                        Math::max);
            }
        }
    }

    public synchronized void register(
            String playerName, int score) {

        scores.merge(playerName, score, Math::max);

        try {
            save();
        } catch (IOException e) {
            System.out.println(
                    "No se pudo guardar el marcador: "
                            + e.getMessage());
        }
    }

    public synchronized JSONArray getRanking() {

        JSONArray ranking = new JSONArray();

        scores.entrySet()
                .stream()
                .sorted(
                        Map.Entry.<String, Integer>
                                comparingByValue()
                                .reversed()
                                .thenComparing(Map.Entry.comparingByKey())
                )
                .forEach(entry -> ranking.put(
                        new JSONObject()
                                .put("name", entry.getKey())
                                .put("score", entry.getValue())
                ));

        return ranking;
    }

    private void save() throws IOException {

        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }

        Files.writeString(
                file,
                getRanking().toString(4),
                StandardCharsets.UTF_8);
    }
}
