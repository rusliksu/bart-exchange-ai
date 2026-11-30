# Contract: API разреза качества по категориям

**Feature**: 003-category-quality | **Type**: HTTP API

## GET /api/recommendations/quality/by-category?from=YYYY-MM-DD&to=YYYY-MM-DD

Разрез качества за период сгруппированный по категории оффера. Только роль `ADMIN`.

- `from`, `to` — необязательные даты, включительно; по умолчанию последние 30 дней.
- `from > to` → 400.

**Ответ 200**

```json
[
  { "categoryId": 3, "categoryName": "Электроника", "total": 10, "useful": 3, "ratio": 0.3 },
  { "categoryId": 5, "categoryName": "Книги",        "total": 10, "useful": 9, "ratio": 0.9 },
  { "categoryId": 7, "categoryName": "Спорт",        "total": 4,  "useful": 4, "ratio": 1.0 }
]
```

| Код | Когда |
|---|---|
| 200 | успех, в том числе пустой массив при отсутствии оценок |
| 400 | `from` позже `to` или неверный формат даты |
| 403 | нет роли `ADMIN` |

## Гарантии

- Сумма `total` по строкам равна `total` ответа `GET /api/recommendations/quality`
  за тот же период (FR-008, SC-002).
- Строки отсортированы: `total` desc, затем `ratio` asc, затем `categoryName` asc (FR-005).
- Оценки за пределами периода не влияют на ответ.
- Запрос ничего не меняет: ни оценок, ни кэша рекомендаций (FR-009).
