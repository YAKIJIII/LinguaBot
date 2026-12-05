# Дорожная карта

Статус на момент подготовки: документация проекта, не реализация. Порядок работ предлагается для согласования.

| Этап | Результат | Критерий завершения |
|---|---|---|
| 1 | Vision, бланк практики, черновик ТЗ, предметная область, эскиз архитектуры | Требования сверены с темой, бланк дополнен персональными данными |
| 2 | ER-модель, UML, DDL, API и JSON-контракты | Схемы и сценарии согласованы; FR/TR сопоставлены с компонентами |
| 3 | Минимальный вертикальный сценарий | Клиент → Spring → Python → реальная LLM → сохранение результата → клиент |
| 4 | Тренер, три языка, словарь и векторы | Проверка предварительной оценки, фильтрация слов |
| 5 | Повторение, ECS-style, достижения, планировщик | Повторный вход, упражнение по ошибке, сохранение прогресса, уведомление |
| 6 | Интеграция и тесты | Проверены сценарии, изоляция, идемпотентность, тайм-аут и сериализация |
| 7 | Отчет и защита | Отчет от 15 страниц без приложений, слайды 8–14, доклад 5–7 минут |

## Предлагаемая структура репозитория после реализации
```
LinguaBot/
  README.md
  vision.md
  docs/
  backend/       # Java Spring Boot
  ai-service/    # Python NLP и LLM
  frontend/      # Веб-клиент
  migrations/    # PostgreSQL
  tests/         # Сквозные сценарии
  docker-compose.yml
  .env.example
```
Каталоги кода будут добавляться по мере наполнения; пустые заглушки не выдаются за реализацию.

## Источники для дальнейшего обзора
- Исходное задание на проект «Агент-учитель языка (LinguaBot)», предоставленное преподавателем.
- Vision LinguaBot: https://github.com/YAKIJIII/LinguaBot/blob/main/vision.md
- CineMatch (пример структуры, не источник требований): https://github.com/ryDIEv/CineMatch
- Council of Europe, CEFR Companion Volume (2020): https://www.coe.int/en/web/common-european-framework-reference-languages/cefr-companion-volume-and-its-language-versions
- Spring Boot: https://docs.spring.io/spring-boot/index.html
- spaCy: https://spacy.io/usage
- PostgreSQL JSON types: https://www.postgresql.org/docs/current/datatype-json.html
