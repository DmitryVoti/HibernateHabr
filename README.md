# HibernateHabr

Java-приложение для получения публикаций Habr, разбора HTML и сохранения статей,
авторов и категорий в реляционную базу данных через Hibernate ORM.

**Репозиторий:** [DmitryVoti/HibernateHabr](https://github.com/DmitryVoti/HibernateHabr)

Методичка по тестированию: [`docs/Лабораторная_работа_5_Тестирование_проекта_с_БД.pdf`](docs/Лабораторная_работа_5_Тестирование_проекта_с_БД.pdf).

## Требования

- JDK 25 или новее;
- Maven 3.9 или новее;
- подключение к сети требуется только для запуска приложения с реальными загрузчиками Habr.
  Автоматические тесты используют локальные HTML-файлы и in-memory H2 и не обращаются к Habr.

## Сборка и запуск тестов

Запустить весь набор тестов и построить отчёт JaCoCo:

```bash
mvn clean verify
```

Запустить тесты без очистки проекта:

```bash
mvn test
```

HTML-отчёт покрытия после успешного выполнения `mvn clean verify`:

```text
target/site/jacoco/index.html
```

Отдельные группы тестов:

```bash
mvn -Dtest=ArticleMapperTest test
mvn -Dtest=HabrSyncServiceTest test
mvn -Dtest=HabrSyncIntegrationTest test
mvn -Dtest=AppRunnerSchedulerTest test
mvn -Dtest='JsoupHabr*Test' test
```

## Структура проекта

```text
src/
├── main/
│   ├── java/ru/habr/hibernate/example/
│   │   ├── app/          # запуск приложения и периодический планировщик
│   │   ├── dto/          # DTO результатов парсинга
│   │   ├── entity/       # Hibernate-сущности Author, Category, Info, Publication
│   │   ├── fetcher/      # загрузка страниц Habr
│   │   ├── mapper/       # преобразование DTO в сущности и обновление сущностей
│   │   ├── parser/       # разбор ленты и страниц авторов
│   │   ├── repository/   # доступ к данным через Hibernate
│   │   └── service/      # синхронизация и upsert авторов/категорий
│   └── resources/        # конфигурация Hibernate и логирования
└── test/
    ├── java/ru/habr/hibernate/example/
    │   ├── app/          # тесты периодичности и устойчивости планировщика
    │   ├── fetcher/      # тесты обработки ошибки загрузки страницы
    │   ├── integration/  # интеграционные тесты Hibernate + H2
    │   ├── mapper/       # unit-тесты PublicationMapper
    │   ├── parser/       # offline-тесты HTML-парсеров
    │   └── service/      # unit-тесты HabrSyncService с Mockito
    └── resources/
        ├── fixtures/     # сохранённые HTML-страницы для тестов парсера
        └── hibernate.cfg.xml  # отдельная конфигурация тестовой H2 (create-drop)
```

Подробный текстовый отчёт по тестовым сценариям и порядку их проведения находится в
[`docs/Отчет_о_тестировании.md`](docs/Отчет_о_тестировании.md).

## Пирамида тестирования

| Уровень | Класс | Что проверяется |
|---|---|---|
| Unit | `ArticleMapperTest` | Создание `Publication`, двусторонние связи с автором, категориями и `Info`; обновление полей без потери ID и без старых обратных связей. |
| Unit | `HabrSyncServiceTest` | Сохранение новой публикации, обновление существующей без дублирования, фиксация и откат транзакции. Hibernate и база заменены mock-объектами. |
| Integration | `HabrSyncIntegrationTest` | Реальное сохранение в H2, повторная синхронизация, отсутствие дубликатов, rollback без осиротевших строк, устойчивость `equals/hashCode` в `HashSet` до и после получения ID. |
| Scheduler | `AppRunnerSchedulerTest` | Повторные запуски с интервалом и продолжение работы после исключения в одном из циклов. Тестируется тот же `ResilientTaskScheduler`, который использует `AppRunner`. |
| Parser | `JsoupHabrParserTest`, `JsoupHabrAuthorParserTest` | Разбор сохранённых страниц ленты и авторов. Сетевые запросы в тестах отключены через внедрение локального `HabrAuthorLoader`. |
| Fetcher | `JsoupHabrPageFetcherTest` | Преобразование ошибки загрузки в ожидаемое исключение на заведомо недоступном локальном порту. |

### Изоляция и тестовая БД

- Unit-тесты не создают `SessionFactory` и не запускают Hibernate.
- `HabrSyncService` в текущей архитектуре зависит от `AuthorUpsertService` и
  `CategoryUpsertService`, поэтому в unit-тестах мокируются именно эти зависимости,
  а также `PublicationRepository`, `SessionFactory`, `Session` и `Transaction`.
  Это сохраняет существующее разделение ответственности по сравнению с упрощённым
  примером из методички, где репозитории показаны непосредственно в конструкторе сервиса.
- Интеграционный тест загружает `src/test/resources/hibernate.cfg.xml`.
  Он использует отдельную БД `jdbc:h2:mem:habr_test_db` и стратегию `create-drop`.
  Данные основной базы не затрагиваются.
- В тестах парсинга используются `src/test/resources/fixtures/`; загрузчик страниц
  авторов подменён fixture-fetcher-ом, поэтому тестовый набор не зависит от сети.

## Покрытие

**Покрытие обязательных сценариев лабораторной работы: 100%** — реализованы оба сценария
маппера, три сценария unit-тестирования сервиса, три обязательных сценария интеграции,
дополнительный сценарий `equals/hashCode` и оба сценария планировщика.

JaCoCo включён в Maven lifecycle: фактическое покрытие исходного кода в процентах
формируется автоматически на фазе `test`. После `mvn clean verify` откройте
`target/site/jacoco/index.html`: там отдельно показаны line coverage и instruction
coverage. Это метрика исходного кода, она не тождественна покрытию тестовых сценариев.
