package example.grpcclient;

import com.google.protobuf.Empty;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;

import service.*;

import java.util.concurrent.TimeUnit;

public class AutoClient {

    private final EchoGrpc.EchoBlockingStub echoStub;

    private final JokeGrpc.JokeBlockingStub jokeStub;

    private final RockPaperScissorsGrpc
        .RockPaperScissorsBlockingStub gameStub;

    private final WeatherGrpc.WeatherBlockingStub weatherStub;

    private int successful = 0;
    private int failed = 0;

    public AutoClient(ManagedChannel channel) {

        echoStub = EchoGrpc.newBlockingStub(channel);

        jokeStub = JokeGrpc.newBlockingStub(channel);

        gameStub =
            RockPaperScissorsGrpc.newBlockingStub(channel);

        weatherStub = WeatherGrpc.newBlockingStub(channel);
    }

    // Ejecutar una prueba sin interrumpir las restantes
    private void runTest(String name, Runnable action) {

        System.out.println();
        System.out.println("----------------------------------------");
        System.out.println("PRUEBA: " + name);
        System.out.println("----------------------------------------");

        try {

            action.run();

            successful++;

            System.out.println("[OK] Prueba exitosa.");

        } catch (StatusRuntimeException e) {

            failed++;

            System.out.println(
                "[ERROR] Comunicacion gRPC: "
                + e.getStatus().getCode()
            );

        } catch (RuntimeException e) {

            failed++;

            System.out.println(
                "[ERROR] " + e.getMessage()
            );
        }
    }

    // Validar las respuestas de los servicios
    private void require(boolean condition, String message) {

        if (!condition) {

            throw new IllegalStateException(message);
        }
    }

    // Prueba del servicio Echo
    private void testEcho() {

        String message = "Prueba automatica gRPC";

        System.out.println("Solicitud: " + message);

        ClientRequest request = ClientRequest.newBuilder()
            .setMessage(message)
            .build();

        ServerResponse response = echoStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .parrot(request);

        System.out.println(
            "Respuesta: " + response.getMessage()
        );

        require(
            message.equals(response.getMessage()),
            "La respuesta Echo no coincide."
        );
    }

    // Prueba de registro de chistes
    private void testSetJoke() {

        String joke =
            "Un programador siempre encuentra una solucion.";

        System.out.println("Chiste enviado: " + joke);

        JokeSetReq request = JokeSetReq.newBuilder()
            .setJoke(joke)
            .build();

        JokeSetRes response = jokeStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .setJoke(request);

        require(
            response.getOk(),
            "No se pudo registrar el chiste."
        );

        System.out.println("Chiste registrado correctamente.");
    }

    // Prueba de consulta de chistes
    private void testGetJokes() {

        JokeReq request = JokeReq.newBuilder()
            .setNumber(2)
            .build();

        System.out.println("Cantidad solicitada: 2");

        JokeRes response = jokeStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .getJoke(request);

        require(
            response.getJokeCount() > 0,
            "No se recibieron chistes."
        );

        for (String joke : response.getJokeList()) {

            System.out.println(" - " + joke);
        }
    }

    // Prueba de piedra, papel o tijera
    private void testGame() {

        PlayReq request = PlayReq.newBuilder()
            .setName("JugadorAutomatico")
            .setPlay(PlayReq.Played.ROCK)
            .build();

        System.out.println("Jugador: JugadorAutomatico");
        System.out.println("Jugada: Piedra");

        PlayRes response = gameStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .play(request);

        require(
            response.getIsSuccess(),
            response.getError()
        );

        System.out.println(response.getMessage());
    }

    // Prueba de clasificacion
    private void testLeaderboard() {

        LeaderboardRes response = gameStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .leaderboard(Empty.getDefaultInstance());

        require(
            response.getIsSuccess(),
            response.getError()
        );

        require(
            response.getLeaderboardList().stream()
                .anyMatch(player ->
                    player.getName().equals("JugadorAutomatico")
                ),
            "No aparece el jugador automatico."
        );

        System.out.printf(
            "%-6s %-22s %-10s %-10s%n",
            "Puesto",
            "Jugador",
            "Victorias",
            "Derrotas"
        );

        for (LeaderboardEntry player
                : response.getLeaderboardList()) {

            System.out.printf(
                "%-6d %-22s %-10d %-10d%n",
                player.getRank(),
                player.getName(),
                player.getWins(),
                player.getLost()
            );
        }
    }

    // Prueba de ciudades disponibles
    private void testListCities() {

        CitiesResponse response = weatherStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .listCities(Empty.getDefaultInstance());

        require(
            response.getIsSuccess(),
            response.getError()
        );

        require(
            response.getCityNameCount() > 0,
            "No se recibieron ciudades."
        );

        for (String city : response.getCityNameList()) {

            System.out.println(" - " + city);
        }
    }

