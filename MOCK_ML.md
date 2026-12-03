# Временная заглушка ML

MockAnalysisEngine не анализирует безопасность и не имитирует качество ML/XAI. Он нужен для проверки вашего софта. Триггер задаётся явно в payload.mockScenario, а результаты содержат producer=MOCK и isMock=true. Заголовок демонстрационного инцидента начинается с [MOCK].

## Режимы и включение

В application.conf:

```hocon
app.pipeline.enabled = false
app.pipeline.enabled = ${?PIPELINE_ENABLED}
app.analysis.mode = mock
app.analysis.mode = ${?ANALYSIS_MODE}
```

По умолчанию обработка очередей выключена. Чтобы включить демонстрацию, добавьте в существующий .env рядом с compose.yaml:

```dotenv
PIPELINE_ENABLED=true
ANALYSIS_MODE=mock
```

Обновлённый compose.java.yaml передаёт эти переменные в Java-контейнер. Остальные credentials остаются прежними.

```bash
sudo docker compose -f compose.yaml -f java-backend/compose.java.yaml up -d --build java-backend
```

## Полный путь

```mermaid
flowchart TD
    API["Приём событий"] --> DB["PostgreSQL: events + job + outbox"]
    DB --> Relay["Outbox relay"]
    Relay --> Jobs["RabbitMQ: analysis.jobs"]
    Jobs --> Mock["MockAnalysisEngine"]
    Mock --> Results["RabbitMQ: analysis.results"]
    Results --> Handler["Транзакционный result handler"]
    Jobs -. "ошибка после повторов" .-> Dead["analysis.dead"]
    Results -. "ошибка после повторов" .-> Dead
    Handler --> Incidents["Результат, алерт и mock-инцидент в БД"]
```

DefaultOutboxRelay забирает строки через lease / FOR UPDATE SKIP LOCKED, публикует persistent-сообщение с подтверждением и только затем отмечает published_at. Сетевое ожидание не держит транзакцию PostgreSQL. Истечение lease допускает повторную публикацию; обработка должна оставаться идемпотентной.

MockJobListener читает AnalysisJob, проверяет jobId/batchId/modelVersion по БД, загружает события и вызывает AnalysisEngine. Результат публикуется с confirm в analysis.results. Идентификаторы и содержимое повторного ответа стабильны: completedAt у mock равен времени создания задания, а фактическое время сохранения находится в БД. Это демонстрационные метки времени, не измерение задержки ML.

AnalysisResultListener вызывает транзакционный обработчик. Он блокирует строку job, проверяет происхождение/версию, сохраняет inbox/result/findings/evidence/incident/audit и завершает job. ACK производится после успешного возврата обработчика и commit. Идентичный повтор ничего не добавляет. Другой результат для завершённого job отвергается; при повторной публикации коллега должен сохранять исходный messageId и содержимое. Для переанализа создаётся новый job.

Начальная политика: одна finding -> один incident. Корреляция нескольких findings в один реальный инцидент пока не реализована.

## Сценарии

| Значение mockScenario | Результат |
|---|---|
| normal или отсутствие поля | COMPLETED, findings=[], инцидент не создаётся |
| alert | COMPLETED, демонстрационная finding по отмеченным событиям, mock-инцидент |
| error | FAILED, errorCode=MOCK_REQUESTED_FAILURE, инцидент не создаётся |

Если порция содержит и alert, и error, error имеет приоритет. Сценарий error — штатный FAILED-ответ заглушки, а не имитация обрыва RabbitMQ.

Поле, значения, severity, title и explanation настраиваются в application.conf -> app.analysis.mock. Не используйте этот режим для оценки качества детектора. В реальном external-режиме поле mockScenario не должно запускать никаких правил.

## Как проверить через API

Откройте SSH-туннель 8082 как в README. Из папки проекта на компьютере:

```bash
curl -u collector -H 'Content-Type: application/json' --data-binary @examples/mock-alert.json http://127.0.0.1:8082/api/v1/events/batches
curl -u developer http://127.0.0.1:8082/api/v1/analysis-jobs/JOB_ID
curl -u developer http://127.0.0.1:8082/api/v1/incidents
```

Первый ответ 202 означает, что данные и outbox сохранены. Через короткое время job станет COMPLETED, а список инцидентов покажет isMock=true. Замените JOB_ID фактическим UUID из ответа. Аналогично отправляйте mock-normal.json и mock-error.json. Их eventId различаются. Повтор того же файла проверяет дедупликацию и не создаёт новый job. Для независимого повторного сценария поменяйте eventId.

## Ошибки очередей

После app.pipeline.listener-attempts попыток ConfirmedParkingRecoverer публикует в analysis.dead JSON envelope с bodyBase64, sourceQueue, errorType и parkedAt. Подтверждение оригинала происходит только после подтверждённой публикации envelope. Если parking не подтверждён, исключение возвращается контейнеру и сообщение остаётся для повторной доставки.

Это отдельная очередь для ручного разбора, не автоматический replay. Чтобы повторить, сначала исправьте причину, декодируйте bodyBase64 и опубликуйте исходные bytes в правильную очередь. Не отправляйте envelope как AnalysisJob/AnalysisResult.

Нет удаления/TTL для outbox или inbox: политика очистки будет отдельной задачей. Для очередей сохраните ограничение ready-байтов из предыдущего init-queues.py (reject-publish) и контролируйте свободный диск. При недоступном брокере/базе возможны повторы; гарантии exactly-once не заявляются.

## Подключение коллеги

1. Остановите mock-consumer и дождитесь завершения mock-заданий либо явно разберите оставшиеся очереди. Не запускайте два разных потребителя одной очереди, если задания предназначены только одному из них.
2. Установите ANALYSIS_MODE=external, оставив PIPELINE_ENABLED=true; перезапустите backend.
3. Реальный worker потребляет analysis.jobs и публикует AnalysisResult с producer=EXTERNAL в analysis.results.
4. Для чтения входных данных внешним worker нужен отдельный защищённый API/адаптер. Он пока не реализован; не выдавайте worker полный административный доступ к БД.

Режим задания сохраняется в БД при его создании. Переключение настройки не превращает старые EXTERNAL-задания в MOCK. Существующие jobs из предыдущей V1 получают EXTERNAL и не предназначены для mock-потребителя.
