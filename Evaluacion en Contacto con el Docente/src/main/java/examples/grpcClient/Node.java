package example.grpcclient;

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

    public Node(int port, String nodeName) {

        this.port = port;

        this.nodeName = nodeName;
    }

    private void start() throws IOException {

        ArrayList<String> services = new ArrayList<>();

        server = ServerBuilder.forPort(port)

            .addService(new EchoImpl())

            .addService(new JokeImpl())

            .addService(new RockPaperScissorsImpl())

            .addService(new WeatherImpl())

            .addService(new TaskManagerImpl())

            .addService(new RegistryAnswerImpl(services))

            .build()

            .start();

        System.out.println();
        System.out.println("========================================");
        System.out.println("          SERVIDOR gRPC - SDGT");
        System.out.println("========================================");
        System.out.println("Nodo: " + nodeName);
        System.out.println("Puerto: " + port);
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

                System.out.println("\nDeteniendo servidor...");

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

        if (server != null) {

            server.shutdown();

            if (!server.awaitTermination(5, TimeUnit.SECONDS)) {

                server.shutdownNow();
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

        if (args.length != 6) {

            System.err.println(
                "Argumentos esperados: "
                + "registryHost registryPort serviceHost "
                + "servicePort nodeName regOn"
            );

            return;
        }

        try {

            String registryHost = args[0];

            int registryPort = Integer.parseInt(args[1]);

            String serviceHost = args[2];

            int servicePort = Integer.parseInt(args[3]);

            String nodeName = args[4];

            boolean registryEnabled =
                Boolean.parseBoolean(args[5]);

            if (servicePort < 1 || servicePort > 65535
                    || registryPort < 1
                    || registryPort > 65535) {

                System.err.println(
                    "Puerto fuera del rango valido."
                );

                return;
            }

            Node node = new Node(servicePort, nodeName);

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