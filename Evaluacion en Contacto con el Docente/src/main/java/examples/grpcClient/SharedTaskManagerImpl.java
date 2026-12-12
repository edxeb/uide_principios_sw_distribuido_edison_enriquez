package example.grpcclient;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;

import service.*;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public class SharedTaskManagerImpl
        extends TaskManagerGrpc.TaskManagerImplBase
        implements AutoCloseable {

    private final ManagedChannel channel;

    private final TaskManagerGrpc
        .TaskManagerBlockingStub storeStub;

    private final String storeAddress;

    private final String nodeName;

    public SharedTaskManagerImpl(
            String storeHost,
            int storePort,
            String nodeName) {

        this.nodeName = nodeName;

        this.storeAddress =
            storeHost + ":" + storePort;

        channel = ManagedChannelBuilder
            .forAddress(storeHost, storePort)
            .usePlaintext()
            .build();

        storeStub =
            TaskManagerGrpc.newBlockingStub(channel);

        System.out.println(
            "[TaskStore] Almacenamiento configurado: "
            + storeAddress
        );
    }

    // ==================================================
    // EJECUCION DE OPERACIONES COMPARTIDAS
    // ==================================================

    private <T> void forward(
            String operation,
            Supplier<T> action,
            StreamObserver<T> observer) {

        System.out.println();
        System.out.println(
            "[" + nodeName + "] Operacion: " + operation
        );

        System.out.println(
            "[TaskStore] Enviando solicitud a "
            + storeAddress
        );

        T response;

        try {

            response = action.get();

        } catch (StatusRuntimeException e) {

            System.err.println(
                "[TaskStore] Error de comunicacion: "
                + e.getStatus().getCode()
            );

            observer.onError(
                e.getStatus()
                    .withDescription(
                        "Error de comunicacion con TaskStore: "
                        + e.getStatus().getCode()
                    )
                    .asRuntimeException()
            );

            return;

        } catch (RuntimeException e) {

            System.err.println(
                "[TaskStore] Error interno: "
                + e.getMessage()
            );

            observer.onError(
                Status.INTERNAL
                    .withDescription(
                        "Error interno del almacenamiento compartido."
                    )
                    .asRuntimeException()
            );

            return;
        }

        System.out.println(
            "[TaskStore] Respuesta recibida."
        );

        System.out.println(
            "[" + nodeName + "] RPC atendida: " + operation
        );

        observer.onNext(response);

        observer.onCompleted();
    }

    // ==================================================
    // CREAR TAREA
    // ==================================================

    @Override
    public void createTask(
            TaskCreateRequest request,
            StreamObserver<TaskReply> responseObserver) {

        System.out.println(
            "[TaskManager] Titulo: " + request.getTitle()
        );

        System.out.println(
            "[TaskManager] Request ID: "
            + request.getRequestId()
        );

        forward(
            "createTask",
            () -> storeStub
                .withDeadlineAfter(3, TimeUnit.SECONDS)
                .createTask(request),
            responseObserver
        );
    }

    // ==================================================
    // CONSULTAR TAREA
    // ==================================================

    @Override
    public void getTask(
            TaskIdRequest request,
            StreamObserver<TaskReply> responseObserver) {

        System.out.println(
            "[TaskManager] ID consultado: "
            + request.getId()
        );

        forward(
            "getTask",
            () -> storeStub
                .withDeadlineAfter(3, TimeUnit.SECONDS)
                .getTask(request),
            responseObserver
        );
    }

    // ==================================================
    // LISTAR TAREAS
    // ==================================================

    @Override
    public void listTasks(
            TaskListRequest request,
            StreamObserver<TaskListReply> responseObserver) {

        System.out.println(
            "[TaskManager] Filtro solicitado: "
            + request.getFilter()
        );

        forward(
            "listTasks",
            () -> storeStub
                .withDeadlineAfter(3, TimeUnit.SECONDS)
                .listTasks(request),
            responseObserver
        );
    }

    // ==================================================
    // COMPLETAR TAREA
    // ==================================================

    @Override
    public void completeTask(
            TaskIdRequest request,
            StreamObserver<TaskCompleteReply> responseObserver) {

        System.out.println(
            "[TaskManager] ID para completar: "
            + request.getId()
        );

        forward(
            "completeTask",
            () -> storeStub
                .withDeadlineAfter(3, TimeUnit.SECONDS)
                .completeTask(request),
            responseObserver
        );
    }

    // ==================================================
    // LIBERAR RECURSOS
    // ==================================================

    @Override
    public void close() {

        channel.shutdownNow();

        try {

            channel.awaitTermination(
                3,
                TimeUnit.SECONDS
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();
        }
    }
}