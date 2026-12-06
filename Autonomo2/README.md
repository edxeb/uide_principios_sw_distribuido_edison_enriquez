
# Aprendizaje Autónomo 2

## Juego cliente-servidor con TCP, UDP y JSON

**Estudiante:** Edison Enríquez  
**Asignatura:** Principios de Sistemas de Software Distribuido  
**Universidad:** Universidad Internacional del Ecuador (UIDE)

## 1. Descripción

Aplicación cliente-servidor desarrollada en Java para identificar personajes cinematográficos mediante imágenes y frases.

La implementación TCP permite desarrollar una partida completa con un límite de 60 segundos, puntuaciones según los intentos y una tabla de clasificación.

La implementación UDP permite solicitar el nombre de un personaje y recibir su imagen correspondiente.

Ambas implementaciones utilizan JSON como formato de intercambio de información.

## 2. Requisitos implementados

- [x] Cliente y servidor TCP.
- [x] Cliente y servidor UDP.
- [x] Comunicación mediante JSON.
- [x] Interfaz gráfica mediante Java Swing.
- [x] Cinco personajes con cuatro frases por personaje.
- [x] Transmisión de imágenes mediante Base64.
- [x] Comandos guess, more y next.
- [x] Temporizador de 60 segundos.
- [x] Victoria al acertar tres frases distintas.
- [x] Imágenes de victoria y derrota.
- [x] Puntuación según la cantidad de intentos.
- [x] Tabla de clasificación persistente.
- [x] Continuidad de partidas.
- [x] Manejo de errores y desconexiones.
- [x] Compilación y ejecución mediante Gradle.
- [x] Pruebas locales y entre máquinas virtuales.

## 3. Tecnologías utilizadas

- Java JDK 17.
- Java Swing.
- Java Sockets.
- Gradle Wrapper 8.14.3.
- Biblioteca org.json.
- JSON y Base64.
- Git y GitHub.
- Oracle VirtualBox.

## 4. Estructura del proyecto

```text
Autonomo2/
├── data/
│   └── characters.json
├── docs/
│   └── uml-principal.png
├── img/
│   ├── darth_vader.jpg
│   ├── defeat.jpg
│   ├── jack_sparrow.jpg
│   ├── pennywise.jpg
│   ├── shrek.jpg
│   ├── spiderman.jpg
│   └── victory.jpg
├── tcp/
│   ├── src/main/java/
│   │   ├── client/
│   │   ├── game/
│   │   └── server/
│   └── build.gradle
├── udp/
│   ├── src/main/java/
│   │   ├── client/
│   │   └── server/
│   └── build.gradle
├── gradle/
├── gradlew
├── gradlew.bat
├── build.gradle
├── settings.gradle
└── README.md
```

El archivo data/leaderboard.json se genera automáticamente al finalizar las partidas.

## 5. Compilación y ejecución

### Requisitos previos

- Java JDK 17.
- Entorno gráfico para ejecutar los clientes.
- Conexión a Internet durante la primera descarga de las dependencias.

No es necesario instalar Gradle globalmente.

### Descargar el repositorio

```bash
git clone https://github.com/edxeb/uide_principios_sw_distribuido_edison_enriquez.git
cd uide_principios_sw_distribuido_edison_enriquez/Autonomo2
```

### Windows

Compilar:

```powershell
.\gradlew.bat build
```

Servidor TCP:

```powershell
.\gradlew.bat :tcp:runServer
```

Cliente TCP:

```powershell
.\gradlew.bat :tcp:runClient
```

Servidor UDP:

```powershell
.\gradlew.bat :udp:runServer
```

Cliente UDP:

```powershell
.\gradlew.bat :udp:runClient
```

### Linux

Otorgar permisos de ejecución:

```bash
chmod +x gradlew
```

Compilar:

```bash
./gradlew build
```

Servidor TCP:

```bash
./gradlew :tcp:runServer
```

Cliente TCP:

```bash
./gradlew :tcp:runClient
```

Servidor UDP:

```bash
./gradlew :udp:runServer
```

Cliente UDP:

```bash
./gradlew :udp:runClient
```

