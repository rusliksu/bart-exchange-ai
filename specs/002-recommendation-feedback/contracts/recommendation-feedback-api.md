# Contract: API обратной связи по рекомендациям

**Feature**: 002-recommendation-feedback | **Type**: HTTP API

## POST /api/recommendations/{offerId}/feedback

Оценить рекомендацию. Требуется аутентификация.

**Request**

```json
{ "useful": true }
```

- `useful`: обязательное boolean.

**Ответы**

| Код | Когда | Тело |
|---|---|---|
| 201 | первая оценка пары | `RecommendationFeedbackDto` |
| 200 | повторная оценка, значение обновлено | `RecommendationFeedbackDto` |
| 400 | `useful` отсутствует или не boolean | стандартная ошибка |
| 401 | нет аутентификации | стандартная ошибка |
| 404 | оффер не найден или не `ACTIVE` | стандартная ошибка |

`RecommendationFeedbackDto`:

```json
{
  "id": 10,
  "offerId": 42,
  "useful": true,
  "createdAt": "2026-11-30T10:15:00",
  "updatedAt": "2026-11-30T10:15:00"
}
```

## GET /api/recommendations/quality?from=YYYY-MM-DD&to=YYYY-MM-DD

Агрегат качества. Только роль `ADMIN`.

- `from`, `to` — необязательные даты; по умолчанию последние 30 дней включительно.
- `from > to` → 400.

**Ответ 200**

```json
{
  "from": "2026-11-01",
  "to": "2026-11-30",
  "total": 120,
  "useful": 78,
  "ratio": 0.65
}
```

| Код | Когда |
|---|---|
| 200 | успех, в том числе при `total = 0` (`ratio = 0.0`) |
| 400 | `from` позже `to` или неверный формат даты |
| 403 | нет роли `ADMIN` |

## Гарантии

- Оценка не меняет ответ рекомендаций и не инвалидирует кэш (FR-005, FR-006).
- Повторный `POST` не создаёт вторую строку (FR-002).
- Агрегат читает только `recommendation_feedback` и не обращается к кэшу.
