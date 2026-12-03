# Проверка расширения с миграциями и ML mock

- Основные Java-классы и тесты скомпилированы ECJ для Java 21.
- JUnit: 20 тестов найдены, 18 прошли, 2 Docker/Testcontainers теста пропущены из-за отсутствия Docker.
- 5 интеграционных проверок выполнены на временном настоящем PostgreSQL 14.15 через embedded-postgres. Подтверждены: V1 -> V3, сохранение старой записи, normal/failed mock-результаты, единственный алерт/инцидент при повторе, откат неверных доказательств, lease/reclaim outbox.
- Spring context стартовал с application.conf, JDBC, Flyway и отключёнными queue consumers.
- V1 проверена побайтно: совпадает с предыдущей сохранённой версией.
- RabbitPipelineIntegrationTest подготовлен для PostgreSQL 18 + RabbitMQ 4.4, но здесь не запускался. Поэтому полный асинхронный HTTP/RabbitMQ путь не подтверждён этой проверкой.
- Maven загрузил зависимости; стандартная Maven-компиляция здесь ограничена отсутствием javac 21. Для проверки использованы ECJ 3.40 и JUnit Console. Docker build и Oracle deployment не выполнялись.
- Проверены XML/YAML/JSON и ZIP. В архиве нет target, временной БД, credentials или инструментов окружения.

Для повторения на своей машине: mvn test (unit + Docker tests при доступном Docker); mvn -Dembedded.pg.tests=true test дополнительно включает native PostgreSQL test.
