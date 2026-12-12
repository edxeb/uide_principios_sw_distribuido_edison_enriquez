package example.grpcclient;

import com.google.protobuf.Empty;

import io.grpc.Channel;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;

import service.*;

import java.util.Scanner;
import java.util.concurrent.TimeUnit;

public class EchoClient {

    private final EchoGrpc.EchoBlockingStub echoStub;

    private final JokeGrpc.JokeBlockingStub jokeStub;

    private final RockPaperScissorsGrpc
        .RockPaperScissorsBlockingStub gameStub;

    private final WeatherGrpc.WeatherBlockingStub weatherStub;

    private final Scanner scanner;

    public EchoClient(Channel channel, Scanner scanner) {

        this.scanner = scanner;

        echoStub = EchoGrpc.newBlockingStub(channel);

        jokeStub = JokeGrpc.newBlockingStub(channel);

        gameStub =
            RockPaperScissorsGrpc.newBlockingStub(channel);

        weatherStub = WeatherGrpc.newBlockingStub(channel);
    }

    // ==================================================
    // SERVICIO ECHO
    // ==================================================

    private void echo(String message) {

        ClientRequest request = ClientRequest.newBuilder()
            .setMessage(message)
            .build();

        ServerResponse response = echoStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .parrot(request);

        System.out.println(
            "Respuesta del servidor: " + response.getMessage()
        );
    }

    // ==================================================
    // SERVICIO JOKE
    // ==================================================

    private void getJokes(int number) {

        JokeReq request = JokeReq.newBuilder()
            .setNumber(number)
            .build();

        JokeRes response = jokeStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .getJoke(request);

        System.out.println("\nChistes recibidos:");

        for (String joke : response.getJokeList()) {

            System.out.println(" - " + joke);
        }
    }

    private void setJoke(String joke) {

        JokeSetReq request = JokeSetReq.newBuilder()
            .setJoke(joke)
            .build();

        JokeSetRes response = jokeStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .setJoke(request);

        System.out.println(
            response.getOk()
                ? "Chiste registrado correctamente."
                : "No se pudo registrar el chiste."
        );
    }

    // ==================================================
    // SERVICIO ROCK PAPER SCISSORS
    // ==================================================

    private void playGame() {

        System.out.println();
        System.out.println("========================================");
        System.out.println("        PIEDRA, PAPEL O TIJERA");
        System.out.println("========================================");

        String name = readText("Nombre del jugador: ");

        System.out.println("1. Piedra");
        System.out.println("2. Papel");
        System.out.println("3. Tijera");

        int option = readInt(
            "Selecciona tu jugada: ",
            1,
            3
        );

        PlayReq.Played move = switch (option) {

            case 1 -> PlayReq.Played.ROCK;

            case 2 -> PlayReq.Played.PAPER;

            default -> PlayReq.Played.SCISSORS;
        };

        PlayReq request = PlayReq.newBuilder()
            .setName(name)
            .setPlay(move)
            .build();

        PlayRes response = gameStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .play(request);

        if (response.getIsSuccess()) {

            System.out.println("\nResultado de la partida:");

            System.out.println(response.getMessage());

        } else {

            System.out.println(
                "Error: " + response.getError()
            );
        }
    }

    private void showLeaderboard() {

        LeaderboardRes response = gameStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .leaderboard(Empty.getDefaultInstance());

        if (!response.getIsSuccess()) {

            System.out.println(
                "Error: " + response.getError()
            );

            return;
        }

        System.out.println();
        System.out.println("========================================");
        System.out.println("       CLASIFICACION DE JUGADORES");
        System.out.println("========================================");

        if (response.getLeaderboardCount() == 0) {

            System.out.println(
                "No existen partidas registradas."
            );

            return;
        }

        System.out.printf(
            "%-6s %-18s %-10s %-10s%n",
            "Puesto",
            "Jugador",
            "Victorias",
            "Derrotas"
        );

        System.out.println(
            "------------------------------------------------"
        );

        for (LeaderboardEntry player
                : response.getLeaderboardList()) {

            System.out.printf(
                "%-6d %-18s %-10d %-10d%n",
                player.getRank(),
                player.getName(),
                player.getWins(),
                player.getLost()
            );
        }
    }

