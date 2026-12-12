# Sistema Distribuido de Gestión de Tareas (SDGT)

**Evaluación en Contacto con el Docente — Principios de sistemas de software distribuido**  
Universidad Internacional del Ecuador (UIDE) · Desarrollo de Software  
**Autor:** Edison Fabricio Enríquez Bolaños  
**Docente:** Flavio Eduardo López Vasco

## 1. Descripción

El SDGT permite crear, consultar, listar y completar tareas mediante gRPC y Protocol Buffers. El proyecto parte del ejemplo `gRPC_smallFix` y conserva sus contratos `.proto` originales. Se amplían los servicios existentes, se incorpora TaskManager y se implementa una red de nodos con descubrimiento dinámico, selección manual, balanceo Round-Robin y recuperación automática ante fallos.

El sistema dispone de tres modos de ejecución: local interactivo, local automático y distribuido con Registry. La gestión distribuida de tareas utiliza un almacenamiento compartido para mantener el mismo estado entre los TaskServers.

**Video demostrativo (screencast):** [Ver demostración del SDGT en YouTube](https://youtu.be/4H2D6i4_PQA)

**Repositorio privado:** [Evaluación en Contacto con el Docente](https://github.com/edxeb/uide_principios_sw_distribuido_edison_enriquez/tree/main/Evaluacion%20en%20Contacto%20con%20el%20Docente). Versión funcional comprobada: `bda5c1d`.

## 2. Servicios implementados

| Servicio | Operación | Entrada / resultado |
|---|---|---|
| Echo | `parrot` | Mensaje de texto; devuelve el mismo mensaje. |
| Joke | `getJoke` | Cantidad de chistes; devuelve los chistes disponibles. |
| Joke | `setJoke` | Texto del chiste; confirma su registro. |
| RockPaperScissors | `play` | Nombre y jugada (piedra, papel o tijera); devuelve el resultado. |
| RockPaperScissors | `leaderboard` | Sin entrada adicional; devuelve la clasificación. |
| Weather | `inCity` | Nombre de ciudad; devuelve las condiciones meteorológicas. |
| Weather | `atCoordinates` | Latitud y longitud; devuelve las condiciones meteorológicas. |
| Weather | `listCities` | Sin entrada adicional; lista las ciudades admitidas. |
| TaskManager | `createTask` | Título y descripción; devuelve la tarea y su identificador. |
| TaskManager | `getTask` | UUID de la tarea; devuelve sus datos y estado. |
| TaskManager | `listTasks` | Filtro `ALL`, `PENDING` o `COMPLETED`; devuelve una colección de tareas. |
| TaskManager | `completeTask` | UUID de la tarea; confirma su finalización. |

### Tarea 1 — Servicios locales

Se conservaron Echo y Joke y se añadieron RockPaperScissors y Weather, respetando los contratos proporcionados. Weather consulta Open-Meteo y muestra temperatura actual, condiciones y máximas de cinco días en grados Fahrenheit y Celsius. Las ciudades disponibles son Quito, Guayaquil, Cuenca, Loja y Ambato. El menú valida opciones y rangos numéricos, y el cliente maneja errores de comunicación sin cerrarse abruptamente.

### Tarea 2 — Servicio propio

Se creó `taskmanager.proto`, con cuatro operaciones RPC y los mensajes necesarios para gestionar tareas. Cumple los cuatro requisitos de diseño del enunciado: múltiples solicitudes, entradas por solicitud, respuestas diferenciadas y un campo `repeated` para el listado. Cada tarea tiene un UUID, título, descripción, estado y fechas de creación y finalización. El modo automático incluye las cuatro operaciones y comprueba la idempotencia y los filtros.

### Tarea 3 — Red distribuida

El cliente obtiene las operaciones y direcciones de los nodos mediante el Registry, sin codificar sus destinos de forma fija. Puede seleccionar manualmente un servidor o utilizar Round-Robin. Las operaciones de TaskManager se ejecutan a través de los TaskServers y utilizan TaskStore como estado compartido.

## 3. Arquitectura

```mermaid
flowchart TB
    subgraph WIN["Windows 11 · 192.168.56.1"]
        C["Cliente gRPC<br/>Selección manual / Round-Robin<br/>Timeout y reintentos"]
        R["Registry resiliente<br/>Puerto 9002"]
        S["TaskStore<br/>Puerto 9100<br/>Estado compartido"]
    end
    subgraph UB["Ubuntu 26.04.1 LTS · 192.168.56.102"]
        N1["TaskServer1<br/>Puerto 8000"]
    end
    subgraph LM["Linux Mint 22.3 · 192.168.56.101"]
        N2["TaskServer2<br/>Puerto 8000"]
        N3["TaskServer3<br/>Puerto 8001"]
    end
    C <-->|Descubrimiento| R
    N1 -.->|Registro y renovación| R
    N2 -.->|Registro y renovación| R
    N3 -.->|Registro y renovación| R
    C <-->|gRPC| N1
    C <-->|gRPC| N2
    C <-->|gRPC| N3
    N1 <-->|Gestión de tareas| S
    N2 <-->|Gestión de tareas| S
    N3 <-->|Gestión de tareas| S
    classDef client fill:#dbeafe,stroke:#2563eb,color:#172554
    classDef registry fill:#fef3c7,stroke:#d97706,color:#78350f
    classDef storage fill:#ede9fe,stroke:#7c3aed,color:#4c1d95
    classDef node fill:#dcfce7,stroke:#16a34a,color:#14532d
    class C client
    class R registry
    class S storage
    class N1,N2,N3 node
```

| Componente | Responsabilidad |
|---|---|
| Cliente | Descubre servicios, prepara solicitudes, selecciona nodos y gestiona reintentos. |
| Registry | Registra nodos y mantiene las direcciones de los servicios anunciados. No actúa como intermediario de las RPC de aplicación. |
| TaskServer | Atiende las operaciones gRPC de aplicación. En modo distribuido, reenvía las operaciones de TaskManager a TaskStore. |
| TaskStore | Mantiene el estado de TaskManager en memoria, con control de concurrencia e idempotencia. |

### 3.1. Registro y descubrimiento (C2)

`Register.java` registra cada nodo al iniciar y renueva su registro cada 5 segundos. `ResilientRegistryServer.java` utiliza el contrato `registry.proto` original, verifica los servicios anunciados con un plazo de 2 segundos y elimina registros vencidos después de 30 segundos de vigencia sin renovación. El cliente consulta `getServices` para mostrar las operaciones compatibles y `findServers` para identificar sus nodos. Actualiza la lista antes de cada RPC de aplicación y antes de los reintentos. Un registro vigente no garantiza que el nodo siga accesible en el instante de la llamada; por ello se utiliza timeout y recuperación automática.

Se conserva la biblioteca `lib/Registry.jar` del ejemplo original. El comando `runRegistry` ejecuta el Registry resiliente especializado en gRPC; `runRegistryLegacy` permite ejecutar la versión original para consultar el ejemplo base, no para la prueba principal de resiliencia.

### 3.2. Balanceo Round-Robin (C3)

`DistributedClient.java` ordena los nodos por dirección y puerto, mantiene la posición de rotación y selecciona el siguiente servidor cuando el usuario elige el modo automático. Después de una selección exitosa actualiza la posición y muestra el historial de los últimos ocho resultados. Con tres nodos locales activos, la secuencia verificada fue `TaskServer1 → TaskServer2 → TaskServer3 → TaskServer1 → TaskServer2 → TaskServer3`. El orden puede cambiar al utilizar otras IP o al variar los nodos disponibles.

### 3.3. Detección y tolerancia a fallos (C4)

Las RPC de TaskManager tienen un plazo de 5 segundos; las llamadas de Weather a consultas meteorológicas disponen de 12 segundos. Ante `UNAVAILABLE` o `DEADLINE_EXCEEDED`, el cliente puede consultar nuevamente el Registry y reenviar la misma solicitud a otro nodo que aún no haya intentado utilizar. El máximo es de tres intentos en total. Si no hay alternativas o el Registry no responde, informa del error y permite regresar al menú.

Para crear tareas se mantiene el mismo `requestId` (UUID) en cada reintento. TaskStore evita crear otra tarea con ese identificador y conserva la fecha de finalización si se repite `completeTask`. El cliente no reintenta automáticamente las operaciones `Joke/getJoke`, `Joke/setJoke` ni `RockPaperScissors/play`, ya que alteran el estado y una respuesta perdida podría provocar efectos duplicados.

## 4. Estructura del proyecto

```text
Evaluacion en Contacto con el Docente/
├── gradle/wrapper/
│   ├── gradle-wrapper.jar
│   └── gradle-wrapper.properties
├── lib/
│   └── Registry.jar
├── src/main/
│   ├── java/examples/
│   │   └── grpcClient/
│   │       ├── Node.java
│   │       ├── EchoClient.java
│   │       ├── AutoClient.java
│   │       ├── DistributedClient.java
│   │       ├── Register.java
│   │       ├── ResilientRegistryServer.java
│   │       ├── RegistryAnswerImpl.java
│   │       ├── EchoImpl.java
│   │       ├── JokeImpl.java
│   │       ├── RockPaperScissorsImpl.java
│   │       ├── WeatherImpl.java
│   │       ├── TaskManagerImpl.java
│   │       ├── SharedTaskManagerImpl.java
│   │       └── TaskStoreServer.java
│   └── proto/
│       ├── request.proto
│       ├── response.proto
│       └── services/
│           ├── echomessage.proto
│           ├── joke.proto
│           ├── rockpaperscissors.proto
│           ├── weather.proto
│           ├── taskmanager.proto
│           ├── registry.proto
│           ├── timer.proto
│           └── hometowns.proto
├── .gitattributes
├── .gitignore
├── build.gradle
├── settings.gradle
├── gradlew
├── gradlew.bat
└── README.md
```

El esquema muestra los archivos principales; se conservan también los ejemplos de registro y descubrimiento del proyecto base. Las clases Java generadas a partir de Protocol Buffers se crean automáticamente durante la compilación.

## 5. Requisitos y preparación

- JDK 17 (incluye `java` y `javac`).
- Gradle Wrapper 7.6.4, incluido en el repositorio. No es necesario instalar Gradle globalmente.
- Git, si se descarga mediante clonación del repositorio privado.
- Internet para descargar dependencias la primera vez y utilizar Weather (API Open-Meteo).
- Puertos TCP libres según el modo de ejecución.

Todos los comandos se ejecutan desde la carpeta `Evaluacion en Contacto con el Docente`, donde se encuentra `build.gradle`. Si se utiliza el ZIP, extraerlo y acceder directamente a la carpeta que contiene dicho archivo.

### Windows (PowerShell)

```powershell
git clone https://github.com/edxeb/uide_principios_sw_distribuido_edison_enriquez.git
cd "uide_principios_sw_distribuido_edison_enriquez/Evaluacion en Contacto con el Docente"
java -version
.\gradlew.bat clean build --console=plain
```

### Linux (Bash)

```bash
git clone https://github.com/edxeb/uide_principios_sw_distribuido_edison_enriquez.git
cd "uide_principios_sw_distribuido_edison_enriquez/Evaluacion en Contacto con el Docente"
java -version
./gradlew clean build --console=plain
```

La clonación requiere acceso autorizado al repositorio privado. Si el ZIP ya se ha extraído, no es necesario clonar. En Linux, si los permisos de ejecución del wrapper no se conservaron al extraer el ZIP, ejecutar `chmod +x gradlew`. Se espera `BUILD SUCCESSFUL` al finalizar la compilación. No ejecutar `clean` mientras haya componentes del mismo proyecto activos.

## 6. Ejecución local — Tareas 1 y 2

Esta modalidad no requiere Registry ni TaskStore. Los argumentos predeterminados permiten utilizar el nodo en `localhost:8000`. Abrir dos terminales en la carpeta del proyecto.

### Windows

Terminal 1 — servidor:

```powershell
.\gradlew.bat runNode --console=plain
```

Terminal 2 — cliente interactivo:

```powershell
.\gradlew.bat runClient --console=plain
```

### Linux

Terminal 1 — servidor:

```bash
./gradlew runNode --console=plain
```

Terminal 2 — cliente interactivo:

```bash
./gradlew runClient --console=plain
```

Si Gradle 7.6.4 está instalado globalmente, también pueden utilizarse los comandos del enunciado: `gradle runNode` y `gradle runClient`.

### 6.1. Guía de uso del cliente local

| Opción | Acción | Ejemplo de entrada |
|---:|---|---|
| 1 | Echo | `Hola gRPC` |
| 2 | Consultar chistes | `2` |
| 3 | Agregar chiste | `Un programador nunca pierde el hilo.` |
| 4 | Jugar RockPaperScissors | Nombre y opción de jugada |
| 5 | Ver clasificación | No requiere datos adicionales |
| 6 | Consultar clima por ciudad | `Quito` |
| 7 | Consultar clima por coordenadas | Latitud `-2.1709`, longitud `-79.9224` (en campos separados) |
| 8 | Listar ciudades | No requiere datos adicionales |
| 9 | Crear tarea | Título y descripción |
| 10 | Consultar tarea | UUID de una tarea existente |
| 11 | Listar tareas | Elegir el filtro del menú |
| 12 | Completar tarea | UUID de una tarea existente |
| 0 | Salir | Finaliza el cliente |

Para probar TaskManager, crear una tarea con el título `Preparar entrega` y descripción `Validar el sistema SDGT`. Conservar el UUID mostrado para consultarla, completarla y comprobar el cambio de estado. Cuando el cliente ofrezca usar la última tarea, basta con presionar Enter.

### 6.2. Modo automático sin Registry

Mantener el servidor local activo, salir del cliente interactivo con `0` y ejecutar en su terminal:

Windows:

```powershell
.\gradlew.bat runClient "-Pauto=1" --console=plain
```

Linux:

```bash
./gradlew runClient -Pauto=1 --console=plain
```

También es equivalente a `gradle runClient -Pauto=1` si Gradle está instalado. AutoClient realiza las doce operaciones con entradas predefinidas, muestra las respuestas y comprueba el estado, los filtros y la idempotencia de las tareas. En un servidor recién iniciado y con Internet disponible, el resultado verificado fue:

```text
Total ejecutadas: 12
Pruebas exitosas: 12
Pruebas fallidas: 0
RESULTADO: TODAS LAS PRUEBAS EXITOSAS
BUILD SUCCESSFUL
```

## 7. Ejecución distribuida local — Tarea 3

Este escenario permite evaluar todos los requisitos distribuidos desde un solo equipo, sin máquinas virtuales. Finalizar el cliente y detener el servidor del modo anterior con `Ctrl+C` antes de iniciar este escenario. Abrir seis terminales en la carpeta del proyecto. Ejecutar en el orden indicado y esperar que los tres TaskServers muestren `REGISTRO EXITOSO` antes de iniciar el cliente.

### Windows (PowerShell)

Terminal 1 — Registry:

```powershell
.\gradlew.bat runRegistry --console=plain
```

Terminal 2 — TaskStore:

```powershell
.\gradlew.bat runTaskStore --console=plain
```

Terminal 3 — TaskServer1:

```powershell
.\gradlew.bat runNode "-PregOn=true" "-PnodeName=TaskServer1" "-PservicePort=8000" --console=plain
```

Terminal 4 — TaskServer2:

```powershell
.\gradlew.bat runNode "-PregOn=true" "-PnodeName=TaskServer2" "-PservicePort=8001" --console=plain
```

Terminal 5 — TaskServer3:

```powershell
.\gradlew.bat runNode "-PregOn=true" "-PnodeName=TaskServer3" "-PservicePort=8002" --console=plain
```

Terminal 6 — cliente:

```powershell
.\gradlew.bat runClient "-PregOn=true" --console=plain
```

### Linux (Bash)

Ejecutar cada comando en una terminal independiente, en el mismo orden:

| Terminal | Comando |
|---|---|
| Registry | `./gradlew runRegistry --console=plain` |
| TaskStore | `./gradlew runTaskStore --console=plain` |
| TaskServer1 | `./gradlew runNode -PregOn=true -PnodeName=TaskServer1 -PservicePort=8000 --console=plain` |
| TaskServer2 | `./gradlew runNode -PregOn=true -PnodeName=TaskServer2 -PservicePort=8001 --console=plain` |
| TaskServer3 | `./gradlew runNode -PregOn=true -PnodeName=TaskServer3 -PservicePort=8002 --console=plain` |
| Cliente | `./gradlew runClient -PregOn=true --console=plain` |

### 7.1. Selección manual y consistencia

En el menú distribuido, elegir la operación por su nombre. Con las doce operaciones disponibles, las opciones de TaskManager son `6` (completeTask), `7` (createTask), `8` (getTask) y `9` (listTasks). El número puede variar si cambia el conjunto de servicios. El cliente muestra los servidores descubiertos y sus direcciones; seleccionar según el nombre mostrado.

| Paso | Operación | Nodo local | Resultado esperado |
|---:|---|---|---|
| 1 | `createTask` (7) | TaskServer1 (1) | Crear `Validar almacenamiento compartido`; guardar el UUID. |
| 2 | `getTask` (8) | TaskServer2 (2) | Recuperar la misma tarea; usar el UUID o Enter si se ofrece la última tarea. |
| 3 | `completeTask` (6) | TaskServer3 (3) | Completar la misma tarea. |
| 4 | `getTask` (8) | TaskServer1 (1) | Recuperar el estado `COMPLETADA`. |

Seleccionar `1. Actualizar servicios` después de cada operación para volver al menú. En modo distribuido no se necesita reiniciar el cliente para cambiar de servidor.

### 7.2. Demostración de Round-Robin

Con tres servidores registrados, seleccionar `listTasks` (9), la opción automática (4) y el filtro de todas las tareas (1). Repetir seis veces, seleccionando `1. Actualizar servicios` entre consultas. En un cliente recién iniciado y sin otras selecciones automáticas previas, el historial esperado es:

```text
1. TaskServer1 | localhost:8000
2. TaskServer2 | localhost:8001
3. TaskServer3 | localhost:8002
4. TaskServer1 | localhost:8000
5. TaskServer2 | localhost:8001
6. TaskServer3 | localhost:8002
```

### 7.3. Demostración de tolerancia a fallos

1. Seleccionar `createTask` y TaskServer1 manualmente. Introducir el título `Prueba de tolerancia a fallos` y esperar en el campo de descripción.
2. Detener TaskServer1 con `Ctrl+C`. Mantener activos Registry, TaskStore y los otros dos nodos.
3. Introducir inmediatamente la descripción en el cliente, antes de que caduque el registro del nodo detenido. El cliente debe detectar `UNAVAILABLE` o `DEADLINE_EXCEEDED`, consultar al Registry y reintentar la misma solicitud en otro nodo.
4. Verificar `RECUPERACION EXITOSA` y el nombre del servidor que respondió. Listar las tareas para comprobar que la nueva tarea aparece una sola vez.

Si el registro ya caducó al enviar la solicitud, el cliente seleccionará un nodo alternativo directamente; esta variante no demuestra el reintento de una RPC fallida. Para repetir la prueba, iniciar de nuevo TaskServer1 con su comando anterior y verificar su registro.

### 7.4. Recuperación del Registry

Con los TaskServers y TaskStore activos, detener únicamente Registry. Actualizar servicios en el cliente: se debe informar del error sin finalizar el cliente. Los TaskServers permanecen activos e intentan renovar su registro. Ejecutar de nuevo `runRegistry`, esperar los registros automáticos y actualizar los servicios desde el mismo cliente. Una consulta de tareas recuperará los datos previos siempre que TaskStore no se haya reiniciado.

## 8. Despliegue en Windows, Ubuntu y Linux Mint

Este escenario complementario se validó en dos máquinas virtuales de VirtualBox, usando una red Host-Only `192.168.56.0/24`. Los adaptadores originales de las máquinas virtuales se conservaron para el acceso a Internet. No se modificó el código fuente entre los sistemas operativos.

| Equipo | IP | Componente | Puerto TCP |
|---|---|---|---:|
| Windows 11 | `192.168.56.1` | Registry | 9002 |
| Windows 11 | `192.168.56.1` | TaskStore | 9100 |
| Windows 11 | `192.168.56.1` | Cliente | — |
| Ubuntu 26.04.1 LTS | `192.168.56.102` | TaskServer1 | 8000 |
| Linux Mint 22.3 | `192.168.56.101` | TaskServer2 | 8000 |
| Linux Mint 22.3 | `192.168.56.101` | TaskServer3 | 8001 |

### Adaptación a otros equipos (importante)

**Las direcciones IP del diagrama y de la tabla anterior son ejemplos reales del entorno de pruebas, no requisitos del sistema.** No es necesario utilizar las mismas direcciones, distribuciones Linux ni VirtualBox. También es posible evaluar las tres tareas en un único equipo siguiendo los apartados 6 y 7, sin cambiar ninguna IP.

Para ejecutar el escenario de varios equipos:

1. Conectar los equipos a una red privada común y comprobar que pueden comunicarse. En VirtualBox se puede utilizar un adaptador Host-Only adicional y conservar el adaptador que proporciona Internet.
2. Identificar la IPv4 de la interfaz compartida mediante `ipconfig` en Windows e `ip -br addr` en Linux. No utilizar la IP pública ni `localhost` para anunciar nodos remotos.
3. Sustituir los valores de ejemplo de las variables en los comandos de este apartado por las IP de los equipos propios. `IP_WINDOWS` representa el equipo que aloja Registry y TaskStore; `IP_NODO` representa el equipo que ejecuta cada TaskServer. Si ambos componentes centrales están en equipos distintos, indicar la dirección de cada uno en `-PregistryHost` y `-PstoreHost` respectivamente.
4. Verificar que los puertos estén libres y permitir el tráfico TCP necesario en los firewalls: 9002 y 9100 hacia el equipo central; 8000 y, donde corresponda, 8001 hacia los nodos. Registry debe poder consultar los nodos y el cliente debe poder acceder directamente a ellos. No desactivar los firewalls ni abrir puertos en el router hacia Internet.
5. Iniciar Registry y TaskStore, después los TaskServers y finalmente el cliente. Si las direcciones cambian, detener los componentes afectados, actualizar los parámetros y volver a iniciarlos.

**No se debe modificar ningún archivo Java ni `.proto` para cambiar las IP.** El archivo `build.gradle`, situado en la raíz de la carpeta de la evaluación, recibe los parámetros mediante `project.findProperty(...)` y los transmite a los programas Java. Las opciones se detallan en el apartado 8.5.

Ejemplo de regla de firewall en Windows (PowerShell como administrador, una sola vez). Cambiar la IP local y la subred por las del entorno propio antes de ejecutarla:

```powershell
$IP_WINDOWS = "192.168.56.1"
$SUBRED = "192.168.56.0/24"
New-NetFirewallRule -DisplayName "SDGT - Registry y TaskStore" -Direction Inbound -Action Allow -Protocol TCP -LocalPort 9002,9100 -LocalAddress $IP_WINDOWS -RemoteAddress $SUBRED -Profile Any
```

Si el firewall de Linux está activo, permitir también las conexiones hacia los puertos de sus TaskServers desde el equipo del Registry y el cliente. Comprobar desde cada Linux que los dos servicios centrales están accesibles después de iniciarlos en Windows (ajustar la IP):

```bash
IP_WINDOWS="192.168.56.1"
for port in 9002 9100; do
    if timeout 5 bash -c "echo > /dev/tcp/$IP_WINDOWS/$port"; then
        echo "Puerto $port: ACCESIBLE"
    else
        echo "Puerto $port: NO ACCESIBLE"
    fi
done
```

### 8.1. Windows — Registry y TaskStore

Terminal Registry:

```powershell
.\gradlew.bat runRegistry --console=plain
```

Terminal TaskStore:

```powershell
.\gradlew.bat runTaskStore "-PstorePort=9100" --console=plain
```

### 8.2. Ubuntu — TaskServer1

En la carpeta del proyecto clonado, sustituir las dos IP de ejemplo por las correspondientes a los equipos propios:

```bash
IP_WINDOWS="192.168.56.1"
IP_NODO="192.168.56.102"
./gradlew runNode -PregOn=true -PnodeName=TaskServer1 "-PserviceHost=$IP_NODO" -PservicePort=8000 "-PregistryHost=$IP_WINDOWS" -PgrpcPort=9002 "-PstoreHost=$IP_WINDOWS" -PstorePort=9100 --console=plain
```

### 8.3. Linux Mint — TaskServer2 y TaskServer3

Abrir dos terminales en la carpeta del proyecto. Ajustar las variables en ambas; los dos nodos comparten IP, pero deben tener puertos distintos.

Terminal 1:

```bash
IP_WINDOWS="192.168.56.1"
IP_NODO="192.168.56.101"
./gradlew runNode -PregOn=true -PnodeName=TaskServer2 "-PserviceHost=$IP_NODO" -PservicePort=8000 "-PregistryHost=$IP_WINDOWS" -PgrpcPort=9002 "-PstoreHost=$IP_WINDOWS" -PstorePort=9100 --console=plain
```

Terminal 2:

```bash
IP_WINDOWS="192.168.56.1"
IP_NODO="192.168.56.101"
./gradlew runNode -PregOn=true -PnodeName=TaskServer3 "-PserviceHost=$IP_NODO" -PservicePort=8001 "-PregistryHost=$IP_WINDOWS" -PgrpcPort=9002 "-PstoreHost=$IP_WINDOWS" -PstorePort=9100 --console=plain
```

### 8.4. Windows — Cliente distribuido

Cuando los tres nodos estén registrados, ajustar la IP del Registry a la del equipo que lo aloja:

```powershell
$IP_WINDOWS = "192.168.56.1"
.\gradlew.bat runClient "-PregOn=true" "-PregistryHost=$IP_WINDOWS" "-PgrpcPort=9002" --console=plain
```

Con los tres nodos activos, el orden observado por dirección y puerto fue TaskServer2, TaskServer3 y TaskServer1. Para seleccionar Ubuntu manualmente, elegir TaskServer1 (`192.168.56.102:8000`), no un número fijo sin revisar el menú. La opción Round-Robin es la que sigue al último nodo. Se realizaron seis consultas y se comprobó la secuencia `2 → 3 → 1 → 2 → 3 → 1`. Al interrumpir Ubuntu, el cliente recuperó una operación de creación mediante TaskServer2 en Linux Mint tras detectar `DEADLINE_EXCEEDED`.

### 8.5. Parámetros de configuración

| Parámetro Gradle | Valor predeterminado | Función |
|---|---|---|
| `-PregOn` | `false` | Activa el modo distribuido cuando vale `true`. |
| `-Pauto` | `0` | Con `1` ejecuta AutoClient en modo directo. Utilizar con Registry desactivado. |
| `-PregistryHost` | `localhost` | Dirección del Registry. |
| `-PgrpcPort` | `9002` | Puerto gRPC del Registry. |
| `-PserviceHost` | `localhost` | Dirección anunciada por el nodo; destino del cliente local. |
| `-PservicePort` | `8000` | Puerto del nodo; destino del cliente local. |
| `-PnodeName` | `test` | Nombre del nodo. |
| `-PstoreHost` | Igual a `registryHost` | Dirección de TaskStore. |
| `-PstorePort` | `9100` | Puerto de TaskStore. |

En PowerShell, encerrar entre comillas los argumentos `-P...` que contengan direcciones IP para evitar su interpretación como argumentos separados. En Bash se pueden utilizar como aparecen en los comandos anteriores. Las propiedades de Gradle distinguen mayúsculas y minúsculas.

### 8.6. Ubicación de la configuración en el código (referencia)

En `build.gradle`, las secciones de configuración del Registry, del nodo de servicios y del almacenamiento compartido contienen los valores predeterminados:

```groovy
def registryHost = project.findProperty('registryHost') ?: 'localhost'
def grpcPort = project.findProperty('grpcPort') ?: '9002'
def serviceHost = project.findProperty('serviceHost') ?: 'localhost'
def servicePort = project.findProperty('servicePort') ?: '8000'
def nodeName = project.findProperty('nodeName') ?: 'test'
def storeHost = project.findProperty('storeHost') ?: registryHost
def storePort = project.findProperty('storePort') ?: '9100'
```

Estas líneas son una referencia para localizar la configuración existente, no un bloque que deba añadirse o reemplazarse. Se recomienda conservar los valores predeterminados para que las pruebas locales sigan funcionando en cualquier equipo. Las opciones `-P` de los comandos tienen prioridad sobre dichos valores.

| Archivo | Uso de los parámetros |
|---|---|
| `build.gradle` | Lee las propiedades y pasa los argumentos a `runRegistry`, `runTaskStore`, `runNode` y `runClient`. |
| `src/main/java/examples/grpcClient/Node.java` | Recibe la dirección anunciada, el puerto del nodo y las conexiones a Registry y TaskStore. |
| `src/main/java/examples/grpcClient/Register.java` | Utiliza la dirección del Registry y anuncia la dirección y el puerto del nodo. |
| `src/main/java/examples/grpcClient/SharedTaskManagerImpl.java` | Conecta con TaskStore utilizando la dirección y el puerto recibidos. |
| `src/main/java/examples/grpcClient/DistributedClient.java` | Se conecta al Registry indicado; descubre las direcciones de los TaskServers dinámicamente. |
| `src/main/java/examples/grpcClient/EchoClient.java` y `AutoClient.java` | Utilizan la dirección y el puerto del servidor directo en modo local. |

Si se decide modificar los puertos, usar los mismos valores en el proceso que escucha, los procesos que se conectan y las reglas del firewall. No es necesario editar el código fuente ni recompilar por un cambio de IP: basta con ajustar los argumentos y reiniciar los procesos correspondientes.

## 9. Resultados y verificación

| Prueba | Resultado observado |
|---|---|
| Tarea 1: modo automático | 8 pruebas exitosas, 0 fallidas. |
| Tarea 2 y validación final local en Windows | 12 pruebas exitosas, 0 fallidas. |
| Validación de entradas | Opciones y coordenadas inválidas rechazadas; el cliente permaneció operativo. |
| Registro y descubrimiento | Tres nodos registrados y doce operaciones de aplicación descubiertas. Cada nodo anuncia además cuatro métodos de la interfaz Registry. |
| Consistencia entre nodos | Creación en TaskServer1, consulta en TaskServer2, finalización en TaskServer3 y consulta del estado completado en TaskServer1. |
| Balanceo local y multiplataforma | Dos ciclos de tres nodos, seis solicitudes atendidas en cada escenario. |
| Fallo de nodo local | `UNAVAILABLE`; creación recuperada en el segundo intento mediante TaskServer2. |
| Interrupción del Registry | El cliente informó del error; los nodos recuperaron su registro tras reiniciar Registry sin reiniciarlos. |
| Compilación desde clonación limpia | `BUILD SUCCESSFUL` en Ubuntu (41 s) y Linux Mint (33 s), con Gradle Wrapper 7.6.4 y Java 17. |
| Recuperación distribuida | `DEADLINE_EXCEEDED` al interrumpir el nodo de Ubuntu; solicitud recuperada por TaskServer2 en Linux Mint. |

Las pruebas automáticas se ejecutan mediante AutoClient (`runClient -Pauto=1`); no corresponden a una suite JUnit. Los resultados se obtuvieron con el código funcional publicado en GitHub y las pruebas realizadas en los tres sistemas operativos.

## 10. Alcance y limitaciones

Se implementaron las tres tareas del enunciado, incluyendo los dos servicios adicionales, TaskManager, el modo automático, el descubrimiento dinámico, el balanceo y el failover de TaskServers. No se implementaron Timer ni Hometowns porque el enunciado requiere seleccionar dos de los cuatro servicios adicionales.

- Registry y TaskStore son componentes centralizados sin replicación. El sistema tolera fallos de TaskServers mientras exista otro nodo accesible y los componentes centrales permanezcan disponibles.
- TaskStore conserva los datos en memoria; al detenerlo o reiniciarlo se pierden las tareas. No se implementó persistencia en disco.
- Durante una caída del Registry no se pueden realizar nuevos descubrimientos; el cliente informa del error y los nodos se registran nuevamente al recuperarlo.
- Joke y RockPaperScissors mantienen su estado por nodo. La consistencia compartida se aplica únicamente a TaskManager.
- Weather necesita conexión a Internet y disponibilidad de Open-Meteo.
- No se reintentan automáticamente operaciones no idempotentes que podrían duplicar efectos. Las comunicaciones se realizan sin TLS en el entorno privado de demostración; no se ha configurado autenticación de servicios para producción.

## 11. Referencias

- Enunciado y rúbrica de Evaluación en Contacto con el Docente, UIDE.
- Código base `gRPC_smallFix` y material de apoyo de la asignatura.
- [gRPC](https://grpc.io/)
- [Protocol Buffers](https://protobuf.dev/)
- [Gradle](https://gradle.org/)
- [Open-Meteo](https://open-meteo.com/)
