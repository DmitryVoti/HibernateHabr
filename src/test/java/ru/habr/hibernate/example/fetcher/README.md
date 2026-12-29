# Тесты загрузчика страниц

`JsoupHabrPageFetcherTest` направляет загрузчик на заведомо недоступный локальный адрес
и проверяет, что ошибка сети преобразуется в `IllegalStateException`.
Тест не обращается к публичным ресурсам.

Запуск:

```bash
mvn -Dtest=JsoupHabrPageFetcherTest test
```
