package example.grpcclient;

import com.google.protobuf.Empty;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;

import service.*;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

public class AutoClient {

    private final EchoGrpc.EchoBlockingStub echoStub;

    private final JokeGrpc.JokeBlockingStub jokeStub;

    private final RockPaperScissorsGrpc
        .RockPaperScissorsBlockingStub gameStub;

    private final WeatherGrpc.WeatherBlockingStub weatherStub;

    private final TaskManagerGrpc
        .TaskManagerBlockingStub taskStub;

    private int successful = 0;
    private int failed = 0;

    private final String taskId =
        UUID.randomUUID().toString();

    private final String taskTitle =
        "Validar sistema distribuido";

    private final String taskDescription =
        "Comprobar las operaciones automaticas mediante gRPC.";

    private TaskItem createdTask;

    public AutoClient(ManagedChannel channel) {

        echoStub = EchoGrpc.newBlockingStub(channel);

        jokeStub = JokeGrpc.newBlockingStub(channel);

        gameStub =
            RockPaperScissorsGrpc.newBlockingStub(channel);

        weatherStub = WeatherGrpc.newBlockingStub(channel);

        taskStub = TaskManagerGrpc.newBlockingStub(channel);
    }

    // ==================================================
    // CONTROL DE PRUEBAS
    // ==================================================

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

    private void require(boolean condition, String message) {

        if (!condition) {

            throw new IllegalStateException(message);
        }
    }

    // ==================================================
    // SERVICIO ECHO
    // ==================================================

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

    // ==================================================
    // SERVICIO JOKE
    // ==================================================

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