    // ==================================================
    // SERVICIO WEATHER
    // ==================================================

    private void weatherByCity() {

        String city = readText("Nombre de la ciudad: ");

        WeatherCityRequest request =
            WeatherCityRequest.newBuilder()
                .setCityName(city)
                .build();

        WeatherResponse response = weatherStub
            .withDeadlineAfter(12, TimeUnit.SECONDS)
            .inCity(request);

        System.out.println("\nCiudad: " + city);

        showWeatherResponse(response);
    }

    private void weatherByCoordinates() {

        double latitude = readDouble(
            "Latitud (-90 a 90): ",
            -90,
            90
        );

        double longitude = readDouble(
            "Longitud (-180 a 180): ",
            -180,
            180
        );

        WeatherCoordinateRequest request =
            WeatherCoordinateRequest.newBuilder()
                .setLatitude(latitude)
                .setLongitude(longitude)
                .build();

        WeatherResponse response = weatherStub
            .withDeadlineAfter(12, TimeUnit.SECONDS)
            .atCoordinates(request);

        System.out.println(
            "\nCoordenadas: "
            + latitude + ", " + longitude
        );

        showWeatherResponse(response);
    }

    private void listCities() {

        CitiesResponse response = weatherStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .listCities(Empty.getDefaultInstance());

        if (!response.getIsSuccess()) {

            System.out.println(
                "Error: " + response.getError()
            );

            return;
        }

        System.out.println();
        System.out.println("========================================");
        System.out.println("         CIUDADES DISPONIBLES");
        System.out.println("========================================");

        int index = 1;

        for (String city : response.getCityNameList()) {

            System.out.println(index++ + ". " + city);
        }
    }

    private void showWeatherResponse(WeatherResponse response) {

        if (!response.getIsSuccess()) {

            System.out.println(
                "Error meteorologico: " + response.getError()
            );

            return;
        }

        double fahrenheit = response.getCurrentTemp();

        double celsius = (fahrenheit - 32) * 5.0 / 9.0;

        System.out.println("========================================");
        System.out.println("         INFORMACION METEOROLOGICA");
        System.out.println("========================================");

        System.out.printf(
            "Temperatura actual: %.2f F / %.2f C%n",
            fahrenheit,
            celsius
        );

        System.out.println(
            "Condiciones: " + response.getCurrentConditions()
        );

        System.out.println("\nPronostico de temperaturas maximas:");

        for (int i = 0; i < response.getDailyHighsCount(); i++) {

            double maximumF = response.getDailyHighs(i);

            double maximumC = (maximumF - 32) * 5.0 / 9.0;

            String day = i == 0 ? "Hoy" : "Dia +" + i;

            System.out.printf(
                "%-8s %.2f F / %.2f C%n",
                day,
                maximumF,
                maximumC
            );
        }

        System.out.println("----------------------------------------");
        System.out.println("Fuente meteorologica: Open-Meteo");
        System.out.println("========================================");
    }

    // ==================================================
    // VALIDACION DE ENTRADAS
    // ==================================================

    private int readInt(String message, int min, int max) {

        while (true) {

            System.out.print(message);

            if (!scanner.hasNextLine()) {

                throw new IllegalStateException(
                    "Entrada finalizada."
                );
            }

            String input = scanner.nextLine().trim();

            try {

                int value = Integer.parseInt(input);

                if (value >= min && value <= max) {

                    return value;
                }

                System.out.println(
                    "Ingresa un numero entre "
                    + min + " y " + max + "."
                );

            } catch (NumberFormatException e) {

                System.out.println(
                    "Entrada invalida. Ingresa un numero."
                );
            }
        }
    }

