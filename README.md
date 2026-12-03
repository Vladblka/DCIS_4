# REST-архитектура веб-приложения «Учёт музыкальных инструментов»

Веб-приложение на Spring Boot для хранения сведений о музыкальных инструментах.
Вариант: «Музыкальный инструмент». Работа является продолжением практической
работы №6 сохранены регистрация, вход, роли `USER`/`ADMIN`, поиск, проверка
данных и все HTML-страницы.

В этой работе добавлены:

1. **REST-API** с ресурсами `/api/instruments` и `/api/instruments/{id}`.
   Поддерживаются `GET`, `POST`, `PUT`, `DELETE`, данные передаются в JSON.
2. **REST-клиент** `RestClientDemo` на `RestTemplate`, который из терминала
   выполняет полный цикл CRUD и проверяет коды ответов.
3. **Просмотр одной записи в HTML** — `GET /instruments/{id}` (раньше список
   показывал только все записи).
4. Отдельная **stateless-конфигурация безопасности для API** (HTTP Basic),
   при этом веб-интерфейс продолжил работать через форму входа и CSRF-защиту.

## Как устроено приложение

Одно приложение предоставляет два вида представления одних и тех же данных:

| Что нужно | HTML-интерфейс | REST-API |
|---|---|---|
| Все записи | `GET /instruments` | `GET /api/instruments` |
| Одна запись | `GET /instruments/{id}` | `GET /api/instruments/{id}` |
| Добавление | `POST /instruments` (форма) | `POST /api/instruments` (JSON) |
| Редактирование | `POST /instruments/{id}` (форма) | `PUT /api/instruments/{id}` (JSON) |
| Удаление | `POST /instruments/{id}/delete` (форма) | `DELETE /api/instruments/{id}` |

HTML-страницы и REST-API используют один и тот же слой бизнес-логики
(`MusicalInstrumentService`) и один и тот же репозиторий с `JdbcTemplate`,
поэтому данные согласованы.

### REST-API

Базовый URL: `http://localhost:8080/api/instruments`. Формат — JSON.
Идентификация ресурса выполняется **только путём URL**, GET-запросы API
не используют query-параметры.

| Метод | URL | Тело запроса | Успешный ответ | Ошибки | Доступ |
|---|---|---|---|---|---|
| `GET` | `/api/instruments` | — | `200` + массив записей | `401` | `USER`, `ADMIN` |
| `GET` | `/api/instruments/{id}` | — | `200` + запись | `401`, `404` | `USER`, `ADMIN` |
| `POST` | `/api/instruments` | JSON записи | `201` + запись + `Location` | `400`, `401`, `403` | `ADMIN` |
| `PUT` | `/api/instruments/{id}` | JSON записи | `200` + обновлённая запись | `400`, `401`, `403`, `404` | `ADMIN` |
| `DELETE` | `/api/instruments/{id}` | — | `204` без тела | `401`, `403`, `404` | `ADMIN` |

Поля записи:

```json
{
  "id": 1,
  "name": "Stratocaster",
  "brand": "Fender",
  "instrumentType": "гитара",
  "material": "ольха",
  "price": 85000.50,
  "quantity": 3
}
```

При `POST` поле `id` игнорируется — идентификатор назначает база данных.
При `PUT` запись заменяется полностью, `id` берётся из URL.

`PUT` и `DELETE` реализованы только в REST-API и предназначены для
клиентов-приложений. HTML-формы редактирования и удаления продолжают
использовать `POST`, поэтому поведение браузерного интерфейса не изменилось.

