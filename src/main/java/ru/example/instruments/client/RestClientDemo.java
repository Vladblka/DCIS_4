package ru.example.instruments.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.support.BasicAuthenticationInterceptor;
import org.springframework.lang.NonNull;
import org.springframework.web.client.DefaultResponseErrorHandler;
import org.springframework.web.client.ResponseErrorHandler;
import org.springframework.web.client.RestTemplate;
import ru.example.instruments.model.MusicalInstrument;

import java.math.BigDecimal;
import java.util.List;


public final class RestClientDemo {

    private static final String DEFAULT_BASE_URL = "http://localhost:8080";
    private static final String DEFAULT_USERNAME = "admin";
    private static final String DEFAULT_PASSWORD = "admin";

    private static final ObjectMapper JSON = new ObjectMapper();

    private static final ResponseErrorHandler NO_OP_ERROR_HANDLER = new DefaultResponseErrorHandler() {
        @Override
        public boolean hasError(@NonNull ClientHttpResponse response) {
            return false;
        }
    };

    private RestClientDemo() {
    }

    public static void main(String[] args) {
        String baseUrl = normalize(setting(args, 0, "APP_BASE_URL", DEFAULT_BASE_URL));
        String username = setting(args, 1, "APP_USERNAME", DEFAULT_USERNAME);
        String password = setting(args, 2, "APP_PASSWORD", DEFAULT_PASSWORD);

        System.out.println("REST-клиент: " + baseUrl + ", пользователь: " + username);
        System.out.println("Сервер должен быть запущен: mvn spring-boot:run");

        RestTemplate client = createClient(username, password);
        runScenario(client, baseUrl);

    }

    private static RestTemplate createClient(String username, String password) {
        RestTemplate restTemplate = new RestTemplate();
        restTemplate.getInterceptors().add(new BasicAuthenticationInterceptor(username, password));
        restTemplate.setErrorHandler(NO_OP_ERROR_HANDLER);
        return restTemplate;
    }

