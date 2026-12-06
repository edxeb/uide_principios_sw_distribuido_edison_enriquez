
package game;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class CharacterCatalog {

    private final List<MovieCharacter> characters = new ArrayList<>();

    public CharacterCatalog(Path file) throws IOException {

        String content = Files.readString(file, StandardCharsets.UTF_8);
        JSONArray array = new JSONArray(content);

        for (int i = 0; i < array.length(); i++) {

            JSONObject item = array.getJSONObject(i);

            MovieCharacter character = new MovieCharacter(
                    item.getString("id"),
                    item.getString("name"),
                    toList(item.getJSONArray("aliases")),
                    item.getString("image"),
                    toList(item.getJSONArray("phrases"))
            );

            if (character.phrases().size() != 4) {
                throw new IllegalArgumentException(
                        "El personaje debe tener cuatro frases: "
                                + character.name());
            }

            characters.add(character);
        }

        if (characters.isEmpty()) {
            throw new IllegalArgumentException("El catalogo esta vacio.");
        }
    }

    public List<MovieCharacter> getCharacters() {
        return List.copyOf(characters);
    }

    private static List<String> toList(JSONArray array) {

        List<String> values = new ArrayList<>();

        for (int i = 0; i < array.length(); i++) {
            values.add(array.getString(i));
        }

        return List.copyOf(values);
    }
}
