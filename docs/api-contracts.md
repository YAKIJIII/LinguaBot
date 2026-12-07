# Контракты API LinguaBot
Версия 0.1, проект. REST/JSON, UTF-8. Внешний префикс `/api/v1`, внутренний `/internal/v1`. Числовые ID — идентификаторы БД; request_id и attempt_id — UUID. Время — ISO 8601 UTC, дата повторения — YYYY-MM-DD UTC.

## Публичный API (Java)
| Метод и путь | Вход | Результат | Требования |
|---|---|---|---|
| POST /auth/register | login, password | 201, user_id | NFR-01 |
| POST /auth/login | login, password | 200, access_token | NFR-01 |
| POST /profiles | language | 201, профиль | FR-01,02 |
| GET /profiles | — | 200, свои профили | FR-02 |
| GET /topics?language=en | — | 200, темы | FR-02,04 |
| POST /profiles/{id}/assessment | samples (3–5 фраз) | 200, level, provisional | FR-03 |
| POST /profiles/{id}/sessions | topic_id (необязательно) | 201, session_id | FR-04 |
| POST /sessions/{id}/messages | request_id, text | 200, reply, corrections | FR-04–06 |
| GET /sessions/{id}/messages | cursor, limit | 200, история | FR-06 |
| POST /sessions/{id}/close | — | 204 | FR-06 |
| DELETE /profiles/{id}/history | — | 204 | NFR-06 |
| GET /profiles/{id}/exercises | — | 200, доступные упражнения | FR-07,08 |
| POST /exercises/{id}/attempts | attempt_id, answer | 200, correct, feedback, next_review_at | FR-07,08 |
| GET /profiles/{id}/progress | — | 200, level, learned_words, repetitions, achievements | FR-09 |
| GET /profiles/{id}/notifications | — | 200, уведомления | FR-10 |
| PATCH /notifications/{id} | read: true | 204 | FR-10 |

Все пути в таблице относительны /api/v1. Предлагается Bearer-токен ограниченного срока действия. Пароли хешируются, токены не записываются в логи. Публичный клиент не передает user_id для определения владельца: сервер извлекает его из авторизации и проверяет каждый ID. Ответ с упражнением не содержит accepted_answers.

## Пример диалога
`POST /api/v1/sessions/15/messages`
```json
{"request_id":"a07dff2d-2f4d-4c8f-aad9-df04d309c984","text":"Yesterday I go to the shop."}
```
Ответ 200:
```json
{"reply":"What did you buy at the shop?","corrections":[{"category":"past_simple","original":"Yesterday I go to the shop.","corrected":"Yesterday I went to the shop.","explanation":"Для завершенного действия в прошлом используется Past Simple."}]}
```
Без обнаруженных ошибок corrections = []. Это пример контракта, а не результат работающей LLM.

## Внутренний API (Python)
| Метод и путь | Вход | Выход |
|---|---|---|
| POST /internal/v1/assess | language, samples | level, provisional, features |
| POST /internal/v1/tutor/reply | session_id, language, level, topic, history, text | reply, corrections, suggested_word_ids |

language: en/es/de; level: A1/A2/B1/B2/C1; history: список объектов role/text, до 10 последних реплик; text: 1–2000 символов. suggested_word_ids — существующие ID словаря соответствующего языка, проверяются Java; неизвестные ID не сохраняются. Python не получает пароли или токены ученика. Внутренний API недоступен из публичной сети; запросы сервиса аутентифицируются. Тайм-аут LLM ограничен; точное значение определяется тестами.

## Ошибки и повторная отправка
```json
{"code":"AI_UNAVAILABLE","message":"Собеседник временно недоступен.","retryable":true}
```
400 — некорректные данные; 401 — нет авторизации; 404 — ресурс отсутствует либо принадлежит другому пользователю; 409 — конфликт ID или состояния; 502 — некорректный ответ AI; 503 — недоступность AI. Повтор с тем же UUID и тем же телом возвращает сохраненный результат, иной текст с тем же UUID — 409. Упражнение после завершения нельзя выполнить повторно новым UUID. Параллельные операции проверяются в транзакции. Ответ попытки хранится в attempts.result, включая снимок обратной связи.

## Реализация первого среза (этап 4)

В Java подготовлены register, login, POST/GET profiles, GET topics, создание и закрытие сессии; добавлен GET /health (200 UP либо 503 DOWN). Остальные маршруты остаются проектными. В ответе login дополнительно возвращаются token_type=Bearer и expires_in=86400. Логин регистрозависимый, 3–64 символа `[A-Za-z0-9_.-]`; пароль 8–72 символа, не более 72 байт UTF-8. Повторный POST close возвращает 204 без изменения ended_at. Профиль A1 provisional=true до оценки уровня. Подробности и примеры — [backend-stage4.md](backend-stage4.md).