Ошибки API возвращаются в едином формате:

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Ошибка проверки данных",
  "fields": {
    "name": "Укажите название инструмента",
    "price": "Укажите цену"
  }
}
```

Для `404` и `401`/`403` формат такой же, но без `fields`:

```json
{"status":404,"error":"Not Found","message":"Запись №999 не найдена"}
```

### REST-клиент

Класс `ru.example.instruments.client.RestClientDemo` использует `RestTemplate`
с HTTP Basic-аутентификацией. Клиент выполняет:

1. `GET` всех записей;
2. `POST` новой записи (проверяет `201` и заголовок `Location`);
3. `GET` созданной записи;
4. `PUT` — изменение полей;
5. `GET` — проверку, что изменения сохранились;
6. `POST` с невалидными данными — проверку ответа `400`;
7. `DELETE` — удаление созданной записи;
8. `GET` удалённой записи — проверку ответа `404`;
9. `GET` списка — проверку, что количество записей вернулось к исходному;
10. `GET` без учётных данных — проверку ответа `401`.

Тестовая запись создаётся с уникальным именем и удаляется в конце, поэтому
существующие данные не меняются. Если сценарий не проходит, клиент завершается
с ошибкой (ненулевой код возврата Maven).

## Запуск

Требования: Java 17+, Maven, PostgreSQL.

1. Создать базу данных (если ещё не создана):

   ```sql
   CREATE DATABASE music_store;
   ```

2. Запустить приложение:

   ```bash
   mvn spring-boot:run
   ```

3. Открыть <http://localhost:8080>. Откроется страница входа.
4. Войти как администратор: `admin` / `admin` — или зарегистрировать нового
   пользователя и войти под ним.

### Запуск REST-клиента из терминала

Сервер должен работать в первом терминале. Во втором терминале из каталога
проекта:

```bash
mvn -q compile exec:java
```

Параметры можно передать аргументами (URL, логин, пароль) или переменными
окружения `APP_BASE_URL`, `APP_USERNAME`, `APP_PASSWORD`:

```bash
mvn -q compile exec:java -Dexec.args="http://localhost:8080 admin admin"
```

Клиент не переопределяет кодировку вывода, а использует кодировку текущего
терминала. В VS Code на Windows с кодовой страницей 1251 кириллица отображается
корректно без дополнительных настроек.

Если терминал переключён на UTF-8 (`chcp 65001`), задайте кодировку вывода
JVM перед запуском Maven, иначе кириллица может выглядеть некорректно:

```powershell
$env:MAVEN_OPTS = "-Dstdout.encoding=UTF-8"
mvn -q compile exec:java
```

Ожидаемые коды ответов в выводе:

```text
GET    /api/instruments              -> 200
POST   /api/instruments              -> 201
GET    /api/instruments/{id}         -> 200
PUT    /api/instruments/{id}         -> 200
GET    /api/instruments/{id}         -> 200
POST   /api/instruments (невалидно)  -> 400
DELETE /api/instruments/{id}         -> 204
GET    /api/instruments/{id}         -> 404
GET    /api/instruments              -> 200
GET    /api/instruments (без входа)  -> 401

=== СЦЕНАРИЙ ЗАВЕРШЁН УСПЕШНО ===
```

Если приложение собрано в jar, клиент запускается из IDE как обычный `main`
класс `RestClientDemo` или командой Maven выше.

### Примеры запросов через curl

Windows: используйте `curl.exe`, чтобы не попасть в алиас PowerShell.
Linux/macOS: `curl`.

```bash
# Все записи
curl -u admin:admin http://localhost:8080/api/instruments

# Одна запись
curl -u admin:admin http://localhost:8080/api/instruments/1

# Создание
curl -u admin:admin -H "Content-Type: application/json" \
  -d '{"name":"Stratocaster","brand":"Fender","instrumentType":"гитара","material":"ольха","price":85000.50,"quantity":3}' \
  http://localhost:8080/api/instruments

# Редактирование (id из URL)
curl -u admin:admin -X PUT -H "Content-Type: application/json" \
  -d '{"name":"Stratocaster","brand":"Fender","instrumentType":"электрогитара","material":"ольха","price":90000.00,"quantity":2}' \
  http://localhost:8080/api/instruments/1

