package example.grpcclient;

import com.google.protobuf.Empty;
import io.grpc.stub.StreamObserver;
import service.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class RockPaperScissorsImpl
        extends RockPaperScissorsGrpc.RockPaperScissorsImplBase {

    // Estadisticas almacenadas por jugador
    private static class PlayerStats {
        int wins;
        int losses;
    }

    private final Map<String, PlayerStats> players = new HashMap<>();

    private final PlayReq.Played[] moves = {
        PlayReq.Played.ROCK,
        PlayReq.Played.PAPER,
        PlayReq.Played.SCISSORS
    };

    @Override
    public synchronized void play(
            PlayReq request,
            StreamObserver<PlayRes> responseObserver) {

        String name = request.getName().trim();
        PlayReq.Played playerMove = request.getPlay();

        // Validacion del nombre
        if (name.isEmpty()) {
            sendPlayResponse(
                responseObserver,
                PlayRes.newBuilder()
                    .setIsSuccess(false)
                    .setError("El nombre del jugador es obligatorio.")
                    .build()
            );
            return;
        }

        // Validacion de la jugada
        if (playerMove == PlayReq.Played.UNRECOGNIZED) {
            sendPlayResponse(
                responseObserver,
                PlayRes.newBuilder()
                    .setIsSuccess(false)
                    .setError("La jugada seleccionada no es valida.")
                    .build()
            );
            return;
        }

        // Seleccion aleatoria del servidor
        PlayReq.Played serverMove =
            moves[ThreadLocalRandom.current().nextInt(moves.length)];

        PlayerStats stats = players.computeIfAbsent(
            name,
            key -> new PlayerStats()
        );

        boolean draw = playerMove == serverMove;

        boolean win =
            (playerMove == PlayReq.Played.ROCK
                && serverMove == PlayReq.Played.SCISSORS)
            ||
            (playerMove == PlayReq.Played.PAPER
                && serverMove == PlayReq.Played.ROCK)
            ||
            (playerMove == PlayReq.Played.SCISSORS
                && serverMove == PlayReq.Played.PAPER);

        String result;

        if (draw) {
            result = "EMPATE";
        } else if (win) {
            stats.wins++;
            result = "VICTORIA";
        } else {
            stats.losses++;
            result = "DERROTA";
        }

        String message =
            "Jugador: " + translateMove(playerMove)
            + " | Servidor: " + translateMove(serverMove)
            + " | Resultado: " + result;

        System.out.println(
            "[RockPaperScissors] " + name + " | " + message
        );

        PlayRes response = PlayRes.newBuilder()
            .setIsSuccess(true)
            .setWin(win)
            .setMessage(message)
            .build();

        sendPlayResponse(responseObserver, response);
    }

    @Override
    public synchronized void leaderboard(
            Empty request,
            StreamObserver<LeaderboardRes> responseObserver) {

        List<Map.Entry<String, PlayerStats>> ranking =
            new ArrayList<>(players.entrySet());

        // Ordenar por victorias, derrotas y nombre
        ranking.sort(
            Comparator
                .<Map.Entry<String, PlayerStats>>comparingInt(
                    entry -> entry.getValue().wins
                )
                .reversed()
                .thenComparingInt(
                    entry -> entry.getValue().losses
                )
                .thenComparing(Map.Entry::getKey)
        );

        LeaderboardRes.Builder response =
            LeaderboardRes.newBuilder()
                .setIsSuccess(true);

        int rank = 1;

        for (Map.Entry<String, PlayerStats> entry : ranking) {

            LeaderboardEntry player = LeaderboardEntry.newBuilder()
                .setName(entry.getKey())
                .setRank(rank++)
                .setWins(entry.getValue().wins)
                .setLost(entry.getValue().losses)
                .build();

            response.addLeaderboard(player);
        }

        System.out.println(
            "[RockPaperScissors] Clasificacion consultada."
        );

        responseObserver.onNext(response.build());
        responseObserver.onCompleted();
    }

    private void sendPlayResponse(
            StreamObserver<PlayRes> observer,
            PlayRes response) {

        observer.onNext(response);
        observer.onCompleted();
    }

    private String translateMove(PlayReq.Played move) {

        switch (move) {
            case ROCK:
                return "Piedra";

            case PAPER:
                return "Papel";

            case SCISSORS:
                return "Tijera";

            default:
                return "Desconocido";
        }
    }
}