# Модель данных LinguaBot
Версия 0.1 — проект. Основание: vision.md, technical-specification.md, domain.md, architecture.md.

## Сущности и связи
| Таблица | Назначение | Ключевые поля |
|---|---|---|
| users | Учетные записи | id, login, password_hash |
| learning_profiles | Профиль ученика по языку | id, user_id, language, level, last_activity_at |
| topics | Темы общения | id, language, title |
| words | Словарь | id, language, lemma, translation, level_mask, metadata |
| dialogue_sessions | Занятия | id, profile_id, topic_id, started_at, ended_at |
| messages | Реплики | id, session_id, request_id, role, text, created_at |
| mistakes | Повторяющиеся ошибки | id, profile_id, category, original, corrected, explanation, count, next_review_at, success_streak |
| progress | ECS-подобный прогресс по словам | profile_id, state (JSONB) |
| exercises | Упражнения | id, profile_id, word_id или mistake_id, prompt, accepted_answers, due_at, status |
| attempts | Ответы | id (UUID запроса), exercise_id, answer, correct, created_at |
| achievements | Справочник достижений | id, code, title |
| earned_achievements | Полученные достижения | profile_id, achievement_id, earned_at |
| notifications | Внутренние уведомления | id, profile_id, exercise_id, kind, day, created_at, read_at |

## ER-диаграмма
```mermaid
erDiagram
    USERS ||--o{ LEARNING_PROFILES : owns
    LEARNING_PROFILES ||--o{ DIALOGUE_SESSIONS : starts
    TOPICS o|--o{ DIALOGUE_SESSIONS : describes
    DIALOGUE_SESSIONS ||--o{ MESSAGES : contains
    LEARNING_PROFILES ||--o{ MISTAKES : records
    LEARNING_PROFILES ||--|| PROGRESS : stores
    LEARNING_PROFILES ||--o{ EXERCISES : receives
    WORDS o|--o{ EXERCISES : targets
    MISTAKES o|--o{ EXERCISES : targets
    EXERCISES ||--o| ATTEMPTS : records
    LEARNING_PROFILES ||--o{ EARNED_ACHIEVEMENTS : earns
    ACHIEVEMENTS ||--o{ EARNED_ACHIEVEMENTS : defines
    LEARNING_PROFILES ||--o{ NOTIFICATIONS : receives
    EXERCISES ||--o{ NOTIFICATIONS : links
```

## JSONB
Маска слова: `[1, 1, 0, 0, 0]` означает, что оно подходит для A1 и A2. Порядок: A1, A2, B1, B2, C1. JSONB хранит массив; NumPy выполняет фильтрацию после выборки слов нужного языка.

Пример progress.state:
```json
{"word_ids":[101,105],"times_repeated":[2,1],"error_counts":[0,1],"next_review_at":["2026-12-09","2026-12-07"],"success_streaks":[2,0]}
```
Один индекс обозначает одно слово. Все массивы имеют одинаковую длину; ID уникальны и должны существовать в words того же языка. JSONB не обеспечивает внешние ключи для элементов массивов: это проверяет Java-сервис перед записью. Строка progress создается вместе с профилем. Счетчики обновляются в транзакции с блокировкой строки профиля. Ошибки грамматики повторяются через отдельные поля mistakes.

## Ограничения
Пара user_id/language уникальна. Сообщения одного запроса имеют уникальную комбинацию session_id/request_id/role. Попытка идентифицируется UUID; повтор с иным содержанием отклоняется. Упражнение ссылается ровно на одно слово либо одну ошибку. Связи по языку и принадлежность ошибки профилю проверяет сервер; пароли никогда не хранятся открытым текстом. Удаление истории диалога удаляет сессии и сообщения; отдельно определяем сброс учебного прогресса. Индексы предусмотрены по профилям, языку слов, срокам заданий и истории сообщений. SQL — проект миграции, не подтверждение развернутой БД.

## Дополнение этапа 4: токены доступа

Исходные 13 предметных таблиц сохранены. Миграция `002_auth_and_topics.sql` добавляет техническую таблицу `access_tokens`: `token_hash` (char(64), PK), `user_id` (FK → users, ON DELETE CASCADE), `created_at`, `expires_at`. Связь users 1 — 0..* access_tokens. Исходный Bearer-токен не хранится. Для пустого профиля строка progress создаётся вместе с learning_profiles в одной транзакции. Всего после двух миграций 14 таблиц.

## Дополнение этапа 6: упражнения и статистика

Новые таблицы не требуются. Миграция `004_review_vocabulary.sql` добавляет 24 слова и 6 базовых фраз; фразы находятся в `words`, помечены `metadata.kind=phrase` и участвуют в повторении, но не в счётчике освоенных отдельных слов. `ProgressState` преобразует пять параллельных массивов в Java-списки, Jackson сохраняет их в `progress.state`. При выполнении упражнения обновляются `progress` или `mistakes`, `attempts`, `exercises`, активность профиля и достижения одной транзакцией. Для планировщика создание упражнения и уведомления также выполняется одной транзакцией. Количество таблиц — 14. Реальная миграция и транзакционные проверки требуют PostgreSQL.


## Дополнение этапа 9: расширенный словарь

Миграция `005_expanded_vocabulary.sql` добавляет 1500 учебных лексических записей (по 100 на язык и уровень), ожидаемый объём чистой базы — 1548. Используется прежняя таблица `words`; новые маски одноразрядные, метаданные содержат источник и примерный уровень. Повторное применение не изменяет существующие строки, идентификаторы и прогресс. Для действующей БД миграцию нужно применить вручную; см. [инструкцию](vocabulary-c1-stage9.md).
