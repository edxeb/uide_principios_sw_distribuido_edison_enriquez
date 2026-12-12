package example.grpcclient;

import io.grpc.stub.StreamObserver;

import service.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class TaskManagerImpl
        extends TaskManagerGrpc.TaskManagerImplBase {

    // Almacenamiento local de tareas
    private final Map<String, TaskItem> tasks =
        new LinkedHashMap<>();

    // ==================================================
    // CREAR TAREA
    // ==================================================

    @Override
    public synchronized void createTask(
            TaskCreateRequest request,
            StreamObserver<TaskReply> responseObserver) {

        String title = request.getTitle().trim();

        String description = request.getDescription().trim();

        String id = request.getRequestId().trim();

        // Validar titulo
        if (title.isEmpty() || title.length() > 100) {

            sendTaskReply(
                responseObserver,
                taskError(
                    "El titulo debe contener entre 1 y 100 caracteres."
                )
            );

            return;
        }

        // Validar descripcion
        if (description.isEmpty()
                || description.length() > 500) {

            sendTaskReply(
                responseObserver,
                taskError(
                    "La descripcion debe contener entre 1 y 500 caracteres."
                )
            );

            return;
        }

        // Validar identificador de solicitud
        try {

            id = UUID.fromString(id).toString();

        } catch (IllegalArgumentException e) {

            sendTaskReply(
                responseObserver,
                taskError("Identificador de solicitud invalido.")
            );

            return;
        }

        // Evitar tareas duplicadas
        TaskItem existing = tasks.get(id);

        if (existing != null) {

            if (!existing.getTitle().equals(title)
                    || !existing.getDescription().equals(description)) {

                sendTaskReply(
                    responseObserver,
                    taskError(
                        "El identificador ya pertenece a otra solicitud."
                    )
                );

                return;
            }

            System.out.println(
                "[TaskManager] Solicitud repetida: " + id
            );

            sendTaskReply(
                responseObserver,
                taskSuccess(existing)
            );

            return;
        }

        // Construir la nueva tarea
        TaskItem task = TaskItem.newBuilder()
            .setId(id)
            .setTitle(title)
            .setDescription(description)
            .setCompleted(false)
            .setCreatedAt(Instant.now().toString())
            .build();

        tasks.put(id, task);

        System.out.println(
            "[TaskManager] Tarea creada: " + title
        );

        System.out.println(
            "[TaskManager] ID: " + id
        );

        sendTaskReply(
            responseObserver,
            taskSuccess(task)
        );
    }

    // ==================================================
    // CONSULTAR TAREA
    // ==================================================

    @Override
    public synchronized void getTask(
            TaskIdRequest request,
            StreamObserver<TaskReply> responseObserver) {

        String id = request.getId().trim();

        TaskItem task = tasks.get(id);

        if (task == null) {

            sendTaskReply(
                responseObserver,
                taskError(
                    "No existe una tarea con el identificador indicado."
                )
            );

            return;
        }

        System.out.println(
            "[TaskManager] Tarea consultada: "
            + task.getTitle()
        );

        sendTaskReply(
            responseObserver,
            taskSuccess(task)
        );
    }

    // ==================================================
    // LISTAR TAREAS
    // ==================================================

    @Override
    public synchronized void listTasks(
            TaskListRequest request,
            StreamObserver<TaskListReply> responseObserver) {

        TaskFilter filter = request.getFilter();

        if (filter == TaskFilter.UNRECOGNIZED) {

            TaskListReply response =
                TaskListReply.newBuilder()
                    .setIsSuccess(false)
                    .setError("Filtro no valido.")
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

            return;
        }

        TaskListReply.Builder response =
            TaskListReply.newBuilder()
                .setIsSuccess(true);

        for (TaskItem task : tasks.values()) {

            boolean include = switch (filter) {

                case ALL -> true;

                case PENDING -> !task.getCompleted();

                case COMPLETED -> task.getCompleted();

                default -> false;
            };

            if (include) {

                response.addTasks(task);
            }
        }

        response.setTotal(response.getTasksCount());

        System.out.println(
            "[TaskManager] Listado consultado."
        );

        System.out.println(
            "[TaskManager] Filtro: " + filter
        );

        System.out.println(
            "[TaskManager] Tareas encontradas: "
            + response.getTasksCount()
        );

        responseObserver.onNext(response.build());
        responseObserver.onCompleted();
    }

    // ==================================================
    // COMPLETAR TAREA
    // ==================================================

    @Override
    public synchronized void completeTask(
            TaskIdRequest request,
            StreamObserver<TaskCompleteReply> responseObserver) {

        String id = request.getId().trim();

        TaskItem task = tasks.get(id);

        if (task == null) {

            TaskCompleteReply response =
                TaskCompleteReply.newBuilder()
                    .setIsSuccess(false)
                    .setError("La tarea no existe.")
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

            return;
        }

        String message;

        if (!task.getCompleted()) {

            task = task.toBuilder()
                .setCompleted(true)
                .setCompletedAt(Instant.now().toString())
                .build();

            tasks.put(id, task);

            message = "Tarea completada correctamente.";

            System.out.println(
                "[TaskManager] Tarea completada: "
                + task.getTitle()
            );

        } else {

            message = "La tarea ya estaba completada.";

            System.out.println(
                "[TaskManager] Finalizacion repetida: " + id
            );
        }

        TaskCompleteReply response =
            TaskCompleteReply.newBuilder()
                .setIsSuccess(true)
                .setId(task.getId())
                .setMessage(message)
                .setCompletedAt(task.getCompletedAt())
                .build();

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    // ==================================================
    // METODOS AUXILIARES
    // ==================================================

    private TaskReply taskSuccess(TaskItem task) {

        return TaskReply.newBuilder()
            .setIsSuccess(true)
            .setTask(task)
            .build();
    }

    private TaskReply taskError(String message) {

        return TaskReply.newBuilder()
            .setIsSuccess(false)
            .setError(message)
            .build();
    }

    private void sendTaskReply(
            StreamObserver<TaskReply> observer,
            TaskReply response) {

        observer.onNext(response);
        observer.onCompleted();
    }
}