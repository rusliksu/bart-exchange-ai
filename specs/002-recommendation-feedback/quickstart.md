# Quickstart: проверка обратной связи по рекомендациям

**Feature**: 002-recommendation-feedback

## Запуск

```powershell
./gradlew bootRun --args='--spring.profiles.active=dev'
```

## Сценарий 1 — поставить и изменить оценку (P1)

1. Получить JWT: `POST /api/auth/register` или `POST /api/auth/login`.
2. Взять любой активный оффер: `GET /api/offers`.
3. `POST /api/recommendations/{offerId}/feedback` с телом `{"useful": true}` → ожидаем 201.
4. Повторить с `{"useful": false}` → ожидаем 200, `id` тот же, `updatedAt` изменился.

## Сценарий 2 — агрегат качества (P2)

1. Выдать пользователю роль `ADMIN` в БД.
2. `GET /api/recommendations/quality` → ожидаем 200, период последние 30 дней.
3. Повторить с `?from=2026-11-01&to=2026-11-30` → числа совпадают с ручным подсчётом.
4. Запрос без роли `ADMIN` → 403.

## Сценарий 3 — оценки не влияют на выдачу (P3)

1. Вызвать `GET /api/recommendations/user/{id}` дважды — второй ответ из кэша.
2. Поставить несколько оценок.
3. Повторить запрос рекомендаций: ответ тот же, в логе нет повторного вызова модели,
   `/actuator/metrics/cache.gets` показывает `hit`.

## Автоматическая проверка

```powershell
./gradlew test
```

Ожидаемо зелёные: `RecommendationFeedbackServiceImplTest`,
`RecommendationFeedbackRepositoryTest`, `RecommendationFeedbackControllerTest`.