El servidor y el cliente deben ejecutarse en terminales independientes.

### Configuración de red

Los clientes utilizan localhost y el puerto 8080 de forma predeterminada.

Para conectarse a un servidor remoto:

```bash
./gradlew :tcp:runClient --args="10.10.24.4 8080"
```

```bash
./gradlew :udp:runClient --args="10.10.24.4 8080"
```

También es posible configurar el puerto del servidor:

```bash
./gradlew :tcp:runServer --args="8080"
```

```bash
./gradlew :udp:runServer --args="8080"
```

En Windows se utiliza gradlew.bat en lugar de gradlew.

## 6. Mecánica del juego TCP

El jugador ingresa su nombre y recibe una imagen y una frase.

Las acciones disponibles son:

| Acción | Descripción |
|---|---|
| guess | Enviar el nombre del personaje. |
| more | Solicitar otra frase del mismo personaje. |
| next | Avanzar al siguiente personaje. |

El jugador dispone de 60 segundos para acertar tres frases distintas.

Se aceptan nombres alternativos y se ignoran las diferencias entre mayúsculas, minúsculas y tildes.

### Puntuación

| Intento | Puntos |
|---|---:|
| Primero | 100 |
| Segundo | 75 |
| Tercero | 50 |
| Cuarto o posterior | 25 |

La puntuación máxima por partida es de 300 puntos.

Una frase previamente acertada no genera puntos adicionales.

Al finalizar, se presenta la imagen del resultado, la tabla de clasificación y la opción de continuar jugando o salir.

## 7. Protocolo JSON

Los mensajes utilizan codificación UTF-8.

En TCP, cada mensaje JSON termina con un salto de línea. En UDP, cada datagrama contiene un mensaje JSON completo.

### Estructura general

```json
{
    "type": "hello",
    "requestId": "r1",
    "payload": {
        "name": "Edison"
    }
}
```

| Campo | Tipo | Descripción |
|---|---|---|
| type | String | Tipo de solicitud o respuesta. |
| requestId | String | Identificador de la solicitud. |
| payload | Object | Datos asociados al mensaje. |

### Solicitudes TCP

| Tipo | Payload | Descripción |
|---|---|---|
| hello | name: String | Inicia una partida. |
| guess | name: String | Envía una respuesta. |
| more | Objeto vacío | Solicita otra frase. |
| next | Objeto vacío | Cambia de personaje. |
| status | Objeto vacío | Consulta el estado y tiempo restante. |
| restart | Objeto vacío | Inicia otra partida. |
| quit | Objeto vacío | Finaliza la conexión. |

### Respuestas TCP

| Tipo | Descripción |
|---|---|
| welcome | Inicio de partida con imagen y frase. |
| guessResult | Resultado del intento. |
| clue | Nueva frase e imagen. |
| status | Estado actual de la partida. |
| gameOver | Resultado final y clasificación. |
| error | Error controlado. |
| bye | Confirmación de desconexión. |

### Ejemplo de respuesta del jugador

```json
{
    "type": "guess",
    "requestId": "r2",
    "payload": {
        "name": "Shrek"
    }
}
```

### Ejemplo de respuesta del servidor

```json
{
    "type": "guessResult",
    "requestId": "r2",
    "payload": {
        "message": "Respuesta correcta.",
        "phrase": "Los ogros son como las cebollas.",
        "correctCount": 1,
        "attempts": 1,
        "score": 100,
        "remainingSeconds": 45,
        "won": false,
        "lost": false
    }
}
```

### Campos adicionales de respuesta

| Campo | Tipo | Descripción |
|---|---|---|
| message | String | Información para el jugador. |
| phrase | String | Frase actual. |
| image | String | Imagen codificada en Base64. |
| imageFormat | String | Formato de imagen JPG. |
| correctCount | Integer | Cantidad de frases acertadas. |
| attempts | Integer | Intentos de la frase actual. |
| score | Integer | Puntuación acumulada. |
| remainingSeconds | Integer | Tiempo restante. |
| won | Boolean | Indica victoria. |
| lost | Boolean | Indica derrota. |
| result | String | victory o defeat. |
| leaderboard | Array | Clasificación de jugadores. |