    // Prueba meteorologica por ciudad
    private void testWeatherCity() {

        System.out.println("Ciudad solicitada: Quito");

        WeatherCityRequest request =
            WeatherCityRequest.newBuilder()
                .setCityName("Quito")
                .build();

        WeatherResponse response = weatherStub
            .withDeadlineAfter(12, TimeUnit.SECONDS)
            .inCity(request);

        showWeather(response);
    }

    // Prueba meteorologica por coordenadas
    private void testWeatherCoordinates() {

        double latitude = -2.1709;

        double longitude = -79.9224;

        System.out.println("Latitud: " + latitude);

        System.out.println("Longitud: " + longitude);

        WeatherCoordinateRequest request =
            WeatherCoordinateRequest.newBuilder()
                .setLatitude(latitude)
                .setLongitude(longitude)
                .build();

        WeatherResponse response = weatherStub
            .withDeadlineAfter(12, TimeUnit.SECONDS)
            .atCoordinates(request);

        showWeather(response);
    }

    // Mostrar y validar la respuesta meteorologica
    private void showWeather(WeatherResponse response) {

        require(
            response.getIsSuccess(),
            response.getError()
        );

        require(
            response.getDailyHighsCount() == 5,
            "Pronostico incompleto."
        );

        double fahrenheit = response.getCurrentTemp();

        double celsius = (fahrenheit - 32) * 5.0 / 9.0;

        System.out.printf(
            "Temperatura actual: %.2f F / %.2f C%n",
            fahrenheit,
            celsius
        );

        System.out.println(
            "Condiciones: " + response.getCurrentConditions()
        );

        System.out.println("Pronostico:");

        for (int i = 0; i < response.getDailyHighsCount(); i++) {

            double maximumF = response.getDailyHighs(i);

            double maximumC =
                (maximumF - 32) * 5.0 / 9.0;

            String day = i == 0 ? "Hoy" : "Dia +" + i;

            System.out.printf(
                "%-8s %.2f F / %.2f C%n",
                day,
                maximumF,
                maximumC
            );
        }

        System.out.println("Fuente: Open-Meteo");
    }

    // Ejecutar todos los servicios implementados
    public boolean runAll() {

        System.out.println();
        System.out.println("========================================");
        System.out.println("       MODO AUTOMATICO gRPC");
        System.out.println("========================================");
        System.out.println("Registry: DESACTIVADO");
        System.out.println("Pruebas programadas: 8");
        System.out.println("Sin intervencion del usuario.");

        runTest("Echo - parrot", this::testEcho);

        runTest("Joke - setJoke", this::testSetJoke);

        runTest("Joke - getJoke", this::testGetJokes);

        runTest(
            "RockPaperScissors - play",
            this::testGame
        );

        runTest(
            "RockPaperScissors - leaderboard",
            this::testLeaderboard
        );

        runTest(
            "Weather - listCities",
            this::testListCities
        );

        runTest(
            "Weather - inCity",
            this::testWeatherCity
        );

        runTest(
            "Weather - atCoordinates",
            this::testWeatherCoordinates
        );

        System.out.println();
        System.out.println("========================================");
        System.out.println("       RESUMEN DE PRUEBAS");
        System.out.println("========================================");

        System.out.println(
            "Total ejecutadas: " + (successful + failed)
        );

        System.out.println(
            "Pruebas exitosas: " + successful
        );

        System.out.println(
            "Pruebas fallidas: " + failed
        );

        System.out.println("----------------------------------------");

        System.out.println(
            failed == 0
                ? "RESULTADO: TODAS LAS PRUEBAS EXITOSAS"
                : "RESULTADO: EXISTEN PRUEBAS FALLIDAS"
        );

        System.out.println("========================================");

        return failed == 0;
    }

    public static void main(String[] args) {

        if (args.length != 6) {

            System.err.println("Argumentos incorrectos.");

            System.exit(1);
        }

        ManagedChannel channel = null;

        boolean completed = false;

        try {

            String host = args[0];

            int port = Integer.parseInt(args[1]);

            boolean registryEnabled =
                Boolean.parseBoolean(args[5]);

            if (port < 1 || port > 65535) {

                throw new IllegalArgumentException(
                    "Puerto invalido."
                );
            }

            if (registryEnabled) {

                throw new IllegalArgumentException(
                    "El modo automatico requiere regOn=false."
                );
            }

            channel = ManagedChannelBuilder
                .forAddress(host, port)
                .usePlaintext()
                .build();

            System.out.println(
                "Servidor: " + host + ":" + port
            );

            AutoClient client = new AutoClient(channel);

            completed = client.runAll();

        } catch (RuntimeException e) {

            System.err.println(
                "Error: " + e.getMessage()
            );

        } finally {

            if (channel != null) {

                channel.shutdownNow();

                try {

                    channel.awaitTermination(
                        5,
                        TimeUnit.SECONDS
                    );

                } catch (InterruptedException e) {

                    Thread.currentThread().interrupt();
                }
            }
        }

        if (!completed) {

            System.exit(1);
        }
    }
}