# Удаление
curl -u admin:admin -X DELETE -i http://localhost:8080/api/instruments/1
```

Примеры изменяют данные — используйте идентификатор своей тестовой записи.

## Безопасность

В `SecurityConfig` теперь две независимые цепочки фильтров.

### REST-API (`/api/**`)

- HTTP Basic: логин и пароль передаются в заголовке `Authorization`.
- Сессия не создаётся (`SessionCreationPolicy.STATELESS`).
- CSRF отключён: клиент не использует cookie и браузерную форму.
- `GET` разрешён ролям `USER` и `ADMIN`; `POST`, `PUT`, `DELETE` — только `ADMIN`.
- При отсутствии учётных данных возвращается `401` с JSON, при нехватке прав — `403`.

Пример: `curl -u admin:admin ...`.

### Веб-интерфейс

Правила прежней работы сохранены:

```java
.requestMatchers("/login", "/register", "/css/**", "/error").permitAll()
.requestMatchers(HttpMethod.GET, "/instruments", "/instruments/search")
        .hasAnyRole("USER", "ADMIN")
.requestMatchers(new RegexRequestMatcher("^/instruments/\\d+$", "GET"))
        .hasAnyRole("USER", "ADMIN")
.requestMatchers("/instruments/**").hasRole("ADMIN")
.anyRequest().authenticated()
```

- Форма входа своя (`login.html`), выход — `POST /logout`.
- CSRF-защита включена; Thymeleaf добавляет скрытое поле `_csrf` во все формы.
- `USER` видит список, поиск и карточку записи; кнопок изменения и удаления нет.
- `ADMIN` дополнительно добавляет, изменяет и удаляет записи.
- Пароли хранятся в `app_users` в виде BCrypt-хешей.

## Пользователи и роли

| Пользователь | Логин | Пароль | Роль | Как создаётся |
|---|---|---|---|---|
| Администратор | `admin` | `admin` | `ADMIN` | автоматически при первом запуске (`AdminInitializer`) |
| Пользователь | любой | любой | `USER` | через страницу регистрации |


## Проверка вводимых данных

Проверки выполняются на сервере и для HTML-форм, и для REST-API. В API ошибки
возвращаются с кодом `400` и списком `fields`, в HTML — повторно показывается
форма с сообщениями под полями.

| № | Что проверяется | Сообщение |
|---|---|---|
| 1 | Текстовые поля инструмента не пустые | «Укажите название инструмента», «Укажите бренд» и т.д. |
| 2 | Длина текста не больше размера колонки БД | «Название не должно быть длиннее 120 символов» |
| 3 | Цена — число и не отрицательная | «Цена должна быть числом, например 85000.50», «Цена не может быть отрицательной» |
| 4 | У цены не более 10 цифр до запятой и 2 после | «Цена: не более 10 цифр до запятой и 2 после» |
| 5 | Количество — целое и не отрицательное | «Количество должно быть целым числом, например 3», «Количество не может быть отрицательным» |
| 6 | Логин: 3–60 символов, латиница, цифры, `_` | «Логин должен содержать от 3 до 60 символов», «Логин может содержать только латинские буквы, цифры и _» |
| 7 | Пароль: 4–60 символов | «Пароль должен содержать от 4 до 60 символов» |
| 8 | Пароли совпадают | «Пароли не совпадают» |
| 9 | Логин ещё не занят | «Пользователь с таким логином уже существует» |
| 10 | Поисковый запрос не пустой | «Введите часть названия бренда для поиска» |

Проверки полей инструмента и формы регистрации описаны аннотациями
`@NotBlank`, `@Size`, `@NotNull`, `@DecimalMin`, `@Digits`, `@Min`, `@Pattern`.
Совпадение паролей и уникальность логина проверяются в `AuthController`.
Ошибки преобразования чисел выводятся из `messages.properties`.

## Структура проекта

```text
4_practice/
├── pom.xml
└── src/main/
    ├── java/ru/example/instruments/
    │   ├── MusicalInstrumentsApplication.java        — точка входа Spring Boot
    │   ├── api/
    │   │   ├── InstrumentRestController.java         — REST-контроллер /api/instruments
    │   │   └── ApiExceptionHandler.java              — JSON-ошибки REST-API
    │   ├── client/
    │   │   └── RestClientDemo.java                   — консольный RestTemplate-клиент
    │   ├── config/
    │   │   ├── SecurityConfig.java                   — две цепочки безопасности
    │   │   └── AdminInitializer.java                 — создание администратора
    │   ├── model/
    │   │   ├── MusicalInstrument.java                — сущность + правила проверки
    │   │   ├── AppUser.java                          — пользователь (логин, хеш, роль)
    │   │   └── RegistrationForm.java                 — форма регистрации
    │   ├── repository/
    │   │   ├── MusicalInstrumentRepository.java      — SQL по инструментам
    │   │   └── UserRepository.java                   — SQL по пользователям
    │   ├── service/
    │   │   ├── MusicalInstrumentService.java         — бизнес-логика, транзакции
    │   │   └── UserService.java                      — регистрация, загрузка пользователя
    │   └── web/
    │       ├── HomeController.java                   — главная страница
    │       ├── AuthController.java                   — вход и регистрация
    │       └── InstrumentController.java             — HTML CRUD, поиск, просмотр
    └── resources/
        ├── application.properties                    — порт и параметры подключения к БД
        ├── messages.properties                       — сообщения об ошибках
        ├── schema.sql                                — таблицы musical_instruments и app_users
        ├── templates/
        │   ├── index.html
        │   ├── login.html
        │   ├── register.html
        │   ├── search.html
        │   ├── error.html
        │   ├── fragments/common.html
        │   └── instruments/
        │       ├── list.html                         — таблица всех записей
        │       ├── view.html                         — просмотр одной записи
        │       ├── form.html                         — добавление и редактирование
        │       ├── select-edit.html                  — выбор записи для изменения
        │       ├── select-delete.html                — выбор записи для удаления
        │       └── delete.html                       — подтверждение удаления
        └── static/css/style.css
```

## Реализованные принципы REST

- **Ресурсы, а не действия.** URL обозначают коллекцию (`/api/instruments`)
  и элемент (`/api/instruments/{id}`), а операция задаётся HTTP-методом.
- **Единый интерфейс.** `GET` — чтение, `POST` — создание, `PUT` — полное
  обновление, `DELETE` — удаление.
- **JSON как представление.** API принимает и возвращает `application/json`.
- **Коды состояния.** `200`, `201`, `204`, `400`, `401`, `403`, `404`
  используются по назначению; при создании возвращается заголовок `Location`.
- **Stateless-API.** Каждый запрос API содержит учётные данные (HTTP Basic),
  сервер не хранит сессию клиента.
- **Отсутствие GET с параметрами в API.** Идентификация ресурса — только путь;
  HTML-поиск `GET /instruments/search?brand=...` остаётся функцией
  веб-интерфейса, а не REST-ресурсом.

HATEOAS и версионирование API в учебной реализации не используются, чтобы
не усложнять приложение.

## Описание конфигурации

Spring Boot создаёт `DataSource` и `JdbcTemplate` по параметрам из
`application.properties`, а также бины Spring Security. Дополнительно объявлены:

- `SecurityConfig` — две цепочки фильтров: API и веб-интерфейс;
- `PasswordEncoder` — `BCryptPasswordEncoder`;
- `UserService` — `UserDetailsService` + регистрация пользователей;
- `AdminInitializer` — создаёт `admin/admin` при первом запуске;
- `exec-maven-plugin` — запуск консольного клиента через `mvn exec:java`.

Параметры подключения:

```properties
server.port=${SERVER_PORT:8080}

spring.datasource.url=${DB_URL:jdbc:postgresql://localhost:5432/music_store}
spring.datasource.username=${DB_USER:postgres}
spring.datasource.password=${DB_PASSWORD:postgres}
```

`schema.sql` выполняется при каждом запуске, таблицы создаются через
`CREATE TABLE IF NOT EXISTS`, существующие данные не теряются.
