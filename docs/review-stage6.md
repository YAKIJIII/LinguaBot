# Этап 6 — упражнения, прогресс и планировщик

Статус: добавлены исходники Java, SQL-данные и тесты. HTML-прототип всё ещё работает отдельно; для упражнений настоящая LLM не требуется. Полная сборка Maven и интеграция PostgreSQL требуют запуска GitHub Actions или Docker на компьютере.

## Компоненты

| Файл Java | Ответственность |
|---|---|
| `ReviewPolicy.java` | Интервалы и нормализация ответов |
| `ProgressState.java` | Неизменяемые ECS-массивы |
| `ReviewRepository.java` | SQL, JSONB, упражнения, попытки, уведомления |
| `ReviewService.java` | Формирование заданий, проверка, транзакции |
| `GamificationService.java` | Статистика и достижения |
| `DailyScheduler.java` | Ежедневный запуск 09:00 UTC |
| `ReviewController.java` / `ReviewDto.java` | REST API и структуры запроса/ответа |

```mermaid
flowchart TD
  C[ReviewController] --> R[ReviewService]
  S[DailyScheduler] --> R
  R --> P[ProfileRepository]
  R --> Q[ReviewRepository]
  R --> G[GamificationService]
  R --> E[ProgressState]
  E --> A[ReviewPolicy]
  R --> A
  G --> Q
  P --> DB[(PostgreSQL)]
  Q --> DB
```

## Проверка с Docker

Из корня полного репозитория (этапы 1–6, не только архив изменений):

```sh
docker compose up --build -d
docker compose ps
```

Для уже существующей БД выполните новую миграцию вручную, поскольку PostgreSQL запускает init-скрипты только при первом создании тома. Это не удаляет прогресс:

```sh
docker compose exec db psql -v ON_ERROR_STOP=1 -U linguabot -d linguabot -f /docker-entrypoint-initdb.d/004_review_vocabulary.sql
```

Миграция повторно применима: вставки используют ON CONFLICT DO NOTHING. Для новой базы ручная команда не требуется. Не используйте `docker compose down -v`, если хотите сохранить данные.

Проверяйте `/api/v1/health`, зарегистрируйте нового пользователя, выполните login, создайте профиль `en` (см. [этап 4](backend-stage4.md)). Затем, подставляя действительный токен, числовой ID профиля и упражнения, выполните:

```sh
curl -X POST http://localhost:8080/api/v1/profiles/1/exercises/generate -H 'Authorization: Bearer TOKEN'
curl http://localhost:8080/api/v1/profiles/1/exercises -H 'Authorization: Bearer TOKEN'
curl -X POST http://localhost:8080/api/v1/exercises/1/attempts -H 'Authorization: Bearer TOKEN' -H 'Content-Type: application/json' -d '{"attempt_id":"e720d7b8-3f88-487f-ac9f-58c5984d2087","answer":"hello"}'
curl http://localhost:8080/api/v1/profiles/1/progress -H 'Authorization: Bearer TOKEN'
curl http://localhost:8080/api/v1/profiles/1/notifications -H 'Authorization: Bearer TOKEN'
```

ID и ответ `hello` условны: ориентируйтесь на выданное упражнение. При новом упражнении используйте новый UUID. Повторите исходный запрос с тем же UUID и тем же текстом: число попыток не должно вырасти. `generate` создаёт задание без ожидания ежедневного запуска. Планировщик запускается автоматически только при работающем сервере; уведомления пока доступны через API, без push/email и без UI-интеграции.

## Тестирование

`ReviewPolicyTest` проверяет интервалы, сброс серии, согласованность массивов и нормализацию. Новые методы `BackendIntegrationTest` проверяют попытки и повтор UUID, изоляцию пользователей, начисление первого достижения, повтор грамматических ошибок, планировщик и прочтение уведомлений. Тесты интеграции используют PostgreSQL 16 через Testcontainers, а внешний AI заменяется заглушкой. Для них требуется Maven, Docker и загрузка зависимостей. Команда `mvn -B -ntp -f backend/pom.xml test`. GitHub Actions использует обновлённый workflow `backend.yml`.

Локально выполнено `bash scripts/check-review-core.sh` (JDK 21): три группы проверок прошли — интервалы и сброс, ECS-индексы/даты/неизменяемость/валидация, нормализация. Синтаксический анализ 42 Java-файлов JDK завершился без ошибок; это не полная компиляция Spring. Python: `python -m pytest -q` — 7 passed. YAML конфигурации прочитаны без ошибок. Maven, Docker и PostgreSQL в среде проверки отсутствуют, поэтому интеграционные тесты не запускались.

Ограничения: маленький учебный словарь, сравнение ответов без семантического анализа, предварительные пороги CEFR, нет отдельного внешнего канала уведомлений. Не завершены настоящее подключение LLM, удаление истории, подключение UI, комплексное тестирование и оценка качества агента. Часть требований ещё не подтверждена исполнением.