    private double readDouble(
            String message,
            double min,
            double max) {

        while (true) {

            System.out.print(message);

            if (!scanner.hasNextLine()) {

                throw new IllegalStateException(
                    "Entrada finalizada."
                );
            }

            String input = scanner.nextLine()
                .trim()
                .replace(',', '.');

            try {

                double value = Double.parseDouble(input);

                if (Double.isFinite(value)
                        && value >= min
                        && value <= max) {

                    return value;
                }

                System.out.println(
                    "Valor fuera del rango permitido: "
                    + min + " a " + max
                );

            } catch (NumberFormatException e) {

                System.out.println(
                    "Entrada invalida. Ingresa un valor numerico."
                );
            }
        }
    }

    private String readText(String message) {

        while (true) {

            System.out.print(message);

            if (!scanner.hasNextLine()) {

                throw new IllegalStateException(
                    "Entrada finalizada."
                );
            }

            String value = scanner.nextLine().trim();

            if (!value.isEmpty()) {

                return value;
            }

            System.out.println(
                "El campo no puede estar vacio."
            );
        }
    }

    // ==================================================
    // MENU PRINCIPAL
    // ==================================================

    private void showMenu() {

        while (true) {

            System.out.println();
            System.out.println("========================================");
            System.out.println("     CLIENTE DE SERVICIOS gRPC");
            System.out.println("========================================");
            System.out.println("1. Echo - Enviar mensaje");
            System.out.println("2. Joke - Consultar chistes");
            System.out.println("3. Joke - Agregar chiste");
            System.out.println("4. RockPaperScissors - Jugar");
            System.out.println("5. RockPaperScissors - Clasificacion");
            System.out.println("6. Weather - Consultar por ciudad");
            System.out.println("7. Weather - Consultar coordenadas");
            System.out.println("8. Weather - Listar ciudades");
            System.out.println("0. Salir");
            System.out.println("========================================");

            int option = readInt(
                "Selecciona una opcion: ",
                0,
                8
            );

            if (option == 0) {

                System.out.println("Cliente finalizado.");

                return;
            }

            try {

                switch (option) {

                    case 1 -> echo(
                        readText("Ingresa un mensaje: ")
                    );

                    case 2 -> getJokes(
                        readInt(
                            "Cantidad de chistes: ",
                            1,
                            100
                        )
                    );

                    case 3 -> setJoke(
                        readText("Ingresa un chiste: ")
                    );

                    case 4 -> playGame();

                    case 5 -> showLeaderboard();

                    case 6 -> weatherByCity();

                    case 7 -> weatherByCoordinates();

                    case 8 -> listCities();

                    default -> System.out.println(
                        "Opcion invalida."
                    );
                }

            } catch (StatusRuntimeException e) {

                System.err.println(
                    "Error de comunicacion gRPC: "
                    + e.getStatus().getCode()
                );

                System.err.println(
                    "Comprueba que el servidor este disponible."
                );
            }
        }
    }

    // ==================================================
    // EJECUCION DEL CLIENTE
    // ==================================================

    public static void main(String[] args) {

        if (args.length != 6) {

            System.err.println(
                "Cantidad de argumentos incorrecta."
            );

            return;
        }

        ManagedChannel channel = null;

        try (Scanner scanner = new Scanner(System.in)) {

            String host = args[0];

            int port = Integer.parseInt(args[1]);

            boolean registryEnabled =
                Boolean.parseBoolean(args[5]);

            if (port < 1 || port > 65535) {

                System.err.println("Puerto invalido.");

                return;
            }

            if (registryEnabled) {

                System.out.println(
                    "El descubrimiento mediante Registry "
                    + "se incorporara en la Tarea 3."
                );

                return;
            }

            channel = ManagedChannelBuilder
                .forAddress(host, port)
                .usePlaintext()
                .build();

            System.out.println();
            System.out.println("Modo: Conexion directa");
            System.out.println("Servidor: " + host + ":" + port);
            System.out.println("Registry: DESACTIVADO");

            EchoClient client = new EchoClient(
                channel,
                scanner
            );

            client.showMenu();

        } catch (NumberFormatException e) {

            System.err.println(
                "El puerto debe ser numerico."
            );

        } catch (IllegalStateException e) {

            System.out.println("Cliente finalizado.");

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
    }
}