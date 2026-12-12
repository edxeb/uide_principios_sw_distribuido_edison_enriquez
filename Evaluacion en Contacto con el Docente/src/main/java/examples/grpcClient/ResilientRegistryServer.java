package example.grpcclient;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;

import service.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;

public class ResilientRegistryServer {

    private static final int LEASE_SECONDS = 30;

    private static final int DISCOVERY_TIMEOUT = 2;

    // Informacion y vigencia de cada nodo registrado
    private record RegisteredNode(
            Connection connection,
            List<String> services,
            long expiresAt) {
    }

    private static class RegistryService
            extends RegistryGrpc.RegistryImplBase {

        private final Map<String, RegisteredNode> nodes =
            new HashMap<>();

        private String addressOf(Connection connection) {

            return connection.getUri()
                + ":" + connection.getPort();
        }

        // Eliminar registros vencidos de manera segura
        private synchronized void removeExpiredNodes() {

            long now = System.nanoTime();

            var iterator = nodes.entrySet().iterator();

            while (iterator.hasNext()) {

                var entry = iterator.next();

                RegisteredNode node = entry.getValue();

                if (now - node.expiresAt() >= 0) {

                    System.out.println(
                        "[Registry] Nodo desconectado o vencido: "
                        + node.connection().getName()
                        + " | "
                        + addressOf(node.connection())
                    );

                    iterator.remove();
                }
            }
        }

        // Obtener una copia segura de los nodos registrados
        private synchronized List<RegisteredNode> snapshot() {

            removeExpiredNodes();

            return new ArrayList<>(nodes.values());
        }

        // Registrar o renovar la vigencia de un nodo
        private synchronized void saveNode(
                Connection connection,
                List<String> services) {

            removeExpiredNodes();

            String address = addressOf(connection);

            boolean newNode = !nodes.containsKey(address);

            long expiresAt = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(LEASE_SECONDS);

            nodes.put(
                address,
                new RegisteredNode(
                    connection,
                    List.copyOf(services),
                    expiresAt
                )
            );

            if (newNode) {

                System.out.println();
                System.out.println(
                    "[Registry] Nodo registrado: "
                    + connection.getName()
                );

                System.out.println(
                    "[Registry] Direccion: " + address
                );

                System.out.println(
                    "[Registry] Metodos disponibles: "
                    + services.size()
                );

                System.out.println(
                    "[Registry] Nodos registrados: "
                    + nodes.size()
                );
            }
        }

        // Consultar los servicios anunciados por un nodo
        private List<String> queryNode(Connection connection) {

            ManagedChannel channel = ManagedChannelBuilder
                .forAddress(
                    connection.getUri(),
                    connection.getDiscoveryPort()
                )
                .usePlaintext()
                .build();

            try {

                ServicesListRes response =
                    RegistryGrpc.newBlockingStub(channel)
                        .withDeadlineAfter(
                            DISCOVERY_TIMEOUT,
                            TimeUnit.SECONDS
                        )
                        .getServices(
                            GetServicesReq.getDefaultInstance()
                        );

                if (!response.getIsSuccess()) {

                    throw new IllegalStateException(
                        response.getError()
                    );
                }

                return List.copyOf(
                    response.getServicesList()
                );

            } finally {

                channel.shutdownNow();
            }
        }

        // ==============================================
        // REGISTRO DE NODOS
        // ==============================================

        @Override
        public void register(
                RegisterReq request,
                StreamObserver<ServicesListRes> observer) {

            Connection connection = request.getConnection();

            if (!request.hasConnection()
                    || connection.getUri().isBlank()
                    || connection.getName().isBlank()
                    || connection.getPort() < 1
                    || connection.getPort() > 65535
                    || connection.getDiscoveryPort() < 1
                    || connection.getDiscoveryPort() > 65535
                    || !connection.getProtocol()
                        .equalsIgnoreCase("Grpc")) {

                send(
                    observer,
                    ServicesListRes.newBuilder()
                        .setIsSuccess(false)
                        .setError("Informacion del nodo invalida.")
                        .build()
                );

                return;
            }

            try {

                List<String> services = queryNode(connection);

                if (services.isEmpty()) {

                    throw new IllegalStateException(
                        "El nodo no anuncio servicios."
                    );
                }

                saveNode(connection, services);

                send(
                    observer,
                    ServicesListRes.newBuilder()
                        .setIsSuccess(true)
                        .addAllServices(services)
                        .build()
                );

            } catch (StatusRuntimeException e) {

                send(
                    observer,
                    ServicesListRes.newBuilder()
                        .setIsSuccess(false)
                        .setError(
                            "Nodo no disponible: "
                            + e.getStatus().getCode()
                        )
                        .build()
                );

            } catch (RuntimeException e) {

                send(
                    observer,
                    ServicesListRes.newBuilder()
                        .setIsSuccess(false)
                        .setError(
                            "No fue posible registrar el nodo."
                        )
                        .build()
                );
            }
        }

        // ==============================================
        // DESCUBRIMIENTO DE SERVICIOS
        // ==============================================

        @Override
        public void getServices(
                GetServicesReq request,
                StreamObserver<ServicesListRes> observer) {

            Set<String> services = new TreeSet<>();

            for (RegisteredNode node : snapshot()) {

                services.addAll(node.services());
            }

            send(
                observer,
                ServicesListRes.newBuilder()
                    .setIsSuccess(true)
                    .addAllServices(services)
                    .build()
            );
        }

        // Buscar todos los nodos de un servicio
        private List<Connection> findNodes(String serviceName) {

            List<Connection> available = new ArrayList<>();

            for (RegisteredNode node : snapshot()) {

                if (node.services().contains(serviceName)) {

                    available.add(node.connection());
                }
            }

            available.sort(
                Comparator.comparing(Connection::getUri)
                    .thenComparingInt(Connection::getPort)
            );

            return available;
        }

        @Override
        public void findServers(
                FindServersReq request,
                StreamObserver<ServerListRes> observer) {

            List<Connection> available =
                findNodes(request.getServiceName());

            send(
                observer,
                ServerListRes.newBuilder()
                    .setIsSuccess(true)
                    .addAllConnections(available)
                    .build()
            );
        }

        @Override
        public void findServer(
                FindServerReq request,
                StreamObserver<SingleServerRes> observer) {

            List<Connection> available =
                findNodes(request.getServiceName());

            if (available.isEmpty()) {

                send(
                    observer,
                    SingleServerRes.newBuilder()
                        .setIsSuccess(false)
                        .setError("No existen nodos disponibles.")
                        .build()
                );

                return;
            }

            send(
                observer,
                SingleServerRes.newBuilder()
                    .setIsSuccess(true)
                    .setConnection(available.get(0))
                    .build()
            );
        }

        private <T> void send(
                StreamObserver<T> observer,
                T response) {

            observer.onNext(response);
            observer.onCompleted();
        }
    }

