# UML-диаграммы LinguaBot
Проектные диаграммы, а не отражение существующего кода. Mermaid отображается в GitHub.

## 1. Диаграмма классов предметной области
```mermaid
classDiagram
    class User { 
        +Long id
        +String login
    }
    class LearningProfile {
        +Long id
        +String language
        +String level
        +Instant lastActivityAt
    }
    class Topic {
        +Long id
        +String title
    }
    class Word {
        +Long id
        +String lemma
        +String translation
        +int[] levelMask
    }
    class DialogueSession {
        +Long id
        +Instant startedAt
        +Instant endedAt
    }
    class Message {
        +Long id
        +UUID requestId
        +String role
        +String text
    }
    class Mistake {
        +Long id
        +String category
        +String corrected
        +int count
        +LocalDate nextReviewAt
    }
    class Progress {
        +Long[] wordIds
        +int[] timesRepeated
        +int[] errorCounts
        +LocalDate[] nextReviewAt
        +int[] successStreaks
    }
    class Exercise {
        +Long id
        +String prompt
        +String status
    }
    class Attempt {
        +UUID id
        +String answer
        +boolean correct
    }
    class Achievement {
        +Long id
        +String code
    }
    class EarnedAchievement {
        +Instant earnedAt
    }
    class Notification {
        +Long id
        +String kind
        +Instant readAt
    }
    User "1" -- "0..*" LearningProfile
    LearningProfile "1" -- "0..*" DialogueSession
    Topic "0..1" -- "0..*" DialogueSession
    DialogueSession "1" *-- "0..*" Message
    LearningProfile "1" -- "0..*" Mistake
    LearningProfile "1" *-- "1" Progress
    LearningProfile "1" -- "0..*" Exercise
    Word "0..1" -- "0..*" Exercise
    Mistake "0..1" -- "0..*" Exercise
    Exercise "1" -- "0..1" Attempt
    LearningProfile "1" -- "0..*" EarnedAchievement
    Achievement "1" -- "0..*" EarnedAchievement
    LearningProfile "1" -- "0..*" Notification
    Exercise "1" -- "0..*" Notification
    Progress ..> Word : IDs in arrays
```
У Exercise ровно одна из связей Word/Mistake заполнена. Диаграмма показывает ключевые атрибуты, а не все колонки SQL.

## 2. Схема компонентов (Mermaid flowchart)
```mermaid
flowchart LR
    U[Ученик] --> UI[Веб-клиент]
    UI --> C[REST Controllers]
    subgraph Java[Java Spring Boot]
      C --> P[ProfileService]
      C --> D[DialogueService]
      C --> R[ReviewService]
      C --> AL[AiLearningService]
      S[DailyScheduler] --> R
      R --> G
      AL --> A[AiClient]
      P --> RE[Repositories]
      D --> RE
      R --> RE
      G --> RE
      AL --> RE
    end
    A -->|Internal HTTP JSON| API
    subgraph Python[Python AI service]
      API[Internal API] --> T[Trainer]
      API --> L[Tutor]
      T --> V[Vocabulary filter]
      L --> V
      L --> AD[LLM adapter]
    end
    AD --> M[LLM provider]
    RE -->|Words via AiClient| A[(PostgreSQL)]
    RE --> DB
```
Java отвечает за хранение состояния; Python — за анализ текста и генерацию. Интерфейс AiClient отделяет бизнес-логику от внешнего HTTP-вызова.

## 3. Диаграмма последовательности: сообщение в диалоге
```mermaid
sequenceDiagram
    actor U as Ученик
    participant W as Веб-клиент
    participant J as Spring
    participant D as PostgreSQL
    participant P as Python
    participant L as LLM
    U->>W: Ввод фразы
    W->>J: POST messages, request_id
    J->>D: Проверка доступа и ранее сохраненного результата
    alt Повтор уже выполненного запроса
        D-->>J: Сохраненный результат
        J-->>W: Прежний ответ
    else Новый запрос
        D-->>J: Профиль и история
        J->>P: Язык, уровень, тема, текст
        P->>L: Запрос реплики и исправлений
        alt Успешный ответ
            L-->>P: Реплика и исправления
            P-->>J: Проверенная структура
            J->>D: Транзакция: сообщения, ошибки, активность
            D-->>J: Результат сохранен
            J-->>W: Реплика и объяснения
        else Тайм-аут или некорректный ответ
            P-->>J: Ошибка сервиса
            J-->>W: 503/502, можно повторить
        end
    end
```
В текущем коде этапа 5 запрос выполняется внутри транзакции с блокировкой строки сессии (тайм-аут ограничен). При повторе UUID читается ранее сохранённый результат. Вынесение сетевого запроса из транзакции — возможная оптимизация. Структурированные исправления сохраняются в messages.payload для воспроизведения ответа.

## 4. Диаграмма последовательности: упражнение
```mermaid
sequenceDiagram
    actor U as Ученик
    participant J as ReviewService
    participant D as PostgreSQL
    participant G as GamificationService
    U->>J: Ответ + attempt_id
    J->>D: Начало транзакции, блокировка профиля
    alt Попытка уже есть
        D-->>J: Прежний результат
    else Новая попытка
        J->>D: Проверка статуса и допустимых ответов
        J->>D: Запись попытки, обновление прогресса и задания
        J->>G: Проверка достижений
        G->>D: Запись новых достижений
    end
    J->>D: Commit
    J-->>U: Результат и прогресс
```
