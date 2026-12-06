
package client;

import org.json.JSONArray;
import org.json.JSONObject;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

public class Client extends JFrame {

    private final String host;
    private final int port;

    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;

    private boolean busy;
    private boolean connected;
    private boolean finished;
    private boolean closing;

    private final JLabel imageLabel =
            new JLabel("Cargando imagen...", SwingConstants.CENTER);

    private final JTextArea phraseArea = new JTextArea(3, 30);

    private final JLabel timeLabel = new JLabel("Tiempo: 60 s");
    private final JLabel correctLabel = new JLabel("Aciertos: 0 / 3");
    private final JLabel scoreLabel = new JLabel("Puntos: 0");
    private final JLabel attemptsLabel = new JLabel("Intentos: 0");
    private final JLabel statusLabel = new JLabel("Conectando...");

    private final JTextField answerField = new JTextField();

    private final JButton guessButton = new JButton("Adivinar");
    private final JButton moreButton = new JButton("Otra frase");
    private final JButton nextButton = new JButton("Siguiente");

    private final JButton restartButton = new JButton("Si, continuar");
    private final JButton exitButton = new JButton("No, salir");

    private final JPanel gameControls = new JPanel();
    private final JPanel resultControls = new JPanel();

    private final DefaultTableModel rankingModel =
            new DefaultTableModel(
                    new String[]{"Posicion", "Jugador", "Puntos"}, 0) {

                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    private final JTable rankingTable = new JTable(rankingModel);
    private final JPanel rankingPanel = new JPanel(new BorderLayout());

    private final Timer timer;

    public Client(String host, int port, String playerName) {

        this.host = host;
        this.port = port;

        setTitle("Juego de personajes - Cliente TCP");
        setSize(720, 650);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        JPanel main = new JPanel(new BorderLayout(10, 10));
        main.setBorder(new EmptyBorder(15, 15, 15, 15));

        // Encabezado
        JLabel title = new JLabel(
                "¿Quién dijo esta frase?",
                SwingConstants.CENTER);

        title.setFont(new Font("SansSerif", Font.BOLD, 24));

        JPanel counters = new JPanel(new GridLayout(1, 3, 10, 10));

        counters.add(timeLabel);
        counters.add(correctLabel);
        counters.add(scoreLabel);

        JPanel header = new JPanel(new BorderLayout(5, 10));

        header.add(title, BorderLayout.NORTH);
        header.add(counters, BorderLayout.SOUTH);

        main.add(header, BorderLayout.NORTH);

        // Imagen y frase
        imageLabel.setPreferredSize(new Dimension(300, 300));

        phraseArea.setEditable(false);
        phraseArea.setLineWrap(true);
        phraseArea.setWrapStyleWord(true);
        phraseArea.setOpaque(false);
        phraseArea.setFont(
                new Font("SansSerif", Font.ITALIC, 17));

        JPanel content = new JPanel(new BorderLayout(10, 10));

        content.add(imageLabel, BorderLayout.CENTER);
        content.add(phraseArea, BorderLayout.SOUTH);

        // Tabla de clasificacion
        rankingPanel.setBorder(
                BorderFactory.createTitledBorder(
                        "Tabla de clasificacion"));

        rankingPanel.setPreferredSize(new Dimension(300, 250));

        rankingPanel.add(
                new JScrollPane(rankingTable),
                BorderLayout.CENTER);

        rankingPanel.setVisible(false);

        content.add(rankingPanel, BorderLayout.EAST);

        main.add(content, BorderLayout.CENTER);

        // Controles de la partida
        JPanel buttons = new JPanel(new GridLayout(1, 3, 8, 8));

        buttons.add(guessButton);
        buttons.add(moreButton);
        buttons.add(nextButton);

        gameControls.setLayout(new GridLayout(0, 1, 5, 5));

        gameControls.add(new JLabel("Nombre del personaje:"));
        gameControls.add(answerField);
        gameControls.add(buttons);
        gameControls.add(attemptsLabel);

        // Controles al finalizar la partida
        resultControls.setLayout(new GridLayout(0, 1, 5, 5));

        resultControls.add(new JLabel(
                "¿Deseas continuar jugando?",
                SwingConstants.CENTER));

        JPanel resultButtons =
                new JPanel(new GridLayout(1, 2, 10, 10));

        resultButtons.add(restartButton);
        resultButtons.add(exitButton);

        resultControls.add(resultButtons);
        resultControls.setVisible(false);

        JPanel controls = new JPanel(new BorderLayout(5, 10));

        controls.add(gameControls, BorderLayout.NORTH);
        controls.add(resultControls, BorderLayout.CENTER);
        controls.add(statusLabel, BorderLayout.SOUTH);

        main.add(controls, BorderLayout.SOUTH);

        setContentPane(main);

        // Acciones del jugador
        guessButton.addActionListener(e -> guess());

        answerField.addActionListener(e -> guess());

        moreButton.addActionListener(e ->
                sendRequest("more", new JSONObject()));

        nextButton.addActionListener(e ->
                sendRequest("next", new JSONObject()));

        restartButton.addActionListener(e ->
                sendRequest("restart", new JSONObject()));

        exitButton.addActionListener(e -> requestClose());

        // Consultar el tiempo al servidor cada segundo
        timer = new Timer(1000, e -> {

            if (connected && !busy && !finished && !closing) {
                sendRequest("status", new JSONObject());
            }
        });

        addWindowListener(new WindowAdapter() {

            @Override
            public void windowClosing(WindowEvent e) {
                requestClose();
            }
        });

        updateControls();

        setVisible(true);

        sendRequest("hello",
                new JSONObject().put("name", playerName));
    }

    private void connect() throws IOException {

        socket = new Socket();

        socket.connect(
                new InetSocketAddress(host, port), 5000);

        socket.setSoTimeout(10000);

        reader = new BufferedReader(
                new InputStreamReader(
                        socket.getInputStream(),
                        StandardCharsets.UTF_8));

        writer = new PrintWriter(
                new OutputStreamWriter(
                        socket.getOutputStream(),
                        StandardCharsets.UTF_8), true);
    }

    private void guess() {

        if (busy || !connected || finished || closing) {
            return;
        }

        String answer = answerField.getText().trim();

        if (answer.isEmpty()) {
            statusLabel.setText(
                    "Ingrese el nombre del personaje.");
            return;
        }

        sendRequest("guess",
                new JSONObject().put("name", answer));
    }

    private void sendRequest(String type, JSONObject payload) {

        if (busy) {
            return;
        }

        busy = true;

        updateControls();

        String requestId = UUID.randomUUID().toString();

        JSONObject request = new JSONObject()
                .put("type", type)
                .put("requestId", requestId)
                .put("payload", payload);

        SwingWorker<JSONObject, Void> worker =
                new SwingWorker<>() {

            @Override
            protected JSONObject doInBackground()
                    throws Exception {

                try {

                    if (socket == null) {
                        connect();
                    }

                    writer.println(request.toString());

                    if (writer.checkError()) {
                        throw new IOException(
                                "No se pudo enviar la solicitud.");
                    }

                    if (!"status".equals(type)) {
                        System.out.println("Enviado: " + type
                                + " [" + requestId + "]");
                    }

                    String line = reader.readLine();

                    if (line == null) {
                        throw new IOException(
                                "El servidor cerro la conexion.");
                    }

                    JSONObject response = new JSONObject(line);

                    if (!requestId.equals(
                            response.getString("requestId"))) {

                        throw new IOException(
                                "Identificador incorrecto.");
                    }

                    if ("quit".equals(type)) {
                        closeConnection();
                    }

                    return response;

                } catch (Exception e) {

                    closeConnection();

                    throw e;
                }
            }

            @Override
            protected void done() {

                busy = false;

                try {

                    JSONObject response = get();

                    String responseType =
                            response.getString("type");

                    if ("bye".equals(responseType)) {

                        connected = false;

                        timer.stop();

                        dispose();

                        return;
                    }

                    if ("hello".equals(type)
                            && "error".equals(responseType)) {

                        throw new IOException(
                                response.getJSONObject("payload")
                                        .optString("message"));
                    }

                    connected = true;

                    processResponse(response);

                } catch (Exception e) {

                    connected = false;

                    timer.stop();

                    closeConnection();

                    statusLabel.setText(
                            "Error de comunicacion.");

                    if (!closing) {

                        Throwable cause = e.getCause();

                        JOptionPane.showMessageDialog(
                                Client.this,
                                cause != null
                                        ? cause.getMessage()
                                        : e.getMessage(),
                                "Error de conexion",
                                JOptionPane.ERROR_MESSAGE);
                    }
                }

                updateControls();

                if (closing) {
                    requestClose();
                }
            }
        };

        worker.execute();
    }

    private void processResponse(JSONObject response) {

        String type = response.getString("type");

        JSONObject payload =
                response.getJSONObject("payload");

        if (!"status".equals(type)) {
            System.out.println("Recibido: " + type);
        }

        if ("error".equals(type)) {

            statusLabel.setText(
                    payload.optString("message"));

            return;
        }

        updateCounters(payload);

        // La consulta de tiempo no modifica
        // la respuesta que el jugador esta escribiendo
        if ("status".equals(type)) {
            return;
        }

        if ("welcome".equals(type)) {

            finished = false;

            gameControls.setVisible(true);
            resultControls.setVisible(false);
            rankingPanel.setVisible(false);

            rankingModel.setRowCount(0);

            timer.start();
        }

        if (payload.has("phrase")) {
            phraseArea.setText(
                    payload.getString("phrase"));
        }

        if (payload.has("image")) {
            showImage(payload.getString("image"));
        }

        if (payload.has("message")) {
            statusLabel.setText(
                    payload.getString("message"));
        }

        answerField.setText("");

        if ("gameOver".equals(type)) {
            showResult(payload);
        }

        revalidate();
        repaint();
    }

    private void updateCounters(JSONObject payload) {

        int remaining =
                payload.optInt("remainingSeconds", 60);

        timeLabel.setText(
                "Tiempo: " + remaining + " s");

        timeLabel.setForeground(
                remaining <= 10
                        ? Color.RED
                        : Color.BLACK);

        correctLabel.setText(
                "Aciertos: "
                        + payload.optInt("correctCount")
                        + " / 3");

        scoreLabel.setText(
                "Puntos: " + payload.optInt("score"));

        attemptsLabel.setText(
                "Intentos: " + payload.optInt("attempts"));
    }

    private void showImage(String encodedImage) {

        byte[] bytes = Base64.getDecoder()
                .decode(encodedImage);

        ImageIcon icon = new ImageIcon(bytes);

        if (icon.getIconWidth() <= 0
                || icon.getIconHeight() <= 0) {

            imageLabel.setIcon(null);
            imageLabel.setText("Imagen no disponible.");

            return;
        }

        double scale = Math.min(
                300.0 / icon.getIconWidth(),
                300.0 / icon.getIconHeight());

        int width = Math.max(
                1, (int) (icon.getIconWidth() * scale));

        int height = Math.max(
                1, (int) (icon.getIconHeight() * scale));

        Image scaled = icon.getImage()
                .getScaledInstance(
                        width, height, Image.SCALE_SMOOTH);

        imageLabel.setText("");

        imageLabel.setIcon(new ImageIcon(scaled));
    }

    private void showResult(JSONObject payload) {

        finished = true;

        timer.stop();

        boolean won = payload.optBoolean("won");

        phraseArea.setText(won
                ? "¡Felicidades! Has ganado la partida."
                : "Tiempo agotado. Has perdido la partida.");

        statusLabel.setText(
                "Puntuacion final: "
                        + payload.optInt("score"));

        rankingModel.setRowCount(0);

        JSONArray ranking =
                payload.optJSONArray("leaderboard");

        if (ranking != null) {

            for (int i = 0; i < ranking.length(); i++) {

                JSONObject player =
                        ranking.getJSONObject(i);

                rankingModel.addRow(new Object[]{
                        i + 1,
                        player.getString("name"),
                        player.getInt("score")
                });
            }
        }

        gameControls.setVisible(false);

        rankingPanel.setVisible(true);

        resultControls.setVisible(true);

        updateControls();
    }

    private void updateControls() {

        boolean playing =
                connected && !finished && !closing;

        guessButton.setEnabled(playing && !busy);
        moreButton.setEnabled(playing && !busy);
        nextButton.setEnabled(playing && !busy);

        answerField.setEnabled(playing);

        restartButton.setEnabled(
                connected && finished && !busy && !closing);

        exitButton.setEnabled(!busy && !closing);
    }

    private void requestClose() {

        closing = true;

        timer.stop();

        updateControls();

        if (busy) {
            return;
        }

        if (connected) {

            sendRequest("quit", new JSONObject());

        } else {

            closeConnection();

            dispose();
        }
    }

    private void closeConnection() {

        try {

            if (socket != null) {
                socket.close();
            }

        } catch (IOException ignored) {
        }

        socket = null;
    }

    public static void main(String[] args) {

        String host = args.length > 0
                ? args[0] : "localhost";

        int port = args.length > 1
                ? Integer.parseInt(args[1]) : 8080;

        SwingUtilities.invokeLater(() -> {

            String name = JOptionPane.showInputDialog(
                    null,
                    "Ingrese su nombre:",
                    "Juego de personajes",
                    JOptionPane.QUESTION_MESSAGE);

            if (name == null || name.isBlank()) {
                return;
            }

            new Client(host, port, name.trim());
        });
    }
}
