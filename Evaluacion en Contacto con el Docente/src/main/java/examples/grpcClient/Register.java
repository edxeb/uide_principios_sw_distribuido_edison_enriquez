package example.grpcclient;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;

import service.Connection;
import service.RegisterReq;
import service.RegistryGrpc;
import service.ServicesListRes;

import java.util.concurrent.TimeUnit;

public class Register extends Thread {

    private final String registryHost;
    private final int registryPort;

    private final String serviceHost;
    private final int servicePort;

    private final String nodeName;

    private static final int RPC_TIMEOUT = 5;

    private static final int HEARTBEAT_INTERVAL = 5;

    public Register(
            String registryHost,
            int registryPort,
            String serviceHost,
            int servicePort,
            String name) {

        this.registryHost = registryHost;
        this.registryPort = registryPort;

        this.serviceHost = serviceHost;
        this.servicePort = servicePort;

        this.nodeName = name;

        setName("Registro-" + name);

        setDaemon(true);
    }

    @Override
    public void run() {

        ManagedChannel channel = ManagedChannelBuilder
            .forAddress(registryHost, registryPort)
            .usePlaintext()
            .build();

        RegistryGrpc.RegistryBlockingStub stub =
            RegistryGrpc.newBlockingStub(channel);

        Connection connection = Connection.newBuilder()
            .setProtocol("Grpc")
            .setUri(serviceHost)
            .setPort(servicePort)
            .setDiscoveryPort(servicePort)
            .setName(nodeName)
            .build();

        RegisterReq request = RegisterReq.newBuilder()
            .setConnection(connection)
            .build();

        boolean registered = false;

        System.out.println();
        System.out.println(
            "[Registry] Iniciando registro automatico."
        );

        System.out.println(
            "[Registry] Nodo: " + nodeName
        );

        System.out.println(
            "[Registry] Direccion: "
            + serviceHost + ":" + servicePort
        );

        try {

            while (!Thread.currentThread().isInterrupted()) {

                try {

                    ServicesListRes response = stub
                        .withDeadlineAfter(
                            RPC_TIMEOUT,
                            TimeUnit.SECONDS
                        )
                        .register(request);

                    if (response.getIsSuccess()) {

                        if (!registered) {

                            System.out.println();
                            System.out.println("========================================");
                            System.out.println("       REGISTRO EXITOSO");
                            System.out.println("========================================");

                            System.out.println(
                                "Nodo: " + nodeName
                            );

                            System.out.println(
                                "Direccion: "
                                + serviceHost + ":" + servicePort
                            );

                            System.out.println(
                                "Registry: "
                                + registryHost + ":" + registryPort
                            );

                            System.out.println(
                                "Metodos registrados: "
                                + response.getServicesCount()
                            );

                            System.out.println(
                                "Renovacion automatica: 5 segundos"
                            );

                            System.out.println("Estado: REGISTRADO");
                            System.out.println("========================================");
                        }

                        registered = true;

                    } else {

                        registered = false;

                        System.err.println(
                            "[Registry] Registro rechazado: "
                            + response.getError()
                        );
                    }

                } catch (StatusRuntimeException e) {

                    registered = false;

                    System.err.println(
                        "[Registry] Error: "
                        + e.getStatus().getCode()
                    );

                    System.err.println(
                        "[Registry] El TaskServer permanece activo."
                    );

                    System.err.println(
                        "[Registry] Reintentando en 5 segundos."
                    );

                } catch (RuntimeException e) {

                    registered = false;

                    System.err.println(
                        "[Registry] Error: " + e.getMessage()
                    );
                }

                TimeUnit.SECONDS.sleep(HEARTBEAT_INTERVAL);
            }

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

        } finally {

            channel.shutdownNow();
        }
    }
}