El campo leaderboard contiene objetos con el nombre y la mejor puntuación de cada jugador.

### Ejemplo de error

```json
{
    "type": "error",
    "requestId": "r3",
    "payload": {
        "code": "NO_MORE_HINTS",
        "message": "No existen mas frases."
    }
}
```

### Códigos de error TCP

- NOT_STARTED
- ALREADY_STARTED
- INVALID_NAME
- GAME_IN_PROGRESS
- NO_MORE_HINTS
- UNKNOWN_COMMAND
- INVALID_REQUEST

### Comunicación UDP

El cliente solicita la imagen de un personaje:

```json
{
    "type": "imageRequest",
    "requestId": "u1",
    "payload": {
        "name": "Vader"
    }
}
```

El servidor responde:

```json
{
    "type": "imageResponse",
    "requestId": "u1",
    "payload": {
        "name": "Darth Vader",
        "imageFormat": "jpg",
        "image": "BASE64_DE_LA_IMAGEN"
    }
}
```

El valor Base64 se encuentra abreviado en este ejemplo. Durante la ejecución se transmite el contenido completo de la imagen.

Códigos de error UDP:

- CHARACTER_NOT_FOUND
- UNKNOWN_COMMAND
- INVALID_REQUEST
- IMAGE_TOO_LARGE

El cliente UDP utiliza un tiempo de espera de cinco segundos.

## 8. Diagrama UML

```mermaid
classDiagram
    class TcpClient["Client - TCP"] {
        -Socket socket
        -String host
        -int port
        -sendRequest()
        -processResponse()
        -showImage()
        -showResult()
    }

    class TcpServer["Server - TCP"] {
        +main()
        -handleClient()
        -sendState()
        -sendResult()
        -sendError()
    }

    class GameSession {
        -int characterIndex
        -int phraseIndex
        -int score
        +start()
        +guess()
        +more()
        +next()
        +getCorrectCount()
        +getRemainingSeconds()
        +getScore()
        +hasWon()
        +hasLost()
    }

    class CharacterCatalog {
        -List characters
        +getCharacters()
    }

    class MovieCharacter {
        -String id
        -String name
        -List aliases
        -String image
        -List phrases
        +matches()
    }

    class Leaderboard {
        -Path file
        -Map scores
        +register()
        +getRanking()
        -save()
    }

    class UdpClient["Client - UDP"] {
        +main()
        -requestImage()
    }

    class UdpServer["Server - UDP"] {
        +main()
        -findCharacter()
        -normalize()
        -error()
    }

    TcpClient ..> TcpServer : TCP / JSON
    TcpServer --> GameSession
    TcpServer --> CharacterCatalog
    TcpServer --> Leaderboard
    GameSession --> CharacterCatalog
    GameSession --> MovieCharacter
    CharacterCatalog "1" o-- "*" MovieCharacter
    UdpClient ..> UdpServer : UDP / JSON
```


### Diagrama UML en formato PNG

El diagrama también se encuentra disponible en formato PNG para su consulta o descarga.

[Ver diagrama UML](docs/uml-principal.png)


## 9. Pruebas de funcionamiento

Se realizaron pruebas locales en Windows y pruebas de comunicación entre dos máquinas virtuales.

| Equipo | Sistema operativo | Dirección IP |
|---|---|---|
| Servidor | Ubuntu | 10.10.24.4 |
| Cliente | Linux Mint | 10.10.24.3 |

Red virtual: 10.10.24.0/24.

Puerto utilizado: 8080.

Las pruebas permitieron verificar el intercambio de mensajes JSON, la transmisión de imágenes, los comandos del juego, el temporizador, las puntuaciones y la comunicación entre equipos independientes.

## 10. Resultados

La implementación TCP permite desarrollar partidas completas, controlar el estado del juego desde el servidor y conservar las mejores puntuaciones.

La implementación UDP permite consultar personajes y recibir imágenes sin establecer una conexión persistente.

Ambas implementaciones utilizan el mismo catálogo de personajes y recursos gráficos.
