package example.grpcclient;

import io.grpc.BindableService;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.ServerMethodDefinition;

import java.io.IOException;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;

public class Node {

    private Server server;

    private final int port;

    private final String nodeName;

    private final boolean registryEnabled;

    private final String storeHost;

    private final int storePort;

    private SharedTaskManagerImpl sharedTaskManager;

    public Node(
            int port,
            String nodeName,
            boolean registryEnabled,
            String storeHost,
            int storePort) {

        this.port = port;

        this.nodeName = nodeName;

        this.registryEnabled = registryEnabled;

        this.storeHost = storeHost;

        this.storePort = storePort;
    }

    private void start() throws IOException {

        ArrayList<String> services = new ArrayList<>();

        BindableService taskManager;

        // Seleccionar almacenamiento segun el modo
        if (registryEnabled) {

            sharedTaskManager = new SharedTaskManagerImpl(
                storeHost,
                storePort,
                nodeName
            );

            taskManager = sharedTaskManager;

        } else {

            taskManager = new TaskManagerImpl();
        }

        try {

            server = ServerBuilder.forPort(port)

                .addService(new EchoImpl())

                .addService(new JokeImpl())

                .addService(new RockPaperScissorsImpl())

                .addService(new WeatherImpl())

                .addService(taskManager)

                .addService(new RegistryAnswerImpl(services))

                .build()

                .start();

        } catch (IOException | RuntimeException e) {

            if (sharedTaskManager != null) {

                sharedTaskManager.close();
            }

            throw e;
        }

        System.out.println();
        System.out.println("========================================");
        System.out.println("          SERVIDOR gRPC - SDGT");
        System.out.println("========================================");
        System.out.println("Nodo: " + nodeName);
        System.out.println("Puerto: " + port);

        System.out.println(
            "Modo: "
            + (registryEnabled ? "DISTRIBUIDO" : "LOCAL")
        );

        System.out.println(
            "Almacenamiento: "
            + (registryEnabled ? "COMPARTIDO" : "LOCAL")
        );

        if (registryEnabled) {

            System.out.println(
                "TaskStore: "
                + storeHost + ":" + storePort
            );
        }

        System.out.println("----------------------------------------");
        System.out.println("Servicios disponibles:");

        for (var service : server.getServices()) {

            for (ServerMethodDefinition<?, ?> method
                    : service.getMethods()) {

                String serviceName =
                    method.getMethodDescriptor()
                        .getFullMethodName();

                services.add(serviceName);

                System.out.println(" - " + serviceName);
            }
        }

        System.out.println("----------------------------------------");
        System.out.println("Servidor activo. Esperando solicitudes.");
        System.out.println("========================================");

        Runtime.getRuntime().addShutdownHook(
            new Thread(() -> {

                System.out.println(
                    "\nDeteniendo servidor..."
                );

                try {

                    stop();

                } catch (InterruptedException e) {

                    Thread.currentThread().interrupt();
                }

                System.out.println("Servidor detenido.");
            })
        );
    }

    private void stop() throws InterruptedException {

        try {

            if (server != null) {

                server.shutdown();

                if (!server.awaitTermination(
                        5, TimeUnit.SECONDS)) {

                    server.shutdownNow();
                }
            }

        } finally {

            if (sharedTaskManager != null) {

                sharedTaskManager.close();
            }
        }
    }

    private void blockUntilShutdown()
            throws InterruptedException {

        if (server != null) {

            server.awaitTermination();
        }
    }

    public static void main(String[] args) {

        if (args.length != 6 && args.length != 8) {

            System.err.println(
                "Argumentos esperados: "
                + "registryHost registryPort serviceHost "
                + "servicePort nodeName regOn "
                + "[storeHost storePort]"
            );

            return;
        }

        try {

            String registryHost = args[0];

            int registryPort =
                Integer.parseInt(args[1]);

            String serviceHost = args[2];

            int servicePort =
                Integer.parseInt(args[3]);

            String nodeName = args[4];

            boolean registryEnabled =
                Boolean.parseBoolean(args[5]);

            String storeHost = args.length == 8
                ? args[6]
                : registryHost;

            int storePort = args.length == 8
                ? Integer.parseInt(args[7])
                : 9100;

            if (servicePort < 1 || servicePort > 65535
                    || registryPort < 1 || registryPort > 65535
                    || storePort < 1 || storePort > 65535) {

                System.err.println(
                    "Puerto fuera del rango valido."
                );

                return;
            }

            Node node = new Node(
                servicePort,
                nodeName,
                registryEnabled,
                storeHost,
                storePort
            );

            node.start();

            System.out.println(
                "Direccion anunciada: "
                + serviceHost + ":" + servicePort
            );

            System.out.println(
                "Registry: "
                + (registryEnabled
                    ? "ACTIVADO"
                    : "DESACTIVADO")
            );

            if (registryEnabled) {

                Register register = new Register(
                    registryHost,
                    registryPort,
                    serviceHost,
                    servicePort,
                    nodeName
                );

                register.start();
            }

            node.blockUntilShutdown();

        } catch (NumberFormatException e) {

            System.err.println(
                "Los puertos deben ser numericos."
            );

        } catch (IOException e) {

            System.err.println(
                "No se pudo iniciar el servidor: "
                + e.getMessage()
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            System.err.println("Servidor interrumpido.");
        }
    }
}