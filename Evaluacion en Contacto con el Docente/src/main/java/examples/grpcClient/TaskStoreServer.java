package example.grpcclient;

import io.grpc.Server;
import io.grpc.ServerBuilder;

import java.util.concurrent.TimeUnit;

public class TaskStoreServer {

    public static void main(String[] args) throws Exception {

        int port = args.length > 0
            ? Integer.parseInt(args[0])
            : 9100;

        if (port < 1 || port > 65535) {

            throw new IllegalArgumentException(
                "Puerto del TaskStore invalido."
            );
        }

        // Reutilizar la implementacion original de TaskManager
        Server server = ServerBuilder
            .forPort(port)
            .addService(new TaskManagerImpl())
            .build()
            .start();

        System.out.println();
        System.out.println("========================================");
        System.out.println("         TASKSTORE - SDGT");
        System.out.println("========================================");
        System.out.println("Puerto: " + port);
        System.out.println("Protocolo: gRPC");
        System.out.println("Almacenamiento: Memoria compartida");
        System.out.println("Control de concurrencia: ACTIVADO");
        System.out.println("Idempotencia: ACTIVADA");
        System.out.println("----------------------------------------");
        System.out.println("Operaciones disponibles:");
        System.out.println(" - createTask");
        System.out.println(" - getTask");
        System.out.println(" - listTasks");
        System.out.println(" - completeTask");
        System.out.println("----------------------------------------");
        System.out.println("Estado: ACTIVO");
        System.out.println("Esperando solicitudes de TaskServers.");
        System.out.println("========================================");

        Runtime.getRuntime().addShutdownHook(
            new Thread(() -> {

                System.out.println(
                    "\nDeteniendo TaskStore..."
                );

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

                System.out.println("TaskStore detenido.");
            })
        );

        server.awaitTermination();
    }
}