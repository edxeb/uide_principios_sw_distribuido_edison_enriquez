
# Principios de Sistemas de Software Distribuido

## Autónomo 1

Archivos del ejercicio de Gradle:

[Autonomo1/Assignment1/JavaGradle](Autonomo1/Assignment1/JavaGradle/)

Las modificaciones realizadas se encuentran en los archivos `build.gradle` y `Fraction.java`.

[Ver carpeta Autonomo1](Autonomo1/)

## Autónomo 2

Juego cliente-servidor desarrollado en Java para identificar personajes cinematográficos mediante imágenes y frases, utilizando los protocolos TCP y UDP.

- Comunicación mediante mensajes JSON.
- Transmisión de imágenes mediante Base64.
- Interfaz gráfica con Java Swing.
- Temporizador, puntuaciones y tabla de clasificación.
- Compilación y ejecución mediante Gradle.
- Pruebas locales y entre máquinas virtuales Ubuntu y Linux Mint.
- Documentación del protocolo JSON y diagrama UML.

[Ver carpeta Autonomo2](Autonomo2/)

[Ver documentación del Autónomo 2](Autonomo2/README.md)

[Ver diagrama UML](Autonomo2/docs/uml-principal.png)

---

## Evaluación en Contacto con el Docente

Sistema Distribuido de Gestión de Tareas (SDGT) desarrollado en Java mediante gRPC y Protocol Buffers.

### Actividades desarrolladas

| Tarea | Descripción |
|---|---|
| Tarea 1 | Servicios locales Echo, Joke, RockPaperScissors y Weather, menú interactivo y modo automático. |
| Tarea 2 | Servicio TaskManager para crear, consultar, listar y completar tareas. |
| Tarea 3 | Registro y descubrimiento dinámico, selección manual de servidores, balanceo Round-Robin y recuperación automática ante fallos. |

### Características principales

- Registro automático y renovación periódica de los nodos mediante Registry.
- Comunicación directa entre el cliente y los TaskServers mediante gRPC.
- Almacenamiento compartido de las tareas en memoria mediante TaskStore.
- Idempotencia en la creación y finalización de tareas.
- Detección de errores de comunicación, timeout y reintentos en servidores alternativos para operaciones seguras.
- Compilación y ejecución con Java 17 y Gradle Wrapper 7.6.4.
- Pruebas locales y distribuidas en Windows 11, Ubuntu y Linux Mint mediante VirtualBox.

### Arquitectura de despliegue

```mermaid
flowchart TB
    subgraph WIN["Windows 11 · 192.168.56.1"]
        C["Cliente gRPC"]
        R["Registry · 9002"]
        S["TaskStore · 9100"]
    end
    subgraph UB["Ubuntu · 192.168.56.102"]
        N1["TaskServer1 · 8000"]
    end
    subgraph LM["Linux Mint · 192.168.56.101"]
        N2["TaskServer2 · 8000"]
        N3["TaskServer3 · 8001"]
    end
    C <-->|Descubrimiento| R
    N1 -.->|Registro y renovación| R
    N2 -.->|Registro y renovación| R
    N3 -.->|Registro y renovación| R
    C <-->|gRPC| N1
    C <-->|gRPC| N2
    C <-->|gRPC| N3
    N1 <-->|Tareas| S
    N2 <-->|Tareas| S
    N3 <-->|Tareas| S
    classDef client fill:#dbeafe,stroke:#2563eb,color:#172554
    classDef registry fill:#fef3c7,stroke:#d97706,color:#78350f
    classDef storage fill:#ede9fe,stroke:#7c3aed,color:#4c1d95
    classDef node fill:#dcfce7,stroke:#16a34a,color:#14532d
    class C client
    class R registry
    class S storage
    class N1,N2,N3 node
```

### Resultados de validación

| Prueba | Resultado |
|---|---|
| Modo automático local | 12 de 12 pruebas exitosas. |
| Registro y descubrimiento | Tres TaskServers registrados y descubiertos dinámicamente. |
| Consistencia de tareas | Creación, consulta y finalización desde distintos nodos. |
| Balanceo Round-Robin | Dos ciclos completos de tres nodos, en modo local y distribuido. |
| Tolerancia a fallos | Recuperación ante `UNAVAILABLE` y `DEADLINE_EXCEEDED`. |
| Registry | Recuperación del registro automático tras reiniciarlo. |
| Portabilidad | Compilación y ejecución en Windows, Ubuntu y Linux Mint. |
| Fallo de máquina virtual | Recuperación de una solicitud mediante Linux Mint tras la interrupción de Ubuntu. |

Registry y TaskStore son componentes centralizados sin replicación. El estado de las tareas se mantiene en memoria y no persiste tras reiniciar TaskStore.

[Ver carpeta de la evaluación](Evaluacion%20en%20Contacto%20con%20el%20Docente/)

[Ver documentación técnica y guía de ejecución](Evaluacion%20en%20Contacto%20con%20el%20Docente/README.md)

**Video demostrativo:** pendiente de publicación.

---

## Estructura general del repositorio

```text
uide_principios_sw_distribuido_edison_enriquez/
├── Autonomo1/
├── Autonomo2/
├── Evaluacion en Contacto con el Docente/
└── README.md
```
