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

    private final Scanner scanner;

    public EchoClient(Channel channel, Scanner scanner) {

        this.scanner = scanner;

        echoStub = EchoGrpc.newBlockingStub(channel);
        jokeStub = JokeGrpc.newBlockingStub(channel);

        gameStub =
            RockPaperScissorsGrpc.newBlockingStub(channel);
    }

    // Servicio Echo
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

    // Consultar chistes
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

    // Agregar un chiste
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

    // Jugar piedra, papel o tijera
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

        PlayReq.Played move;

        switch (option) {

            case 1:
                move = PlayReq.Played.ROCK;
                break;

            case 2:
                move = PlayReq.Played.PAPER;
                break;

            default:
                move = PlayReq.Played.SCISSORS;
        }

        PlayReq request = PlayReq.newBuilder()
            .setName(name)
            .setPlay(move)
            .build();

        PlayRes response = gameStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .play(request);

        if (response.getIsSuccess()) {

            System.out.println();
            System.out.println("Resultado de la partida:");
            System.out.println(response.getMessage());

        } else {

            System.out.println(
                "Error: " + response.getError()
            );
        }
    }

    // Consultar clasificacion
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

            System.out.println("No existen partidas registradas.");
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

    // Validacion de numeros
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

    // Validacion de texto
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

    // Menu principal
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
            System.out.println("0. Salir");
            System.out.println("========================================");

            int option = readInt(
                "Selecciona una opcion: ",
                0,
                5
            );

            if (option == 0) {

                System.out.println("Cliente finalizado.");
                return;
            }

            try {

                switch (option) {

                    case 1:
                        echo(
                            readText("Ingresa un mensaje: ")
                        );
                        break;

                    case 2:
                        getJokes(
                            readInt(
                                "Cantidad de chistes: ",
                                1,
                                100
                            )
                        );
                        break;

                    case 3:
                        setJoke(
                            readText("Ingresa un chiste: ")
                        );
                        break;

                    case 4:
                        playGame();
                        break;

                    case 5:
                        showLeaderboard();
                        break;

                    default:
                        System.out.println("Opcion invalida.");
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

            System.err.println("El puerto debe ser numerico.");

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