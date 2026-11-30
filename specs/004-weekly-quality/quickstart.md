# Quickstart: динамика качества по неделям

**Feature**: 004-weekly-quality

## Подготовка

1. Поднять приложение на dev-профиле: `./gradlew bootRun --args='--spring.profiles.active=dev'`.
2. Создать пользователей, активные офферы и поставить оценки через
   `POST /api/recommendations/{offerId}/feedback` (фича 002) на разных неделях.
3. Выдать роль `ADMIN` через H2-консоль (`http://localhost:8080/h2-console`,
   JDBC URL `jdbc:h2:mem:testdb`, пользователь `sa`):
   `update users set role = 'ADMIN' where username = 'твой_логин';`.

## Сценарий 1 — динамика (P1)

`GET /api/recommendations/quality/weekly` → массив недель с `weekStart`, `weekEnd`,
`total`, `useful`, `ratio`. Для недели с 10 оценками и 7 полезными — `ratio = 0.7`.

## Сценарий 2 — разрыв вместо нуля (P2)

Оценки только в первой и третьей неделе периода → ровно две строки; недели между ними нет.

## Сценарий 3 — порядок (P3)

Строки идут от ранней недели к поздней.

## Сценарий 4 — доступ и пустой период (P3)

- Обычный пользователь → 403.
- Период без оценок → 200 и `[]`.
- `from` позже `to` → 400.
- Сумма `total` по неделям равна `total` из `GET /api/recommendations/quality`.

## Автоматическая проверка

```powershell
./gradlew test
```

Ожидаемо зелёные: сервисные тесты недель и порядка, репозиторная выборка, интеграционная
согласованность, контроллерные 200/401/403/400/[], опциональный замер
`WeeklyQualityPerformanceTest`.
