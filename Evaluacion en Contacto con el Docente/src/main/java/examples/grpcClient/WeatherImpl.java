package example.grpcclient;

import com.google.protobuf.Empty;
import io.grpc.stub.StreamObserver;

import org.json.JSONArray;
import org.json.JSONObject;

import service.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class WeatherImpl extends WeatherGrpc.WeatherImplBase {

    // Ciudades disponibles y sus coordenadas
    private final Map<String, double[]> cities =
        new LinkedHashMap<>();

    private final HttpClient httpClient =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build();

    public WeatherImpl() {

        cities.put("Quito", new double[]{-0.1807, -78.4678});
        cities.put("Guayaquil", new double[]{-2.1709, -79.9224});
        cities.put("Cuenca", new double[]{-2.9001, -79.0059});
        cities.put("Loja", new double[]{-3.9931, -79.2042});
        cities.put("Ambato", new double[]{-1.2491, -78.6168});
    }

    // Consultar las ciudades disponibles
    @Override
    public void listCities(
            Empty request,
            StreamObserver<CitiesResponse> responseObserver) {

        CitiesResponse response = CitiesResponse.newBuilder()
            .setIsSuccess(true)
            .addAllCityName(cities.keySet())
            .build();

        System.out.println(
            "[Weather] Lista de ciudades consultada."
        );

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    // Consultar el clima mediante una ciudad
    @Override
    public void inCity(
            WeatherCityRequest request,
            StreamObserver<WeatherResponse> responseObserver) {

        String cityName = request.getCityName().trim();

        for (Map.Entry<String, double[]> city : cities.entrySet()) {

            if (city.getKey().equalsIgnoreCase(cityName)) {

                double[] coordinates = city.getValue();

                System.out.println(
                    "[Weather] Consulta por ciudad: "
                    + city.getKey()
                );

                sendResponse(
                    responseObserver,
                    fetchWeather(
                        coordinates[0],
                        coordinates[1]
                    )
                );

                return;
            }
        }

        sendResponse(
            responseObserver,
            errorResponse(
                "Ciudad no disponible: " + cityName
            )
        );
    }

    // Consultar el clima mediante coordenadas
    @Override
    public void atCoordinates(
            WeatherCoordinateRequest request,
            StreamObserver<WeatherResponse> responseObserver) {

        double latitude = request.getLatitude();
        double longitude = request.getLongitude();

        if (!Double.isFinite(latitude)
                || !Double.isFinite(longitude)
                || latitude < -90
                || latitude > 90
                || longitude < -180
                || longitude > 180) {

            sendResponse(
                responseObserver,
                errorResponse("Coordenadas fuera del rango valido.")
            );

            return;
        }

        System.out.println(
            "[Weather] Consulta por coordenadas: "
            + latitude + ", " + longitude
        );

        sendResponse(
            responseObserver,
            fetchWeather(latitude, longitude)
        );
    }

    // Consumir la API meteorologica externa
    private WeatherResponse fetchWeather(
            double latitude,
            double longitude) {

        try {

            String url = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast"
                + "?latitude=%.4f"
                + "&longitude=%.4f"
                + "&current=temperature_2m,weather_code"
                + "&daily=temperature_2m_max"
                + "&temperature_unit=fahrenheit"
                + "&timezone=auto"
                + "&forecast_days=5",
                latitude,
                longitude
            );

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .GET()
                .build();

            HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() != 200) {

                return errorResponse(
                    "La API meteorologica devolvio HTTP "
                    + response.statusCode()
                );
            }

            JSONObject data = new JSONObject(response.body());

            JSONObject current = data.getJSONObject("current");

            JSONObject daily = data.getJSONObject("daily");

            double temperature =
                current.getDouble("temperature_2m");

            int weatherCode =
                current.getInt("weather_code");

            JSONArray dailyHighs =
                daily.getJSONArray("temperature_2m_max");

            if (!Double.isFinite(temperature)
                    || dailyHighs.length() == 0) {

                return errorResponse(
                    "La API no devolvio datos meteorologicos validos."
                );
            }

            WeatherResponse.Builder result =
                WeatherResponse.newBuilder()
                    .setIsSuccess(true)
                    .setCurrentTemp(temperature)
                    .setCurrentConditions(
                        describeWeather(weatherCode)
                    );

            for (int i = 0; i < dailyHighs.length(); i++) {

                double maximum = dailyHighs.getDouble(i);

                if (!Double.isFinite(maximum)) {

                    return errorResponse(
                        "Pronostico diario no disponible."
                    );
                }

                result.addDailyHighs(maximum);
            }

            System.out.println(
                "[Weather] API externa: HTTP 200"
            );

            System.out.println(
                "[Weather] Temperatura actual: "
                + temperature + " F"
            );

            System.out.println(
                "[Weather] Condiciones: "
                + describeWeather(weatherCode)
            );

            return result.build();

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            return errorResponse(
                "Consulta meteorologica interrumpida."
            );

        } catch (Exception e) {

            System.err.println(
                "[Weather] Error: " + e.getMessage()
            );

            return errorResponse(
                "No se pudo consultar la API meteorologica."
            );
        }
    }

    // Interpretacion de codigos meteorologicos WMO
    private String describeWeather(int code) {

        return switch (code) {

            case 0 -> "Cielo despejado";
            case 1 -> "Mayormente despejado";
            case 2 -> "Parcialmente nublado";
            case 3 -> "Cielo cubierto";

            case 45, 48 -> "Niebla";

            case 51, 53, 55 -> "Llovizna";

            case 56, 57 -> "Llovizna helada";

            case 61, 63, 65 -> "Lluvia";

            case 66, 67 -> "Lluvia helada";

            case 71, 73, 75, 77 -> "Nieve";

            case 80, 81, 82 -> "Chubascos";

            case 85, 86 -> "Chubascos de nieve";

            case 95 -> "Tormenta electrica";

            case 96, 99 -> "Tormenta con granizo";

            default -> "Condiciones no identificadas";
        };
    }

    // Construir una respuesta de error
    private WeatherResponse errorResponse(String message) {

        return WeatherResponse.newBuilder()
            .setIsSuccess(false)
            .setError(message)
            .build();
    }

    // Enviar la respuesta gRPC
    private void sendResponse(
            StreamObserver<WeatherResponse> observer,
            WeatherResponse response) {

        observer.onNext(response);
        observer.onCompleted();
    }
}