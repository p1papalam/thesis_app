# Классовая архитектура

Модульный монолит с портами и адаптерами. Один Spring Boot процесс, функциональные пакеты events, analysis, incidents. Изменяемые интеграции отделены интерфейсами. Контракты HTTP и очередей не используются как сущности БД.

```mermaid
classDiagram
    direction TB
    class EventController
    class EventRequestMapper
    class IngestEventsUseCase {
      <<interface>>
      ingest(command)
    }
    class EventIngestionService
    class EventRepository {
      <<interface>>
      createBatch()
      insertIfNew()
    }
    class AnalysisJobRepository {
      <<interface>>
      create()
      find()
    }
    class OutboxWriter {
      <<interface>>
      append()
    }
    class JdbcEventRepository
    class JdbcAnalysisJobRepository
    class JdbcOutboxWriter
    EventController --> EventRequestMapper
    EventController --> IngestEventsUseCase
    IngestEventsUseCase <|.. EventIngestionService
    EventIngestionService --> EventRepository
    EventIngestionService --> AnalysisJobRepository
    EventIngestionService --> OutboxWriter
    EventRepository <|.. JdbcEventRepository
    AnalysisJobRepository <|.. JdbcAnalysisJobRepository
    OutboxWriter <|.. JdbcOutboxWriter
```

## Назначение классов

| Класс / интерфейс | Ответственность |
|---|---|
| Application | Точка запуска и поиск конфигурации |
| HoconEnvironmentPostProcessor | Загружает HOCON до создания Spring context |
| AppProperties | Типизированные, проверяемые настройки |
| CoreConfiguration | Clock и генератор UUID для воспроизводимых тестов |
| SecurityConfiguration | Временные отдельные developer/collector principals |
| RabbitConfiguration | Объявляет очереди из настроек |
| RequestBodyLimitFilter | Ограничивает размер тела, включая chunked запросы |
| EventController | HTTP-приём и ответ 202 после завершения сценария |
| EventRequestMapper | Перевод HTTP DTO в команду, проверка динамических лимитов |
| EventInput / EventBatchRequest | Входной HTTP-контракт |
| SecurityEvent / SourceType | Представление события внутри приложения |
| IngestEventsUseCase | Входной порт сценария |
| EventIngestionService | Транзакция события + задание + outbox |
| EventRepository | Порт хранения событий |
| JdbcEventRepository | PostgreSQL, JSONB, проверка конфликтов повторного eventId |
| AnalysisJobRepository | Порт задания и чтения статуса |
| JdbcAnalysisJobRepository | SQL заданий |
| JobController | Чтение задания (простой query без бизнес-операций) |
| OutboxWriter / JdbcOutboxWriter | Сохранение задания к отправке в текущей транзакции |
| OutboxMessage | Независимое представление исходящего сообщения |
| MessagePublisher / RabbitMessagePublisher | Отправка persistent сообщения и проверка confirm + return |
| OutboxRelay | Интерфейс обработчика; DefaultOutboxRelay + JdbcOutboxStore реализуют claim/lease, publish, backoff |
| AnalysisResult / Finding | Предлагаемый контракт ответа модуля коллеги |
| HandleAnalysisResultUseCase | Входной порт; DefaultAnalysisResultHandler реализует транзакционную обработку |
| Incident / IncidentRepository | Состояние и порт хранения инцидента |
| JdbcIncidentRepository | SQL, optimistic locking по version |
| ApiException / ApiExceptionHandler | Контролируемые HTTP-ошибки без SQL/секретов |

## SOLID

S: контроллер отвечает за HTTP, сервис — за сценарий, JDBC adapter — за SQL. Сервис координирует одну операцию, а не все функции системы.
O: новый адаптер хранения может реализовать порт без изменения сценария. Реляционная транзакция остаётся требованием текущей реализации; переход на другую модель данных не происходит автоматически.
L: реализации портов должны сохранять контракт — в частности, отличать идентичный дубль от конфликта eventId. Для новых адаптеров нужны одинаковые contract-тесты.
I: EventRepository, AnalysisJobRepository, OutboxWriter и MessagePublisher разделены; нет универсального StorageService на все операции.
D: сценарий принимает интерфейсы через конструктор. Никаких new JdbcRepository внутри бизнес-сценария, service locator или статического подключения к БД.

Spring @Transactional в application layer — осознанная зависимость от выбранного фреймворка. Domain records не зависят от Spring/JDBC. Query controller может читать простой порт напрямую; сложные query-сценарии следует выделять отдельно.

## Надёжность

В одной транзакции сохраняются batch, новые events, job и outbox. Подтверждение HTTP после commit. При совпадении collectorId/eventId сравнивается содержимое, а не только идентификатор. Разный контент вызывает 409 и rollback всей порции. Совпадение JSON проверяется PostgreSQL JSONB, независимо от порядка ключей. Время нормализуется к точности микросекунд PostgreSQL.

Полностью повторённая порция возвращает accepted=0, jobId=null. Пустая запись batch сохраняется для учёта приёма, но повторное задание не создаётся. В текущей версии одна порция новых событий создаёт одно задание. Окна анализа и корреляцию между порциями согласуйте с коллегой отдельно.


Outbox relay реализован DefaultOutboxRelay и JdbcOutboxStore. Сначала короткий атомарный claim, затем подтверждённая публикация и завершение по lease_owner. При повторе тот же job обрабатывается идемпотентно. OutboxSchedule работает только при app.pipeline.enabled=true.

MockAnalysisEngine реализует AnalysisEngine, а MockJobListener подключает его к RabbitMQ. При app.analysis.mode=external listener заглушки не запускается, а общий result handler остаётся активным. Аналитическая логика заглушки намеренно отсутствует: результат задаётся mockScenario.

DefaultAnalysisResultHandler использует AnalysisResultStore и IncidentRepository. Дедупликация и изменения сохраняются одной транзакцией, ACK следует после возврата listener. Повреждённые сообщения после ограниченных попыток перемещаются в analysis.dead с подтверждением публикации.

IncidentController предоставляет read-only list/detail. JDBC adapter поддерживает optimistic updateStatus, но HTTP изменения статусов/назначения/аудита действий сотрудников остаётся следующим этапом. Текущая связь finding->incident упрощённая; корреляция не реализована.

Схема расширена новыми версиями; V1 не изменена. execution_mode/producer/is_mock сохраняют происхождение данных при переключении режима. Подробности в MIGRATIONS.md и MOCK_ML.md.
