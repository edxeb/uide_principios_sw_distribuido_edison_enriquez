
package server;

import game.CharacterCatalog;
import game.GameSession;
import game.Leaderboard;
import org.json.JSONObject;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

public class Server {

    private static final int PORT = 8080;
    private static final Path IMG_DIR = Path.of("img");

    public static void main(String[] args) {

        int port = args.length > 0
                ? Integer.parseInt(args[0]) : PORT;

        try {

            CharacterCatalog catalog = new CharacterCatalog(
                    Path.of("data", "characters.json"));

            Leaderboard leaderboard = new Leaderboard(
                    Path.of("data", "leaderboard.json"));

            try (ServerSocket serverSocket = new ServerSocket(port)) {

                System.out.println("=== SERVIDOR TCP ===");
                System.out.println("Puerto: " + port);
                System.out.println("Personajes cargados: "
                        + catalog.getCharacters().size());

                while (true) {

                    Socket socket = serverSocket.accept();

                    System.out.println("Cliente conectado: "
                            + socket.getInetAddress().getHostAddress());

                    new Thread(() ->
                            handleClient(socket, catalog, leaderboard)
                    ).start();
                }
            }

        } catch (Exception e) {
            System.out.println("Error del servidor: "
                    + e.getMessage());
        }
    }

