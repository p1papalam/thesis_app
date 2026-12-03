# Структура миграций PostgreSQL / Flyway

| Файл в src/main/resources/db/migration | Содержимое |
|---|---|
| V1__java_backend.sql | Исходная схема: events, jobs, outbox/inbox, results, alerts, incidents, audit. Оставлена побайтно без изменений относительно предыдущего архива. |
| V2__execution_provenance_and_result_integrity.sql | execution_mode у задания, producer у результата, is_mock у алертов/инцидентов, связь inbox с заданием, диагностическое поле outbox. |
| V3__processing_and_incident_query_indexes.sql | Индексы выборки outbox, просмотра инцидентов и связей результатов. |

## Правила

1. Применённые V-файлы не переименовываем и не редактируем. Следующее изменение — новый V4__описание.sql. Даже добавление комментария меняет checksum.
2. Миграции выполняет Flyway при запуске Spring до JDBC-сценариев. История — thesis_java_schema_history. clean-disabled=true, validate-on-migrate=true. baseline-on-migrate не включается автоматически.
3. Один номер версии используется один раз во всём проекте. На старте удобно держать все файлы в одном каталоге; имя файла содержит предмет изменения. Подкаталоги допустимы, но номера всё равно глобальны.
4. ALTER TABLE/индексы идут в V-файлы; повторяемые views/functions при необходимости — в R__*.sql. Демонстрационные события не являются production migration: они лежат в examples и поступают через API.
5. Настройки БД/имя history table/locations — application.conf. Схема SQL, имена таблиц, CHECK и FK — в миграциях. Имя DB не зашивается в CREATE DATABASE: БД создаётся отдельно при развёртывании.
6. V2/V3 не удаляют существующие события и инциденты. Старые записи имеют is_mock=false; producer старых результатов = LEGACY_UNKNOWN, так как их происхождение неизвестно. execution_mode старых заданий = EXTERNAL. Не переключайте старые pending-задания на mock автоматически.
7. Flyway Community не даёт универсального автоматического отката: исправление новой forward-миграцией либо восстановление заранее проверенного backup. Для тяжёлых ALTER на большом потоке потребуется отдельный план блокировок/expand-contract; эти миграции предназначены для прототипа.

## Развёртывание поверх существующей V1

Сделайте резервную копию своей БД. Остановите только backend, обновите исходники и пересоберите backend. PostgreSQL volume не удаляйте. При старте Flyway проверит checksum V1 и применит только V2/V3. История и данные остаются в прежней БД.

Проверка в psql (из oci-empty-services):

```bash
sudo docker compose exec postgres psql -U thesis_admin -d thesis
```

```sql
SELECT installed_rank, version, description, success
FROM thesis_java_schema_history ORDER BY installed_rank;
SELECT id, status, execution_mode FROM thesis_analysis_jobs;
SELECT producer, count(*) FROM thesis_analysis_results GROUP BY producer;
SELECT id, is_mock FROM thesis_incidents;
```

Схема нового проекта использует префикс thesis_ и отдельную history table относительно прежнего Kotlin-комплекта. Не меняйте имя Flyway history table на существующей Java-БД: это скроет историю от Flyway и вызовет конфликт CREATE TABLE.

## Шаблон следующей миграции

В docs/migration-templates/V_next__example.sql.template находится образец. Он специально вне db/migration и с другим расширением, поэтому не применяется. Для новой задачи скопируйте его, присвойте следующий номер и замените содержимое.

## Проверки

EmbeddedPipelineIntegrationTest сначала применяет только V1, сохраняет старую запись, затем старт приложения применяет V2/V3. Тест проверяет, что старая запись сохранилась и получила корректное значение is_mock. Тест opt-in: mvn -Dembedded.pg.tests=true test; используется временный native PostgreSQL, не ваша БД.

RabbitPipelineIntegrationTest использует временные PostgreSQL 18 и RabbitMQ в Docker и проверяет HTTP -> outbox -> очередь -> mock -> результат -> инцидент, повторную отправку и parking ошибочного сообщения. Без Docker этот тест пропускается.
