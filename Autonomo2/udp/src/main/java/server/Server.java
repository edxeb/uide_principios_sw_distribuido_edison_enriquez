
package server;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.Base64;
import java.util.Locale;

public class Server {

    private static final int PORT = 8080;
    private static final int BUFFER_SIZE = 65507;

    public static void main(String[] args) {

        int port = args.length > 0
                ? Integer.parseInt(args[0]) : PORT;

        try {

            JSONArray catalog = new JSONArray(
                    Files.readString(
                            Path.of("data", "characters.json"),
                            StandardCharsets.UTF_8));

            try (DatagramSocket socket = new DatagramSocket(port)) {

                System.out.println("=== SERVIDOR UDP ===");
                System.out.println("Puerto: " + port);
                System.out.println("Personajes cargados: "
                        + catalog.length());

                while (true) {

                    byte[] buffer = new byte[BUFFER_SIZE];

                    DatagramPacket packet =
                            new DatagramPacket(buffer, buffer.length);

                    socket.receive(packet);

                    String message = new String(
                            packet.getData(),
                            packet.getOffset(),
                            packet.getLength(),
                            StandardCharsets.UTF_8);

                    String requestId = "";
                    JSONObject response;

                    try {

                        JSONObject request =
                                new JSONObject(message);

                        requestId =
                                request.getString("requestId");

                        String type = request.getString("type");

                        if (!"imageRequest".equals(type)) {

                            response = error(requestId,
                                    "UNKNOWN_COMMAND",
                                    "Comando no reconocido.");

                        } else {

                            String name = request
                                    .getJSONObject("payload")
                                    .getString("name").trim();

                            System.out.println("Cliente: "
                                    + packet.getAddress()
                                            .getHostAddress());

                            System.out.println("Personaje solicitado: "
                                    + name);

                            JSONObject character =
                                    findCharacter(catalog, name);

                            if (character == null) {

                                response = error(requestId,
                                        "CHARACTER_NOT_FOUND",
                                        "Personaje no encontrado.");

                            } else {

                                byte[] image = Files.readAllBytes(
                                        Path.of("img",
                                                character.getString("image")));

                                JSONObject payload = new JSONObject()
                                        .put("name",
                                                character.getString("name"))
                                        .put("imageFormat", "jpg")
                                        .put("image",
                                                Base64.getEncoder()
                                                        .encodeToString(image));

                                response = new JSONObject()
                                        .put("type", "imageResponse")
                                        .put("requestId", requestId)
                                        .put("payload", payload);
                            }
                        }

                    } catch (Exception e) {

                        response = error(requestId,
                                "INVALID_REQUEST",
                                "No se pudo procesar la solicitud.");
                    }

                    byte[] data = response.toString()
                            .getBytes(StandardCharsets.UTF_8);

                    if (data.length > BUFFER_SIZE) {

                        response = error(requestId,
                                "IMAGE_TOO_LARGE",
                                "La imagen supera el limite UDP.");

                        data = response.toString()
                                .getBytes(StandardCharsets.UTF_8);
                    }

                    DatagramPacket reply = new DatagramPacket(
                            data,
                            data.length,
                            packet.getAddress(),
                            packet.getPort());

                    socket.send(reply);

                    System.out.println("Respuesta: "
                            + response.getString("type"));

                    System.out.println("Bytes enviados: "
                            + data.length);

                    System.out.println("------------------------");
                }
            }

        } catch (Exception e) {

            System.out.println("Error del servidor UDP: "
                    + e.getMessage());
        }
    }

    private static JSONObject findCharacter(
            JSONArray catalog, String name) {

        String answer = normalize(name);

        for (int i = 0; i < catalog.length(); i++) {

            JSONObject character = catalog.getJSONObject(i);

            if (normalize(character.getString("name"))
                    .equals(answer)) {

                return character;
            }

            JSONArray aliases = character.getJSONArray("aliases");

            for (int j = 0; j < aliases.length(); j++) {

                if (normalize(aliases.getString(j))
                        .equals(answer)) {

                    return character;
                }
            }
        }

        return null;
    }

    private static String normalize(String text) {

        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private static JSONObject error(
            String requestId, String code, String message) {

        return new JSONObject()
                .put("type", "error")
                .put("requestId", requestId)
                .put("payload", new JSONObject()
                        .put("code", code)
                        .put("message", message));
    }
}