    private static void runScenario(RestTemplate client, String baseUrl) {
        String collectionUrl = baseUrl + "/api/instruments";
        Long createdId = null;
        boolean deleted = false;

        try {
            printSection("1. GET — все записи");
            ResponseEntity<List<MusicalInstrument>> before = client.exchange(
                    collectionUrl,
                    HttpMethod.GET,
                    new HttpEntity<>(jsonHeaders()),
                    new ParameterizedTypeReference<List<MusicalInstrument>>() {
                    });
            printResponse("GET", "/api/instruments", before);
            expectStatus(before, 200);
            List<MusicalInstrument> beforeBody = before.getBody();
            List<MusicalInstrument> beforeList;
            if (beforeBody == null) {
                beforeList = List.of();
            } else {
                beforeList = beforeBody;
            }
            System.out.println("Получено записей: " + beforeList.size());
            printJson(beforeList);

            printSection("2. POST — добавление записи");
            String suffix = String.valueOf(System.currentTimeMillis());
            MusicalInstrument draft = new MusicalInstrument(
                    null,
                    "Демо-гитара " + suffix,
                    "DemoBrand",
                    "гитара",
                    "клён",
                    new BigDecimal("12345.67"),
                    2);
            ResponseEntity<MusicalInstrument> created = client.exchange(
                    collectionUrl,
                    HttpMethod.POST,
                    new HttpEntity<>(draft, jsonHeaders()),
                    MusicalInstrument.class);
            printResponse("POST", "/api/instruments", created);
            MusicalInstrument createdBody = created.getBody();
            if (createdBody != null) {
                createdId = createdBody.getId();
            }
            expectStatus(created, 201);
            if (createdId == null) {
                throw new IllegalStateException("Сервер не вернул id созданной записи");
            }
            System.out.println("Location: " + created.getHeaders().getLocation());
            printJson(createdBody);

            String itemUrl = collectionUrl + "/" + createdId;

            printSection("3. GET — одна запись");
            ResponseEntity<MusicalInstrument> one = client.exchange(
                    itemUrl,
                    HttpMethod.GET,
                    new HttpEntity<>(jsonHeaders()),
                    MusicalInstrument.class);
            printResponse("GET", "/api/instruments/" + createdId, one);
            expectStatus(one, 200);
            MusicalInstrument oneBody = one.getBody();
            if (oneBody == null) {
                throw new IllegalStateException("GET вернул пустое тело записи №" + createdId);
            }
            expect(createdId.equals(oneBody.getId()), "Получена не та запись");
            printJson(oneBody);

            printSection("4. PUT — редактирование записи");
            MusicalInstrument changed = new MusicalInstrument(
                    createdId,
                    "Демо-гитара " + suffix + " (изменена)",
                    "DemoBrand",
                    "электрогитара",
                    "ольха",
                    new BigDecimal("99999.99"),
                    5);
            ResponseEntity<MusicalInstrument> updated = client.exchange(
                    itemUrl,
                    HttpMethod.PUT,
                    new HttpEntity<>(changed, jsonHeaders()),
                    MusicalInstrument.class);
            printResponse("PUT", "/api/instruments/" + createdId, updated);
            expectStatus(updated, 200);
            MusicalInstrument updatedBody = updated.getBody();
            if (updatedBody == null) {
                throw new IllegalStateException("PUT вернул пустое тело записи №" + createdId);
            }
            BigDecimal updatedPrice = updatedBody.getPrice();
            Integer updatedQuantity = updatedBody.getQuantity();
            expect(updatedPrice != null
                            && updatedPrice.compareTo(new BigDecimal("99999.99")) == 0
                            && Integer.valueOf(5).equals(updatedQuantity),
                    "Сервер вернул старые данные после PUT");
            printJson(updatedBody);

            printSection("5. GET — проверка изменений");
            ResponseEntity<MusicalInstrument> afterUpdate = client.exchange(
                    itemUrl,
                    HttpMethod.GET,
                    new HttpEntity<>(jsonHeaders()),
                    MusicalInstrument.class);
            printResponse("GET", "/api/instruments/" + createdId, afterUpdate);
            expectStatus(afterUpdate, 200);
            MusicalInstrument afterUpdateBody = afterUpdate.getBody();
            if (afterUpdateBody == null) {
                throw new IllegalStateException("GET вернул пустое тело после PUT");
            }
            expect("ольха".equals(afterUpdateBody.getMaterial())
                            && "электрогитара".equals(afterUpdateBody.getInstrumentType()),
                    "Изменения не сохранились в базе данных");
            printJson(afterUpdateBody);

            printSection("6. POST — проверка валидации, ожидается 400");
            MusicalInstrument invalid = new MusicalInstrument(null, "", "", "", "", null, -1);
            ResponseEntity<String> badRequest = client.exchange(
                    collectionUrl,
                    HttpMethod.POST,
                    new HttpEntity<>(invalid, jsonHeaders()),
                    String.class);
            printResponse("POST", "/api/instruments (невалидные данные)", badRequest);
            expectStatus(badRequest, 400);
            System.out.println("Тело ответа: " + badRequest.getBody());

            printSection("7. DELETE — удаление записи");
            ResponseEntity<Void> deleteResponse = client.exchange(
                    itemUrl,
                    HttpMethod.DELETE,
                    new HttpEntity<>(jsonHeaders()),
                    Void.class);
            printResponse("DELETE", "/api/instruments/" + createdId, deleteResponse);
            expectStatus(deleteResponse, 204);
            deleted = true;

            printSection("8. GET — проверка удаления, ожидается 404");
            ResponseEntity<String> missing = client.exchange(
                    itemUrl,
                    HttpMethod.GET,
                    new HttpEntity<>(jsonHeaders()),
                    String.class);
            printResponse("GET", "/api/instruments/" + createdId, missing);
            expectStatus(missing, 404);
            System.out.println("Тело ответа: " + missing.getBody());

            printSection("9. GET — итоговый список");
            ResponseEntity<List<MusicalInstrument>> after = client.exchange(
                    collectionUrl,
                    HttpMethod.GET,
                    new HttpEntity<>(jsonHeaders()),
                    new ParameterizedTypeReference<List<MusicalInstrument>>() {
                    });
            printResponse("GET", "/api/instruments", after);
            expectStatus(after, 200);
            List<MusicalInstrument> afterBody = after.getBody();
            int afterSize;
            if (afterBody == null) {
                afterSize = 0;
            } else {
                afterSize = afterBody.size();
            }
            System.out.println("Записей после удаления: " + afterSize
                    + " (до создания было " + beforeList.size() + ")");
            expect(afterSize == beforeList.size(),
                    "Количество записей изменилось: было " + beforeList.size() + ", стало " + afterSize);

            printSection("10. GET без учётных данных — проверка защиты, ожидается 401");
            RestTemplate anonymous = new RestTemplate();
            anonymous.setErrorHandler(NO_OP_ERROR_HANDLER);
            ResponseEntity<String> unauthorized = anonymous.exchange(
                    collectionUrl,
                    HttpMethod.GET,
                    new HttpEntity<>(jsonHeaders()),
                    String.class);
            printResponse("GET", "/api/instruments (без авторизации)", unauthorized);
            expectStatus(unauthorized, 401);
            System.out.println("Тело ответа: " + unauthorized.getBody());
        } finally {
            if (createdId != null && !deleted) {
                cleanup(client, collectionUrl + "/" + createdId, createdId);
            }
        }
    }

    private static void cleanup(RestTemplate client, String itemUrl, Long id) {
        try {
            client.exchange(itemUrl, HttpMethod.DELETE, new HttpEntity<>(jsonHeaders()), Void.class);
            System.out.println("Очистка: тестовая запись №" + id + " удалена.");
        } catch (RuntimeException exception) {
            System.err.println("Не удалось удалить тестовую запись №" + id + ": " + exception.getMessage());
        }
    }

    private static HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        return headers;
    }

    private static void printSection(String title) {
        System.out.println();
        System.out.println("=== " + title + " ===");
    }

    private static void printResponse(String method, String path, ResponseEntity<?> response) {
        System.out.println(method + " " + path + " -> HTTP " + response.getStatusCode().value());
    }

    private static void printJson(Object value) {
        if (value == null) {
            System.out.println("(тело ответа пусто)");
            return;
        }
        try {
            System.out.println(JSON.writerWithDefaultPrettyPrinter().writeValueAsString(value));
        } catch (JsonProcessingException exception) {
            System.out.println(value);
        }
    }

    private static void expectStatus(ResponseEntity<?> response, int expected) {
        expect(response.getStatusCode().value() == expected,
                "Ожидался HTTP " + expected + ", получен " + response.getStatusCode().value());
    }

    private static void expect(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    private static String setting(String[] args, int index, String environmentName, String defaultValue) {
        if (args.length > index && !args[index].isBlank()) {
            return args[index].trim();
        }
        String value = System.getenv(environmentName);
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }

    private static String normalize(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
