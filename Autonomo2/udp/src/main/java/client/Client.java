
package client;

import org.json.JSONObject;

import javax.swing.*;
import java.awt.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

public class Client {

    private static final int BUFFER_SIZE = 65507;

    public static void main(String[] args) {

        String host = args.length > 0
                ? args[0] : "localhost";

        int port = args.length > 1
                ? Integer.parseInt(args[1]) : 8080;

        SwingUtilities.invokeLater(() -> {

            String name = JOptionPane.showInputDialog(
                    null,
                    "Ingrese el nombre del personaje:",
                    "Cliente UDP",
                    JOptionPane.QUESTION_MESSAGE);

            if (name == null || name.isBlank()) {
                return;
            }

            requestImage(host, port, name.trim());
        });
    }

    private static void requestImage(
            String host, int port, String name) {

        SwingWorker<JSONObject, Void> worker =
                new SwingWorker<>() {

            @Override
            protected JSONObject doInBackground()
                    throws Exception {

                try (DatagramSocket socket = new DatagramSocket()) {

                    socket.connect(
                            InetAddress.getByName(host), port);

                    socket.setSoTimeout(5000);

                    String requestId =
                            UUID.randomUUID().toString();

                    JSONObject request = new JSONObject()
                            .put("type", "imageRequest")
                            .put("requestId", requestId)
                            .put("payload", new JSONObject()
                                    .put("name", name));

                    byte[] data = request.toString()
                            .getBytes(StandardCharsets.UTF_8);

                    DatagramPacket packet =
                            new DatagramPacket(data, data.length);

                    socket.send(packet);

                    System.out.println("=== CLIENTE UDP ===");
                    System.out.println("Servidor: " + host + ":" + port);
                    System.out.println("Enviado: " + request);

                    byte[] buffer = new byte[BUFFER_SIZE];

                    DatagramPacket responsePacket =
                            new DatagramPacket(buffer, buffer.length);

                    socket.receive(responsePacket);

                    String message = new String(
                            responsePacket.getData(),
                            responsePacket.getOffset(),
                            responsePacket.getLength(),
                            StandardCharsets.UTF_8);

                    JSONObject response =
                            new JSONObject(message);

                    if (!requestId.equals(
                            response.getString("requestId"))) {

                        throw new IllegalStateException(
                                "Identificador de respuesta incorrecto.");
                    }

                    System.out.println("Respuesta: "
                            + response.getString("type"));

                    System.out.println("Bytes recibidos: "
                            + responsePacket.getLength());

                    return response;
                }
            }

            @Override
            protected void done() {

                try {

                    JSONObject response = get();

                    JSONObject payload =
                            response.getJSONObject("payload");

                    if ("error".equals(
                            response.getString("type"))) {

                        JOptionPane.showMessageDialog(
                                null,
                                payload.getString("message"),
                                "Error UDP",
                                JOptionPane.WARNING_MESSAGE);

                        return;
                    }

                    byte[] image = Base64.getDecoder()
                            .decode(payload.getString("image"));

                    ImageIcon original = new ImageIcon(image);

                    if (original.getIconWidth() <= 0
                            || original.getIconHeight() <= 0) {

                        throw new IllegalStateException(
                                "Imagen recibida no valida.");
                    }

                    double scale = Math.min(
                            300.0 / original.getIconWidth(),
                            300.0 / original.getIconHeight());

                    int width = Math.max(1,
                            (int) (original.getIconWidth() * scale));

                    int height = Math.max(1,
                            (int) (original.getIconHeight() * scale));

                    ImageIcon icon = new ImageIcon(
                            original.getImage().getScaledInstance(
                                    width, height, Image.SCALE_SMOOTH));

                    JLabel imageLabel = new JLabel(
                            icon, SwingConstants.CENTER);

                    JLabel title = new JLabel(
                            payload.getString("name"),
                            SwingConstants.CENTER);

                    title.setFont(
                            new Font("SansSerif", Font.BOLD, 22));

                    JLabel status = new JLabel(
                            "Imagen recibida mediante UDP - "
                                    + host + ":" + port,
                            SwingConstants.CENTER);

                    JPanel panel =
                            new JPanel(new BorderLayout(10, 10));

                    panel.add(title, BorderLayout.NORTH);
                    panel.add(imageLabel, BorderLayout.CENTER);
                    panel.add(status, BorderLayout.SOUTH);

                    JOptionPane.showMessageDialog(
                            null,
                            panel,
                            "Cliente UDP - Imagen recibida",
                            JOptionPane.PLAIN_MESSAGE);

                } catch (Exception e) {

                    Throwable cause = e.getCause();

                    String message =
                            cause instanceof SocketTimeoutException
                                    ? "El servidor UDP no respondio."
                                    : cause != null
                                            ? cause.getMessage()
                                            : e.getMessage();

                    JOptionPane.showMessageDialog(
                            null,
                            message,
                            "Error de comunicacion UDP",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        };

        worker.execute();
    }
}