        System.out.println(
            "Chiste registrado correctamente."
        );
    }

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

    // ==================================================
    // SERVICIO ROCK PAPER SCISSORS
    // ==================================================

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

    // ==================================================
    // SERVICIO WEATHER
    // ==================================================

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

    // ==================================================
    // SERVICIO TASK MANAGER
    // ==================================================

    private void testCreateTask() {

        TaskCreateRequest request =
            TaskCreateRequest.newBuilder()
                .setRequestId(taskId)
                .setTitle(taskTitle)
                .setDescription(taskDescription)
                .build();

        System.out.println("Titulo: " + taskTitle);

        System.out.println(
            "Descripcion: " + taskDescription
        );

        TaskReply response = taskStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .createTask(request);

        require(
            response.getIsSuccess(),
            response.getError()
        );

        require(
            response.hasTask(),
            "No se recibieron los datos de la tarea."
        );

        createdTask = response.getTask();

        require(
            taskId.equals(createdTask.getId()),
            "El identificador no coincide."
        );

        require(
            taskTitle.equals(createdTask.getTitle()),
            "El titulo no coincide."
        );

        require(
            taskDescription.equals(createdTask.getDescription()),
            "La descripcion no coincide."
        );

        require(
            !createdTask.getCompleted(),
            "La tarea nueva debe estar pendiente."
        );

        showTask(createdTask);

        // Repetir exactamente la misma solicitud
        System.out.println();
        System.out.println(
            "Verificando idempotencia de creacion..."
        );

        TaskReply repeated = taskStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .createTask(request);

        require(
            repeated.getIsSuccess(),
            repeated.getError()
        );

        require(
            repeated.hasTask()
                && repeated.getTask().equals(createdTask),
            "La solicitud repetida devolvio una tarea diferente."
        );

        System.out.println(
            "[OK] Idempotencia: mismo ID y datos de creacion."
        );
    }

    private void testGetTask() {

        require(
            createdTask != null,
            "La tarea de prueba no fue creada."
        );

        TaskIdRequest request =
            TaskIdRequest.newBuilder()
                .setId(taskId)
                .build();

        System.out.println("ID consultado: " + taskId);

        TaskReply response = taskStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .getTask(request);

        require(
            response.getIsSuccess(),
            response.getError()
        );

        require(
            response.hasTask()
                && response.getTask().equals(createdTask),
            "Los datos recuperados no coinciden."
        );

        showTask(response.getTask());
    }

    private void testListTasks() {

        TaskListReply allTasks =
            requestTaskList(TaskFilter.ALL);

        require(
            allTasks.getTotal() == allTasks.getTasksCount(),
            "El total de tareas no coincide."
        );

        long occurrences = allTasks.getTasksList()
            .stream()
            .filter(task -> task.getId().equals(taskId))
            .count();

        require(
            occurrences == 1,
            "La tarea no existe o fue duplicada."
        );

        System.out.println(
            "Total de tareas: " + allTasks.getTotal()
        );

        System.out.println(
            "[OK] No existen duplicados de la tarea de prueba."
        );

        TaskListReply pendingTasks =
            requestTaskList(TaskFilter.PENDING);

        require(
            pendingTasks.getTasksList().stream()
                .noneMatch(TaskItem::getCompleted),
            "El filtro PENDING devolvio tareas completadas."
        );

        require(
            containsTask(pendingTasks, taskId),
            "La tarea no aparece entre las pendientes."
        );

        TaskListReply completedTasks =
            requestTaskList(TaskFilter.COMPLETED);

        require(
            completedTasks.getTasksList().stream()
                .allMatch(TaskItem::getCompleted),
            "El filtro COMPLETED devolvio tareas pendientes."
        );

        require(
            !containsTask(completedTasks, taskId),
            "La tarea pendiente aparece como completada."
        );

        System.out.println(
            "Pendientes: " + pendingTasks.getTotal()
        );

        System.out.println(
            "Completadas: " + completedTasks.getTotal()
        );

        System.out.println(
            "[OK] Filtros ALL, PENDING y COMPLETED correctos."
        );
    }

    private void testCompleteTask() {

        TaskIdRequest request =
            TaskIdRequest.newBuilder()
                .setId(taskId)
                .build();

        System.out.println("ID de tarea: " + taskId);

        TaskCompleteReply response = taskStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .completeTask(request);

        require(
            response.getIsSuccess(),
            response.getError()
        );

        require(
            taskId.equals(response.getId()),
            "El identificador de la tarea no coincide."
        );

        require(
            !response.getCompletedAt().isEmpty(),
            "No se registro la fecha de finalizacion."
        );

        System.out.println(response.getMessage());

        System.out.println(
            "Fecha de finalizacion: "
            + response.getCompletedAt()
        );

        // Verificar idempotencia de finalizacion
        TaskCompleteReply repeated = taskStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .completeTask(request);

        require(
            repeated.getIsSuccess(),
            repeated.getError()
        );

        require(
            response.getCompletedAt()
                .equals(repeated.getCompletedAt()),
            "Se modifico la fecha de finalizacion."
        );

        System.out.println(
            "[OK] Idempotencia: fecha de finalizacion conservada."
        );

        // Consultar nuevamente el estado
        TaskReply updated = taskStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .getTask(request);

        require(
            updated.getIsSuccess(),
            updated.getError()
        );

        require(
            updated.hasTask()
                && updated.getTask().getCompleted(),
            "La tarea no cambio al estado completada."
        );

        require(
            response.getCompletedAt()
                .equals(updated.getTask().getCompletedAt()),
            "La fecha almacenada no coincide."
        );

        // Comprobar los filtros despues de completar
        TaskListReply pendingTasks =
            requestTaskList(TaskFilter.PENDING);

        TaskListReply completedTasks =
            requestTaskList(TaskFilter.COMPLETED);

        require(
            !containsTask(pendingTasks, taskId),
            "La tarea completada sigue apareciendo como pendiente."
        );

        require(
            containsTask(completedTasks, taskId),
            "La tarea no aparece entre las completadas."
        );

        showTask(updated.getTask());

        System.out.println(
            "[OK] Cambio de estado y filtros verificados."
        );
    }

    // ==================================================
    // METODOS AUXILIARES DE TASK MANAGER
    // ==================================================

    private TaskListReply requestTaskList(TaskFilter filter) {

        TaskListRequest request =
            TaskListRequest.newBuilder()
                .setFilter(filter)
                .build();

        TaskListReply response = taskStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .listTasks(request);

        require(
            response.getIsSuccess(),
            response.getError()
        );

        require(
            response.getTotal() == response.getTasksCount(),
            "Cantidad de tareas inconsistente."
        );

        return response;
    }

    private boolean containsTask(
            TaskListReply response,
            String id) {

        return response.getTasksList()
            .stream()
            .anyMatch(task -> task.getId().equals(id));
    }

    private void showTask(TaskItem task) {

        System.out.println("----------------------------------------");

        System.out.println("ID: " + task.getId());

        System.out.println("Titulo: " + task.getTitle());

        System.out.println(
            "Descripcion: " + task.getDescription()
        );

        System.out.println(
            "Estado: "
            + (task.getCompleted()
                ? "COMPLETADA"
                : "PENDIENTE")
        );

        System.out.println(
            "Fecha de creacion: " + task.getCreatedAt()
        );

        if (task.getCompleted()) {

            System.out.println(
                "Fecha de finalizacion: "
                + task.getCompletedAt()
            );
        }

        System.out.println("----------------------------------------");
    }

    // ==================================================
    // EJECUCION DE TODAS LAS PRUEBAS
    // ==================================================

    public boolean runAll() {

        System.out.println();
        System.out.println("========================================");
        System.out.println("       MODO AUTOMATICO gRPC - SDGT");
        System.out.println("========================================");
        System.out.println("Registry: DESACTIVADO");
        System.out.println("Pruebas programadas: 12");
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

        runTest(
            "TaskManager - createTask",
            this::testCreateTask
        );

        runTest(
            "TaskManager - getTask",
            this::testGetTask
        );

        runTest(
            "TaskManager - listTasks",
            this::testListTasks
        );

        runTest(
            "TaskManager - completeTask",
            this::testCompleteTask
        );

        System.out.println();
        System.out.println("========================================");
        System.out.println("          RESUMEN DE PRUEBAS");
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

    // ==================================================
    // METODO PRINCIPAL
    // ==================================================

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