# Java Spring: миграции и временный ML mock

Главные инструкции: **MIGRATIONS.md** и **MOCK_ML.md**. Для запуска очередей требуется явное PIPELINE_ENABLED=true; по умолчанию они выключены.


Java 21, Spring Boot 3.5.16, Maven, Spring MVC/JDBC/AMQP/Security, PostgreSQL, Flyway, HOCON. Это отдельный Java-проект; Kotlin-проект не перезаписывается.

## Что реализовано

- Загрузка application.conf и необязательного внешнего HOCON.
- Типизированные настройки с проверкой обязательных credentials.
- POST приёма порции событий, лимиты тела/полей и валидация.
- PostgreSQL adapters, транзакционное сохранение events + job + outbox.
- Дедупликация событий и конфликт 409 при повторном ID с другим контентом.
- Чтение задания по ID.
- RabbitMQ topology и publisher с подтверждением/проверкой возврата.
- Схема инцидентов/алертов/аудита и JDBC adapter инцидента.
- Реализации outbox relay, mock job listener и транзакционного result handler с bounded retry/confirmed parking.
- Read-only API списка и карточки инцидентов, provenance mock/external.

Это стартовый код, не завершённая система. Демонстрационный цикл обработки включается настройкой. Настоящая ML, GUI, корреляция и полноценная система пользователей остаются следующими этапами. model-version пока заглушка. Одно задание = новая часть одной входной порции, а не автоматически сформированное окно анализа.

## Конфигурация

Все адреса, порты, имена очередей, пути API, лимиты, параметры подключения и временные principals находятся в src/main/resources/application.conf. SQL находится в миграциях и JDBC adapters; имена JSON-полей и состояния домена являются контрактом и не должны произвольно меняться через конфиг. Версии зависимостей — pom.xml, параметры Docker — Dockerfile/Compose. Имена bootstrap-ресурса application.conf, метаданных Spring и ключей настройки остаются в коде.

Spring Boot самостоятельно HOCON не читает: HoconEnvironmentPostProcessor превращает его в PropertySource до построения context. Настройки приходят в классы через @ConfigurationProperties AppProperties, а не статический Constants.java. Привязка ${app.api...} в аннотациях маршрутов — стандартный Spring placeholder.

application.conf не содержит паролей. При запуске обязательны POSTGRES_PASSWORD, RABBITMQ_PASSWORD, DEV_API_PASSWORD, COLLECTOR_API_PASSWORD. DB_URL, DB_USER, RABBIT_HOST, RABBIT_PORT, RABBIT_USER, RABBIT_VHOST, SERVER_PORT необязательны и переопределяют значения из HOCON. Генерируйте разные длинные пароли (например, openssl rand -hex 24).

Можно передать APP_CONFIG_FILE=/app/config/application.conf либо --app.config-file=/path/application.conf. Внешний файл накладывается на встроенный. Указанный несуществующий файл вызывает отказ запуска. Для Docker этот файл сначала нужно смонтировать read-only. CLI/system properties/environment Spring имеют приоритет над HOCON. HOCON substitutions выполняются перед Spring binding: для URL, составляемых из других настроек, меняйте сам URL или HOCON substitution; Spring CLI override отдельной части не пересчитывает уже разрешённую строку.

Не выводите .env/config/env Actuator в общий доступ; endpoint health не раскрывает детали. JDBC url/password и имена аккаунтов из предыдущего OCI-комплекта используются для первого локального запуска. До реальных данных выделите DB migration role, ограниченный application role, отдельные RabbitMQ права и учётные записи сборщиков. Сейчас один collector ID соответствует одному development principal; это не многопользовательская платформа.

## Запуск в существующем комплекте Oracle

Скопируйте этот проект в oci-empty-services/java-backend. Существующие compose.yaml и .env сохраняются. Добавьте в .env DEV_API_PASSWORD и COLLECTOR_API_PASSWORD, если их нет. Пароли базы и брокера не генерируйте повторно.

Из oci-empty-services:

```bash
sudo docker compose -f compose.yaml -f java-backend/compose.java.yaml config --quiet
sudo docker compose -f compose.yaml -f java-backend/compose.java.yaml up -d --build java-backend
sudo docker compose -f compose.yaml -f java-backend/compose.java.yaml logs --tail=100 java-backend
```

Запускайте overlay вместе с первым compose.yaml. Build-путь считается от первого файла. Dockerfile включает Maven; на VM не требуется отдельный Maven. Если ранее включён Kotlin-бэкенд, остановите его перед этим шагом для экономии памяти. На публичном IP API не открывается: используется loopback и SSH-туннель.

На своём компьютере:

```bash
ssh -i ./oci-thesis.key -N -L 127.0.0.1:8082:127.0.0.1:8082 ubuntu@PUBLIC_IP
```

Проверка health (пароль вводится по приглашению):

```bash
curl -u developer http://127.0.0.1:8082/actuator/health
```

Отправка примера (из папки этого проекта на компьютере; в PowerShell используйте curl.exe):

```bash
curl -u collector -H 'Content-Type: application/json' --data-binary @examples/events.json http://127.0.0.1:8082/api/v1/events/batches
```

Ожидается HTTP 202 с batchId, jobId, accepted=1. Повтор — accepted=0, duplicates=1, jobId=null. С тем же eventId и другим host — 409. Логи находятся в БД, задание — в outbox. Если PIPELINE_ENABLED=true, relay отправляет задание в RabbitMQ; в mock-режиме оно получает демонстрационный результат.

```bash
curl -u developer http://127.0.0.1:8082/api/v1/analysis-jobs/JOB_ID
```

DEV_API_PASSWORD нужен developer, COLLECTOR_API_PASSWORD — collector. Collector не может читать задания или health, developer не может отправлять события. HTTP Basic допустим здесь через SSH-туннель; для реального внешнего входа нужны HTTPS и соответствующая схема учётных записей.

## База

Flyway применяет V1/V2/V3 при старте, пропуская уже применённые версии. Таблицы имеют префикс thesis_, история миграций thesis_java_schema_history — имена отличаются от прежних Kotlin-шаблонов. Именованные volumes Docker остаются прежними. Существующие таблицы не удаляются; для отдельного проекта лучше выделить отдельную БД/схему. Не запускайте на чужой схеме без проверки и резервной копии.

Последующие изменения — новые V2/V3 миграции. Схема содержит индексы времени/хоста и уникальность (collector_id,event_id). JSONB используется для полей разных источников, связи задаются обычными SQL колонками. Стратегия хранения/партиционирования логов будет отдельным этапом.

## Проверки

На машине с Java 21 и Maven:

```bash
mvn test
mvn package
```

HoconConfigurationTest проверяет загрузку, внешний override и приоритет.
EventIngestionServiceTest проверяет повторы, создание job/outbox и лимит до записи.
PostgresIngestionIntegrationTest и RabbitPipelineIntegrationTest используют Docker/Testcontainers и пропускаются без Docker.
EmbeddedPipelineIntegrationTest запускается явно через mvn -Dembedded.pg.tests=true test и проверяет V1 -> V3 и запись mock-результатов на временном native PostgreSQL. Этот тест не запускайте от root; все БД тестовые и удаляются после выполнения.

Не запускайте mvn clean, если хотите сохранить временные отчёты перед просмотром. Отчёты Surefire создаются в target/surefire-reports, в архив не входят.

Классы и связи подробно описаны в ARCHITECTURE.md. Реализация mock pipeline описана в MOCK_ML.md. Следующий этап — реальный worker, защищённая выдача ему входных данных, workflow сотрудника и корреляция.

