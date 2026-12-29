# Unit-тесты сервиса синхронизации

`HabrSyncServiceTest` выполняется с Mockito и JUnit 5. В тесте нет реальной сессии
Hibernate и подключения к базе: используются mock-объекты `SessionFactory`, `Session`,
`Transaction`, `AuthorUpsertService`, `CategoryUpsertService` и `PublicationRepository`.
`PublicationMapper` подключён как `@Spy`, поэтому проверяется вызов реального маппера
при обновлении публикации.

Сценарии:

1. Публикация отсутствует по URL: сервис создаёт сущность, вызывает `save` и `commit`.
2. Публикация найдена по URL: сервис обновляет существующую сущность, не вызывает `save`
   и фиксирует транзакцию.
3. Репозиторий выбрасывает исключение при сохранении: сервис вызывает `rollback`,
   а `commit` не выполняется.

В проекте сервисы `AuthorUpsertService` и `CategoryUpsertService` уже инкапсулируют
соответствующие репозитории. В отличие от упрощённой схемы в методичке, тест мокирует
именно зависимости фактического конструктора `HabrSyncService`, не меняя архитектуру
основного приложения.

Запуск:

```bash
mvn -Dtest=HabrSyncServiceTest test
```