    // ==================================================
    // INICIO DEL REGISTRY
    // ==================================================

    public static void main(String[] args) throws Exception {

        int port = args.length > 0
            ? Integer.parseInt(args[0])
            : 9002;

        if (port < 1 || port > 65535) {

            throw new IllegalArgumentException(
                "Puerto del Registry invalido."
            );
        }

        Server server = ServerBuilder.forPort(port)
            .addService(new RegistryService())
            .build()
            .start();

        System.out.println();
        System.out.println("========================================");
        System.out.println("        REGISTRY RESILIENTE - SDGT");
        System.out.println("========================================");
        System.out.println("Puerto gRPC: " + port);
        System.out.println("Vigencia del registro: 30 segundos");
        System.out.println("Control de concurrencia: ACTIVADO");
        System.out.println("Timeout de descubrimiento: 2 segundos");
        System.out.println("Estado: ACTIVO");
        System.out.println("========================================");

        Runtime.getRuntime().addShutdownHook(
            new Thread(() -> {

                server.shutdown();

                try {

                    if (!server.awaitTermination(
                            5, TimeUnit.SECONDS)) {

                        server.shutdownNow();
                    }

                } catch (InterruptedException e) {

                    server.shutdownNow();

                    Thread.currentThread().interrupt();
                }
            })
        );

        server.awaitTermination();
    }
}
