package example.grpcclient;

import com.google.protobuf.Empty;
import com.google.protobuf.Message;

import io.grpc.CallOptions;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.MethodDescriptor;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.ClientCalls;

import service.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public class DistributedClient implements AutoCloseable {

    private final ManagedChannel registryChannel;
    private final RegistryGrpc.RegistryBlockingStub registryStub;
    private final Scanner scanner;
    private final String registryAddress;

    private String lastTaskId = "";

    // Estado del balanceador Round-Robin
    private int nextRoundRobin = 0;

    private final List<String> roundRobinHistory =
        new ArrayList<>();

    private static final Set<String> SUPPORTED_SERVICES = Set.of(
        "services.Echo/parrot",
        "services.Joke/getJoke",
        "services.Joke/setJoke",
        "services.RockPaperScissors/play",
        "services.RockPaperScissors/leaderboard",
        "services.Weather/inCity",
        "services.Weather/atCoordinates",
        "services.Weather/listCities",
        "services.TaskManager/createTask",
        "services.TaskManager/getTask",
        "services.TaskManager/listTasks",
        "services.TaskManager/completeTask"
    );

    public DistributedClient(
            String registryHost,
            int registryPort,
            Scanner scanner) {

        this.scanner = scanner;
        this.registryAddress = registryHost + ":" + registryPort;

        registryChannel = ManagedChannelBuilder
            .forAddress(registryHost, registryPort)
            .usePlaintext()
            .build();

        registryStub =
            RegistryGrpc.newBlockingStub(registryChannel);
    }

    // ==================================================
    // REPRESENTACION DE UNA SOLICITUD RPC
    // ==================================================

    private record RpcRequest<T extends Message, R extends Message>(
            MethodDescriptor<T, R> method,
            T body,
            int timeout) {

        public Message execute(ManagedChannel channel) {

            return ClientCalls.blockingUnaryCall(
                channel,
                method,
                CallOptions.DEFAULT.withDeadlineAfter(
                    timeout,
                    TimeUnit.SECONDS
                ),
                body
            );
        }
    }

    // ==================================================
    // DESCUBRIMIENTO DE SERVICIOS
    // ==================================================

    private List<String> discoverServices() {

        System.out.println();
        System.out.println(
            "[Registry] Consultando servicios disponibles..."
        );

        ServicesListRes response = registryStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .getServices(GetServicesReq.getDefaultInstance());

        if (!response.getIsSuccess()) {
            throw new IllegalStateException(response.getError());
        }

        Set<String> availableServices = new TreeSet<>();

        for (String service : response.getServicesList()) {

            if (SUPPORTED_SERVICES.contains(service)) {
                availableServices.add(service);
            }
        }

        return new ArrayList<>(availableServices);
    }

    // ==================================================
    // DESCUBRIMIENTO DE SERVIDORES
    // ==================================================

    private List<Connection> discoverServers(String serviceName) {

        System.out.println();
        System.out.println(
            "[Registry] Buscando servidores para: "
            + serviceName
        );

        FindServersReq request = FindServersReq.newBuilder()
            .setServiceName(serviceName)
            .build();

        ServerListRes response = registryStub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .findServers(request);

        if (!response.getIsSuccess()) {
            throw new IllegalStateException(response.getError());
        }

        Map<String, Connection> uniqueServers =
            new LinkedHashMap<>();

        for (Connection connection : response.getConnectionsList()) {

            if (connection.getUri().isBlank()
                    || connection.getPort() < 1
                    || connection.getPort() > 65535
                    || !connection.getProtocol()
                        .equalsIgnoreCase("Grpc")) {

                continue;
            }

            uniqueServers.putIfAbsent(
                addressOf(connection),
                connection
            );
        }

        List<Connection> servers =
            new ArrayList<>(uniqueServers.values());

        servers.sort(
            Comparator.comparing(Connection::getUri)
                .thenComparingInt(Connection::getPort)
        );

        return servers;
    }

    private String addressOf(Connection connection) {

        return connection.getUri()
            + ":" + connection.getPort();
    }

    // ==================================================
    // MOSTRAR SERVICIOS Y SERVIDORES
    // ==================================================

    private void showServices(List<String> services) {

        System.out.println();
        System.out.println("========================================");
        System.out.println("     DESCUBRIMIENTO DE SERVICIOS");
        System.out.println("========================================");
        System.out.println("Registry: " + registryAddress);

        System.out.println(
            "Servicios disponibles: " + services.size()
        );

        System.out.println("----------------------------------------");

        for (int i = 0; i < services.size(); i++) {

            System.out.println(
                (i + 1) + ". " + services.get(i)
            );
        }

        System.out.println("----------------------------------------");
        System.out.println("0. Salir");
        System.out.println("========================================");
    }

    private void showServers(
            String serviceName,
            List<Connection> servers) {

        System.out.println();
        System.out.println("========================================");
        System.out.println("       SERVIDORES DESCUBIERTOS");
        System.out.println("========================================");
        System.out.println("Servicio: " + serviceName);

        System.out.println(
            "Nodos encontrados: " + servers.size()
        );

        System.out.println("----------------------------------------");

        for (int i = 0; i < servers.size(); i++) {

            Connection server = servers.get(i);

            System.out.println(
                (i + 1) + ". " + server.getName()
            );

            System.out.println(
                "   Direccion: " + addressOf(server)
            );

            System.out.println(
                "   Protocolo: " + server.getProtocol()
            );

            System.out.println("----------------------------------------");
        }

        System.out.println("0. Regresar");
    }

    // ==================================================
    // PREPARAR SOLICITUDES
    // ==================================================

    private RpcRequest<?, ?> prepareRequest(String serviceName) {

        return switch (serviceName) {

            // SERVICIO ECHO

            case "services.Echo/parrot" -> new RpcRequest<>(
                EchoGrpc.getParrotMethod(),
                ClientRequest.newBuilder()
                    .setMessage(readText("Mensaje: ", 1000))
                    .build(),
                5
            );

            // SERVICIO JOKE

            case "services.Joke/getJoke" -> new RpcRequest<>(
                JokeGrpc.getGetJokeMethod(),
                JokeReq.newBuilder()
                    .setNumber(
                        readInt("Cantidad de chistes: ", 1, 100)
                    )
                    .build(),
                5
            );

            case "services.Joke/setJoke" -> new RpcRequest<>(
                JokeGrpc.getSetJokeMethod(),
                JokeSetReq.newBuilder()
                    .setJoke(readText("Nuevo chiste: ", 1000))
                    .build(),
                5
            );

            // SERVICIO ROCK PAPER SCISSORS

            case "services.RockPaperScissors/play" -> {

                String name = readText(
                    "Nombre del jugador: ", 100
                );

                System.out.println("1. Piedra");
                System.out.println("2. Papel");
                System.out.println("3. Tijera");

                int option = readInt("Jugada: ", 1, 3);

                PlayReq.Played move = switch (option) {

                    case 1 -> PlayReq.Played.ROCK;
                    case 2 -> PlayReq.Played.PAPER;
                    default -> PlayReq.Played.SCISSORS;
                };

                yield new RpcRequest<>(
                    RockPaperScissorsGrpc.getPlayMethod(),
                    PlayReq.newBuilder()
                        .setName(name)
                        .setPlay(move)
                        .build(),
                    5
                );
            }

            case "services.RockPaperScissors/leaderboard" ->
                new RpcRequest<>(
                    RockPaperScissorsGrpc.getLeaderboardMethod(),
                    Empty.getDefaultInstance(),
                    5
                );

            // SERVICIO WEATHER

            case "services.Weather/inCity" -> new RpcRequest<>(
                WeatherGrpc.getInCityMethod(),
                WeatherCityRequest.newBuilder()
                    .setCityName(readText("Ciudad: ", 100))
                    .build(),
                12
            );

            case "services.Weather/atCoordinates" -> {

                double latitude = readDouble(
                    "Latitud: ", -90, 90
                );

                double longitude = readDouble(
                    "Longitud: ", -180, 180
                );

                yield new RpcRequest<>(
                    WeatherGrpc.getAtCoordinatesMethod(),
                    WeatherCoordinateRequest.newBuilder()
                        .setLatitude(latitude)
                        .setLongitude(longitude)
                        .build(),
                    12
                );
            }

            case "services.Weather/listCities" ->
                new RpcRequest<>(
                    WeatherGrpc.getListCitiesMethod(),
                    Empty.getDefaultInstance(),
                    5
                );

            // SERVICIO TASK MANAGER

            case "services.TaskManager/createTask" -> {

                String title = readText("Titulo: ", 100);

                String description = readText(
                    "Descripcion: ", 500
                );

                String requestId =
                    UUID.randomUUID().toString();

                yield new RpcRequest<>(
                    TaskManagerGrpc.getCreateTaskMethod(),
                    TaskCreateRequest.newBuilder()
                        .setRequestId(requestId)
                        .setTitle(title)
                        .setDescription(description)
                        .build(),
                    5
                );
            }

            case "services.TaskManager/getTask" ->
                new RpcRequest<>(
                    TaskManagerGrpc.getGetTaskMethod(),
                    TaskIdRequest.newBuilder()
                        .setId(readTaskId())
                        .build(),
                    5
                );

            case "services.TaskManager/listTasks" -> {

                System.out.println("1. Todas las tareas");
                System.out.println("2. Tareas pendientes");
                System.out.println("3. Tareas completadas");

                int option = readInt(
                    "Selecciona el filtro: ", 1, 3
                );

                TaskFilter filter = switch (option) {

                    case 1 -> TaskFilter.ALL;
                    case 2 -> TaskFilter.PENDING;
                    default -> TaskFilter.COMPLETED;
                };

                yield new RpcRequest<>(
                    TaskManagerGrpc.getListTasksMethod(),
                    TaskListRequest.newBuilder()
                        .setFilter(filter)
                        .build(),
                    5
                );
            }

            case "services.TaskManager/completeTask" ->
                new RpcRequest<>(
                    TaskManagerGrpc.getCompleteTaskMethod(),
                    TaskIdRequest.newBuilder()
                        .setId(readTaskId())
                        .build(),
                    5
                );

            default -> throw new IllegalArgumentException(
                "Servicio no compatible: " + serviceName
            );
        };
    }

    // ==================================================
    // EJECUCION DIRECTA SOBRE UN NODO
    // ==================================================

    private void executeRequest(
            Connection server,
            RpcRequest<?, ?> request,
            boolean roundRobin) {

        ManagedChannel channel = null;

        try {

            System.out.println();
            System.out.println("========================================");
            System.out.println("         EJECUCION DISTRIBUIDA");
            System.out.println("========================================");
            System.out.println(
                "Modo: " + (roundRobin
                    ? "ROUND-ROBIN"
                    : "SELECCION MANUAL")
            );
            System.out.println("Nodo seleccionado: " + server.getName());

            System.out.println(
                "Destino gRPC: " + addressOf(server)
            );

            System.out.println(
                "Servicio: " + request.method().getFullMethodName()
            );

            System.out.println("----------------------------------------");

            channel = ManagedChannelBuilder
                .forAddress(server.getUri(), server.getPort())
                .usePlaintext()
                .build();

            Message response = request.execute(channel);

            showResponse(response);

            System.out.println("----------------------------------------");

            System.out.println(
                "Nodo que respondio: " + server.getName()
            );

            System.out.println(
                "Direccion: " + addressOf(server)
            );

            System.out.println("[OK] Respuesta RPC recibida.");
            System.out.println("========================================");

        } finally {

            closeChannel(channel);
        }
    }

    // ==================================================
    // PRESENTACION DE RESPUESTAS
    // ==================================================

    private void showResponse(Message response) {

        if (response instanceof ServerResponse result) {

            System.out.println(
                "Respuesta Echo: " + result.getMessage()
            );

        } else if (response instanceof JokeRes result) {

            System.out.println("Chistes recibidos:");

            for (String joke : result.getJokeList()) {
                System.out.println(" - " + joke);
            }

        } else if (response instanceof JokeSetRes result) {

            System.out.println(
                result.getOk()
                    ? "Chiste registrado correctamente."
                    : "No se pudo registrar el chiste."
            );

        } else if (response instanceof PlayRes result) {

            if (result.getIsSuccess()) {
                System.out.println(result.getMessage());
            } else {
                System.out.println("Error: " + result.getError());
            }

        } else if (response instanceof LeaderboardRes result) {

            if (!result.getIsSuccess()) {
                System.out.println("Error: " + result.getError());
                return;
            }

            System.out.println("CLASIFICACION DE JUGADORES");

            for (LeaderboardEntry player
                    : result.getLeaderboardList()) {

                System.out.printf(
                    "%d. %s | Victorias: %d | Derrotas: %d%n",
                    player.getRank(),
                    player.getName(),
                    player.getWins(),
                    player.getLost()
                );
            }

            if (result.getLeaderboardCount() == 0) {
                System.out.println("No hay partidas registradas.");
            }

        } else if (response instanceof CitiesResponse result) {

            if (!result.getIsSuccess()) {
                System.out.println("Error: " + result.getError());
                return;
            }

            System.out.println("CIUDADES DISPONIBLES");

            for (String city : result.getCityNameList()) {
                System.out.println(" - " + city);
            }

        } else if (response instanceof WeatherResponse result) {

            if (!result.getIsSuccess()) {
                System.out.println("Error: " + result.getError());
                return;
            }

            double temperature = result.getCurrentTemp();

            System.out.printf(
                "Temperatura actual: %.2f F / %.2f C%n",
                temperature,
                (temperature - 32) * 5.0 / 9.0
            );

            System.out.println(
                "Condiciones: " + result.getCurrentConditions()
            );

            System.out.println("Pronostico:");

            for (int i = 0; i < result.getDailyHighsCount(); i++) {

                double maximum = result.getDailyHighs(i);

                System.out.printf(
                    "%s: %.2f F / %.2f C%n",
                    i == 0 ? "Hoy" : "Dia +" + i,
                    maximum,
                    (maximum - 32) * 5.0 / 9.0
                );
            }

            System.out.println("Fuente: Open-Meteo");

        } else if (response instanceof TaskReply result) {

            if (!result.getIsSuccess()) {
                System.out.println("Error: " + result.getError());
                return;
            }

            lastTaskId = result.getTask().getId();

            showTask(result.getTask());

        } else if (response instanceof TaskListReply result) {

            if (!result.getIsSuccess()) {
                System.out.println("Error: " + result.getError());
                return;
            }

            System.out.println(
                "Total de tareas: " + result.getTotal()
            );

            for (TaskItem task : result.getTasksList()) {
                showTask(task);
            }

            if (result.getTasksCount() == 0) {
                System.out.println("No existen tareas.");
            }

        } else if (response instanceof TaskCompleteReply result) {

            if (!result.getIsSuccess()) {
                System.out.println("Error: " + result.getError());
                return;
            }

            lastTaskId = result.getId();

            System.out.println(result.getMessage());
            System.out.println("ID: " + result.getId());
            System.out.println("Estado: COMPLETADA");

            System.out.println(
                "Fecha de finalizacion: "
                + result.getCompletedAt()
            );

        } else {

            System.out.println(response);
        }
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
            + (task.getCompleted() ? "COMPLETADA" : "PENDIENTE")
        );

        System.out.println(
            "Fecha de creacion UTC: " + task.getCreatedAt()
        );

        if (task.getCompleted()) {

            System.out.println(
                "Fecha de finalizacion UTC: "
                + task.getCompletedAt()
            );
        }

        System.out.println("----------------------------------------");
    }

    // ==================================================
    // VALIDACION DE ENTRADAS
    // ==================================================

    private String readLine(String prompt) {

        System.out.print(prompt);

        if (!scanner.hasNextLine()) {

            throw new IllegalStateException(
                "Entrada finalizada."
            );
        }

        return scanner.nextLine().trim();
    }

    private int readInt(String prompt, int min, int max) {

        while (true) {

            String input = readLine(prompt);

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
            String prompt,
            double min,
            double max) {

        while (true) {

            String input = readLine(prompt).replace(',', '.');

            try {

                double value = Double.parseDouble(input);

                if (Double.isFinite(value)
                        && value >= min
                        && value <= max) {

                    return value;
                }

                System.out.println(
                    "Valor fuera del rango: " + min + " a " + max
                );

            } catch (NumberFormatException e) {

                System.out.println("Entrada numerica invalida.");
            }
        }
    }

    private String readText(String prompt, int maxLength) {

        while (true) {

            String value = readLine(prompt);

            if (!value.isEmpty()
                    && value.length() <= maxLength) {

                return value;
            }

            System.out.println(
                "Ingresa entre 1 y "
                + maxLength + " caracteres."
            );
        }
    }

    private String readTaskId() {

        while (true) {

            if (!lastTaskId.isEmpty()) {

                System.out.println(
                    "Ultima tarea: " + lastTaskId
                );
            }

            String value = readLine(
                lastTaskId.isEmpty()
                    ? "ID de tarea: "
                    : "ID de tarea (Enter para usar la ultima): "
            );

            if (value.isEmpty() && !lastTaskId.isEmpty()) {
                return lastTaskId;
            }

            try {

                String normalized =
                    UUID.fromString(value).toString();

                if (normalized.equalsIgnoreCase(value)) {
                    return normalized;
                }

            } catch (IllegalArgumentException e) {
                // Solicitar nuevamente el identificador.
            }

            System.out.println("Identificador UUID invalido.");
        }
    }

    // ==================================================
    // MENU DEL CLIENTE DISTRIBUIDO
    // ==================================================

    // ==================================================
    // BALANCEO ROUND-ROBIN
    // ==================================================

    // ==================================================
    // TOLERANCIA A FALLOS Y REINTENTOS
    // ==================================================

    private boolean canRetry(RpcRequest<?, ?> request) {

        String method = request.method().getFullMethodName();

        return switch (method) {

            case "services.Echo/parrot",
                 "services.RockPaperScissors/leaderboard",
                 "services.Weather/inCity",
                 "services.Weather/atCoordinates",
                 "services.Weather/listCities",
                 "services.TaskManager/createTask",
                 "services.TaskManager/getTask",
                 "services.TaskManager/listTasks",
                 "services.TaskManager/completeTask" -> true;

            default -> false;
        };
    }

    private void executeWithFailover(
            Connection firstServer,
            RpcRequest<?, ?> request,
            boolean roundRobin,
            List<Connection> availableServers) {

        Set<String> attempted = new TreeSet<>();

        Connection current = firstServer;

        List<Connection> candidates = availableServers;

        String serviceName =
            request.method().getFullMethodName();

        final int maxAttempts = 3;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {

            attempted.add(addressOf(current));

            System.out.println();
            System.out.println(
                "[Failover] Intento "
                + attempt + " de " + maxAttempts
            );

            System.out.println(
                "[Failover] Nodo: "
                + current.getName()
                + " | "
                + addressOf(current)
            );

            if (request.body() instanceof TaskCreateRequest creation) {

                System.out.println(
                    "[Failover] Request ID: "
                    + creation.getRequestId()
                );
            }

            try {

                executeRequest(
                    current,
                    request,
                    roundRobin
                );

                if (attempt > 1) {

                    System.out.println();
                    System.out.println("========================================");
                    System.out.println("       RECUPERACION EXITOSA");
                    System.out.println("========================================");

                    System.out.println(
                        "Solicitud recuperada por: "
                        + current.getName()
                    );

                    System.out.println(
                        "Destino: " + addressOf(current)
                    );

                    System.out.println(
                        "No fue necesario ingresar los datos nuevamente."
                    );

                    System.out.println("========================================");
                }

                if (roundRobin) {

                    for (int i = 0; i < candidates.size(); i++) {

                        if (addressOf(candidates.get(i))
                                .equals(addressOf(current))) {

                            nextRoundRobin =
                                (i + 1) % candidates.size();

                            break;
                        }
                    }

                    showRoundRobinHistory(current);
                }

                return;

            } catch (StatusRuntimeException e) {

                String status =
                    e.getStatus().getCode().name();

                System.err.println();
                System.err.println(
                    "[Failover] FALLO DETECTADO: "
                    + current.getName()
                );

                System.err.println(
                    "[Failover] Estado gRPC: " + status
                );

                boolean retryableStatus =
                    status.equals("UNAVAILABLE")
                    || status.equals("DEADLINE_EXCEEDED");

                if (!retryableStatus) {

                    throw e;
                }

                if (!canRetry(request)) {

                    System.err.println(
                        "[Failover] Operacion no idempotente."
                    );

                    System.err.println(
                        "[Failover] No se repetira automaticamente."
                    );

                    System.err.println(
                        "[Failover] El resultado anterior puede ser incierto."
                    );

                    return;
                }

                if (attempt == maxAttempts) {

                    System.err.println(
                        "[Failover] Limite de intentos alcanzado."
                    );

                    return;
                }

                System.out.println(
                    "[Failover] Actualizando servidores mediante Registry..."
                );

                candidates = discoverServers(serviceName);

                Connection alternative = null;

                for (Connection candidate : candidates) {

                    if (!attempted.contains(addressOf(candidate))) {

                        alternative = candidate;

                        break;
                    }
                }

                if (alternative == null) {

                    System.err.println(
                        "[Failover] No existen nodos alternativos."
                    );

                    return;
                }

                System.out.println(
                    "[Failover] Reintentando la misma solicitud."
                );

                System.out.println(
                    "[Failover] Nuevo destino: "
                    + alternative.getName()
                    + " | "
                    + addressOf(alternative)
                );

                current = alternative;
            }
        }
    }

    private Connection selectRoundRobin(
            List<Connection> servers) {

        if (servers.isEmpty()) {

            throw new IllegalStateException(
                "No existen servidores disponibles."
            );
        }

        int index = nextRoundRobin % servers.size();

        Connection selected = servers.get(index);

        nextRoundRobin = (index + 1) % servers.size();

        System.out.println();
        System.out.println("[Round-Robin] Balanceo automatico.");

        System.out.println(
            "[Round-Robin] Nodos disponibles: "
            + servers.size()
        );

        System.out.println(
            "[Round-Robin] Nodo seleccionado: "
            + selected.getName()
        );

        System.out.println(
            "[Round-Robin] Destino: "
            + addressOf(selected)
        );

        return selected;
    }

    // Registrar las respuestas recibidas mediante Round-Robin

    private void showRoundRobinHistory(Connection server) {

        roundRobinHistory.add(
            server.getName() + " | " + addressOf(server)
        );

        if (roundRobinHistory.size() > 8) {

            roundRobinHistory.remove(0);
        }

        System.out.println();
        System.out.println("========================================");
        System.out.println("       HISTORIAL ROUND-ROBIN");
        System.out.println("========================================");

        for (int i = 0; i < roundRobinHistory.size(); i++) {

            System.out.println(
                (i + 1) + ". " + roundRobinHistory.get(i)
            );
        }

        System.out.println("========================================");
    }

    // ==================================================
    // MENU DEL CLIENTE DISTRIBUIDO
    // ==================================================

    public void run() {

        System.out.println();
        System.out.println("========================================");
        System.out.println("      CLIENTE DISTRIBUIDO - SDGT");
        System.out.println("========================================");
        System.out.println("Registry: ACTIVADO");
        System.out.println("Direccion: " + registryAddress);
        System.out.println("Balanceo: ROUND-ROBIN DISPONIBLE");

        while (true) {

            try {

                List<String> services = discoverServices();

                showServices(services);

                int option = readInt(
                    "Selecciona un servicio: ",
                    0,
                    services.size()
                );

                if (option == 0) {

                    break;
                }

                String serviceName =
                    services.get(option - 1);

                List<Connection> servers =
                    discoverServers(serviceName);

                if (servers.isEmpty()) {

                    System.out.println(
                        "No existen servidores disponibles."
                    );

                    continue;
                }

                showServers(serviceName, servers);

                int automaticOption = servers.size() + 1;

                System.out.println(
                    automaticOption
                    + ". Seleccion automatica (ROUND-ROBIN)"
                );

                int serverOption = readInt(
                    "Selecciona un servidor: ",
                    0,
                    automaticOption
                );

                if (serverOption == 0) {

                    continue;
                }

                boolean roundRobin =
                    serverOption == automaticOption;

                Connection selectedServer = roundRobin
                    ? null
                    : servers.get(serverOption - 1);

                if (roundRobin) {

                    System.out.println(
                        "Modo seleccionado: ROUND-ROBIN"
                    );

                } else {

                    System.out.println(
                        "Servidor seleccionado: "
                        + selectedServer.getName()
                    );
                }

                // Preparar los datos de la solicitud

                RpcRequest<?, ?> request =
                    prepareRequest(serviceName);

                // Actualizar los servidores antes de cada RPC

                System.out.println();
                System.out.println(
                    "[Registry] Verificando disponibilidad..."
                );

                List<Connection> updatedServers =
                    discoverServers(serviceName);

                if (updatedServers.isEmpty()) {

                    System.out.println(
                        "No existen nodos disponibles."
                    );

                    continue;
                }

                if (roundRobin) {

                    selectedServer =
                        selectRoundRobin(updatedServers);

                } else {

                    String selectedAddress =
                        addressOf(selectedServer);

                    boolean stillAvailable =
                        updatedServers.stream()
                            .anyMatch(server ->
                                addressOf(server).equals(
                                    selectedAddress
                                )
                            );

                    if (!stillAvailable) {

                        System.out.println(
                            "[Failover] El nodo seleccionado ya no esta registrado."
                        );

                        System.out.println(
                            "[Failover] Seleccionando un nodo alternativo."
                        );

                        selectedServer = updatedServers.get(0);
                    }
                }

                executeWithFailover(
                    selectedServer,
                    request,
                    roundRobin,
                    updatedServers
                );

            } catch (StatusRuntimeException e) {

                System.err.println(
                    "Error de comunicacion gRPC: "
                    + e.getStatus().getCode()
                );

                System.err.println(
                    "Comprueba la disponibilidad del componente."
                );

            } catch (IllegalStateException e) {

                if ("Entrada finalizada.".equals(
                        e.getMessage())) {

                    break;
                }

                System.err.println(
                    "Error: " + e.getMessage()
                );
            }

            System.out.println();
            System.out.println("1. Actualizar servicios");
            System.out.println("0. Salir");

            int next = readInt(
                "Selecciona una opcion: ", 0, 1
            );

            if (next == 0) {

                break;
            }
        }

        System.out.println(
            "Cliente distribuido finalizado."
        );
    }

    // ==================================================
    // LIBERACION DE RECURSOS
    // ==================================================

    private void closeChannel(ManagedChannel channel) {

        if (channel != null) {

            channel.shutdownNow();

            try {

                channel.awaitTermination(5, TimeUnit.SECONDS);

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public void close() {

        closeChannel(registryChannel);
    }

    // ==================================================
    // METODO PRINCIPAL
    // ==================================================

    public static void main(String[] args) {

        if (args.length != 6) {

            System.err.println("Cantidad de argumentos incorrecta.");
            return;
        }

        try {

            String registryHost = args[2];

            int registryPort = Integer.parseInt(args[3]);

            if (registryPort < 1 || registryPort > 65535) {

                throw new IllegalArgumentException(
                    "Puerto del Registry invalido."
                );
            }

            try (
                Scanner scanner = new Scanner(System.in);

                DistributedClient client =
                    new DistributedClient(
                        registryHost,
                        registryPort,
                        scanner
                    )
            ) {

                client.run();
            }

        } catch (IllegalArgumentException e) {

            System.err.println(
                "Error de configuracion: " + e.getMessage()
            );

        } catch (IllegalStateException e) {

            System.out.println("Cliente finalizado.");
        }
    }
}