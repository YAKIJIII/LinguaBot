# Серверная часть — этап 4

## Реализованный в исходном коде срез

Java 21, Spring Boot 3.5.16, Maven, Spring JDBC, Spring Security, PostgreSQL 16.
Сервер использует уже спроектированные таблицы. Доступ к данным реализован через
JdbcTemplate и параметризованный SQL, а не через JPA/Hibernate. Это упрощает
согласование с существующей схемой JSONB и будущим ECS-прогрессом.

| HTTP | Путь (префикс /api/v1) | Ответ |
|---|---|---|
| GET | /health | 200 status/database или 503 |
| POST | /auth/register | 201 user_id |
| POST | /auth/login | 200 access_token, token_type, expires_in |
| POST | /profiles | 201 профиль |
| GET | /profiles | 200 список собственных профилей |
| GET | /topics?language=en | 200 темы выбранного языка |
| POST | /profiles/{id}/sessions | 201 session_id |
| POST | /sessions/{id}/close | 204 |

Только первые три операции доступны без токена. В профиле начальный уровень A1
с provisional=true; реальная оценка уровня пока отсутствует. Для нового профиля
создаётся строка progress с пустыми параллельными массивами JSONB в одной транзакции.
Повторное создание профиля того же языка возвращает 409. Тема занятия необязательна;
при наличии проверяется принадлежность к языку профиля. Чужие ID возвращают 404.
Повторное закрытие уже завершённой сессии возвращает 204 без изменения времени закрытия.

## Слои и связи

```mermaid
flowchart LR
    C[HTTP-клиент] --> F[Spring Security]
    F --> A[Controller]
    A --> S[Service]
    S --> R[Repository]
    A -->|чтение тем| R
    F -->|проверка токена| R
    R --> D[(PostgreSQL)]
    A -. DTO .-> C
```

- controller: принимает запросы и формирует ответы.
- service: бизнес-правила и транзакции.
- repository: параметризованные SQL-запросы.
- entity: Java record, представляющий строку/сущность данных (не JPA).
- dto: структуры входных и выходных данных REST.
- config: Spring Security и фильтр токенов.
- error: ошибки API в формате code/message/retryable.

## Авторизация

Пароль хранится только в виде BCrypt-хеша (стоимость 12). Логин — 3–64 символа
латиницы, цифр, точки, дефиса или подчёркивания, регистр учитывается. Пароль —
8–72 символа и максимум 72 байта UTF-8. Токен доступа — случайные 32 байта,
закодированные Base64URL. Срок действия 24 часа. В БД хранится SHA-256-хеш токена,
а не исходный токен. HTTP-клиент передаёт `Authorization: Bearer <token>`.
Идентификатор владельца извлекается из токена, не принимается от клиента.

Миграция 002 добавляет техническую таблицу access_tokens (14-я таблица) и 9 тем.
Исходная миграция 001 не изменяется. Истёкшие токены не принимаются; очистка
старых токенов и отзыв токена при выходе, ограничение частоты попыток входа и
HTTPS для публичного развёртывания — последующие задачи. Локальный HTTP доступен
только с хоста через loopback в Docker Compose. Не размещать эту сборку публично.

## Запуск (локально, Docker)

1. Скачать весь репозиторий (Code → Download ZIP), распаковать.
2. Установить Docker Desktop или Docker Engine с Compose.
3. Открыть терминал в корне, где лежат docker-compose.yml и migrations/.
4. Выполнить `docker compose up --build`.
5. Проверить `http://localhost:8080/api/v1/health` в браузере.
   При готовности ожидается JSON со status=UP и database=UP.
6. Остановить через Ctrl+C и `docker compose down`.

Зависимости и Docker-образы скачиваются при первой сборке. PostgreSQL хранит
данные в именованном томе. Не выполнять `docker compose down -v`, если данные
нужно сохранить. Начальные SQL-скрипты выполняются только для пустого тома.
Если база уже была создана из 001, применить 002 вручную:

```bash
docker compose exec db psql -v ON_ERROR_STOP=1 -U linguabot -d linguabot -f /docker-entrypoint-initdb.d/002_auth_and_topics.sql
```

Пароль по умолчанию предназначен только для локального учебного окружения;
можно задать POSTGRES_PASSWORD в неотслеживаемом .env до первого запуска.

## Проверка API

Примеры в синтаксисе bash (в Windows можно использовать Git Bash или Postman):

```bash
curl -i http://localhost:8080/api/v1/health
curl -i -X POST http://localhost:8080/api/v1/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"login":"student1","password":"demo-pass-123"}'
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"login":"student1","password":"demo-pass-123"}'
```

Скопировать только значение access_token из JSON в переменную TOKEN:

```bash
TOKEN='вставить_значение_access_token'
curl -i -X POST http://localhost:8080/api/v1/profiles \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"language":"en"}'
curl -i http://localhost:8080/api/v1/profiles -H "Authorization: Bearer $TOKEN"
curl -i 'http://localhost:8080/api/v1/topics?language=en' -H "Authorization: Bearer $TOKEN"
```

Не публиковать реальные токены. Для начала занятия подставить id созданного профиля:

```bash
PROFILE_ID=1 # заменить на фактический id
curl -i -X POST "http://localhost:8080/api/v1/profiles/$PROFILE_ID/sessions" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d '{}'
SESSION_ID=1 # заменить на фактический session_id
curl -i -X POST "http://localhost:8080/api/v1/sessions/$SESSION_ID/close" \
  -H "Authorization: Bearer $TOKEN"
```

## Автоматические тесты

При наличии JDK 21, Maven и запущенного Docker:

```bash
mvn -f backend/pom.xml test
```

TokenCodecTest проверяет формат и SHA-256. BackendIntegrationTest использует
Testcontainers с реальной PostgreSQL, обе миграции и MockMvc. Проверки включают
регистрацию, неверный пароль, дублирование, срок токена, разделение профилей,
инициализацию прогресса, ограничение доступа и тему другого языка.
Workflow GitHub Actions запускает те же тесты. На этапе подготовки архива Maven,
Docker и PostgreSQL отсутствовали; полная сборка и интеграционные тесты ещё не запускались.

## Что ещё не реализовано

Прототип остаётся автономным и не использует API. Обмен сообщениями с Python,
оценка уровня, сохранение ошибок, история диалога, упражнения, алгоритм повторений,
достижения, уведомления, удаление истории и наполнение словаря — следующие этапы.
Сейчас не заявляется готовность к эксплуатации или выполнение всех требований.