    private static void handleClient(
            Socket socket,
            CharacterCatalog catalog,
            Leaderboard leaderboard) {

        try (
                socket;

                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(
                                socket.getInputStream(),
                                StandardCharsets.UTF_8));

                PrintWriter writer = new PrintWriter(
                        new OutputStreamWriter(
                                socket.getOutputStream(),
                                StandardCharsets.UTF_8), true)
        ) {

            socket.setSoTimeout(120000);

            GameSession session = null;
            String playerName = "";
            boolean registered = false;

            String line;

            while ((line = reader.readLine()) != null) {

                String requestId = "";

                try {

                    JSONObject request = new JSONObject(line);

                    requestId = request.getString("requestId");
                    String type = request.getString("type");

                    JSONObject payload =
                            request.optJSONObject("payload");

                    if (payload == null) {
                        payload = new JSONObject();
                    }

                    if (!"status".equals(type)) {
                        System.out.println("Solicitud: " + type
                                + " [" + requestId + "]");
                    }

                    // Cerrar solamente la conexion del cliente
                    if ("quit".equals(type)) {

                        send(writer, "bye", requestId,
                                new JSONObject().put(
                                        "message", "Hasta pronto."));

                        break;
                    }

                    // Inicio de la primera partida
                    if ("hello".equals(type)) {

                        if (session != null) {

                            sendError(writer, requestId,
                                    "ALREADY_STARTED",
                                    "La partida ya fue iniciada.");

                            continue;
                        }

                        playerName = payload.optString("name").trim();

                        if (playerName.isEmpty()) {

                            sendError(writer, requestId,
                                    "INVALID_NAME",
                                    "Ingrese su nombre.");

                            continue;
                        }

                        session = new GameSession(catalog);
                        session.start();

                        sendState(writer, "welcome",
                                requestId, session,
                                "Bienvenido, " + playerName, true);

                        System.out.println(
                                "Partida iniciada: " + playerName);

                        continue;
                    }

                    if (session == null) {

                        sendError(writer, requestId,
                                "NOT_STARTED",
                                "Primero debe iniciar la partida.");

                        continue;
                    }

                    // Iniciar otra partida
                    if ("restart".equals(type)) {

                        if (!session.isFinished()) {

                            sendError(writer, requestId,
                                    "GAME_IN_PROGRESS",
                                    "La partida sigue activa.");

                            continue;
                        }

                        if (!registered) {
                            leaderboard.register(
                                    playerName, session.getScore());
                        }

                        session = new GameSession(catalog);
                        registered = false;
                        session.start();

                        sendState(writer, "welcome",
                                requestId, session,
                                "Nueva partida iniciada.", true);

                        System.out.println(
                                "Nueva partida: " + playerName);

                        continue;
                    }

                    // Verificar si la partida ya termino
                    if (session.isFinished()) {

                        if (!registered) {

                            leaderboard.register(
                                    playerName, session.getScore());

                            registered = true;

                            printResult(playerName, session);
                        }

                        sendResult(writer, requestId,
                                session, leaderboard);

                        continue;
                    }

                    // Procesar comandos del juego
                    switch (type) {

                        case "guess" -> {

                            GameSession.GuessResult result =
                                    session.guess(
                                            payload.optString("name"));

                            String message = switch (result) {

                                case CORRECT ->
                                        "Respuesta correcta.";

                                case INCORRECT ->
                                        "Respuesta incorrecta.";

                                case ALREADY_SOLVED ->
                                        "Esta frase ya fue acertada.";

                                case INVALID ->
                                        "Respuesta no valida.";
                            };

                            if (session.isFinished()) {

                                leaderboard.register(
                                        playerName, session.getScore());

                                registered = true;

                                printResult(playerName, session);

                                sendResult(writer, requestId,
                                        session, leaderboard);

                            } else {

                                sendState(writer, "guessResult",
                                        requestId, session,
                                        message, false);
                            }
                        }

                        case "more" -> {

                            if (session.more()) {

                                sendState(writer, "clue",
                                        requestId, session,
                                        "Nueva frase.", true);

                            } else if (session.isFinished()) {

                                leaderboard.register(
                                        playerName, session.getScore());

                                registered = true;

                                printResult(playerName, session);

                                sendResult(writer, requestId,
                                        session, leaderboard);

                            } else {

                                sendError(writer, requestId,
                                        "NO_MORE_HINTS",
                                        "No existen mas frases.");
                            }
                        }

                        case "next" -> {

                            session.next();

                            sendState(writer, "clue",
                                    requestId, session,
                                    "Nuevo personaje.", true);
                        }

                        case "status" -> {

                            sendState(writer, "status",
                                    requestId, session,
                                    "", false);
                        }

                        default -> sendError(writer, requestId,
                                "UNKNOWN_COMMAND",
                                "Comando no reconocido.");
                    }

                } catch (Exception e) {

                    System.out.println(
                            "Error de solicitud: " + e.getMessage());

                    sendError(writer, requestId,
                            "INVALID_REQUEST",
                            "No se pudo procesar la solicitud.");
                }
            }

        } catch (IOException e) {

            System.out.println("Conexion finalizada: "
                    + e.getMessage());

        } finally {

            System.out.println("Cliente desconectado.");
        }
    }

    private static JSONObject gameData(GameSession session) {

        return new JSONObject()
                .put("correctCount", session.getCorrectCount())
                .put("attempts", session.getAttempts())
                .put("score", session.getScore())
                .put("remainingSeconds",
                        session.getRemainingSeconds())
                .put("won", session.hasWon())
                .put("lost", session.hasLost());
    }

    private static void sendState(
            PrintWriter writer,
            String type,
            String requestId,
            GameSession session,
            String message,
            boolean includeImage) throws IOException {

        JSONObject payload = gameData(session);

        payload.put("message", message);
        payload.put("phrase", session.getCurrentPhrase());

        if (includeImage) {

            payload.put("image", encodeImage(
                    session.getCurrentCharacter().image()));

            payload.put("imageFormat", "jpg");
        }

        send(writer, type, requestId, payload);
    }

    private static void sendResult(
            PrintWriter writer,
            String requestId,
            GameSession session,
            Leaderboard leaderboard) throws IOException {

        boolean won = session.hasWon();

        JSONObject payload = gameData(session);

        payload.put("result", won ? "victory" : "defeat");

        payload.put("message", won
                ? "Felicidades! Has ganado la partida."
                : "Tiempo agotado. Has perdido la partida.");

        payload.put("image", encodeImage(
                won ? "victory.jpg" : "defeat.jpg"));

        payload.put("imageFormat", "jpg");

        payload.put("leaderboard",
                leaderboard.getRanking());

        send(writer, "gameOver", requestId, payload);
    }

    private static String encodeImage(String filename)
            throws IOException {

        return Base64.getEncoder().encodeToString(
                Files.readAllBytes(IMG_DIR.resolve(filename)));
    }

    private static void printResult(
            String playerName, GameSession session) {

        System.out.println("--------------------------");

        System.out.println("Jugador: " + playerName);

        System.out.println("Resultado: "
                + (session.hasWon() ? "VICTORIA" : "DERROTA"));

        System.out.println("Aciertos: "
                + session.getCorrectCount());

        System.out.println("Puntos: " + session.getScore());

        System.out.println("Tiempo restante: "
                + session.getRemainingSeconds() + " segundos");

        System.out.println("--------------------------");
    }

    private static void sendError(
            PrintWriter writer,
            String requestId,
            String code,
            String message) {

        JSONObject payload = new JSONObject()
                .put("code", code)
                .put("message", message);

        send(writer, "error", requestId, payload);
    }

    private static void send(
            PrintWriter writer,
            String type,
            String requestId,
            JSONObject payload) {

        JSONObject response = new JSONObject()
                .put("type", type)
                .put("requestId", requestId)
                .put("payload", payload);

        writer.println(response.toString());

        if (!"status".equals(type)) {

            System.out.println("Respuesta: " + type
                    + " [" + requestId + "]");
        }
    }
}
