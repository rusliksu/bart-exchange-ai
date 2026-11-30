# Data Model: Разрез качества по категориям

**Feature**: 003-category-quality | **Date**: 2026-11-30

Схема БД не меняется: фича читает `recommendation_feedback`, `offers`, `categories`.

## CategoryQualityDto (проекция, не таблица)

| Поле | Тип | Описание |
|---|---|---|
| categoryId | Long | Идентификатор категории |
| categoryName | String | Текущее имя категории |
| total | long | Количество оценок за период |
| useful | long | Из них полезных |
| ratio | double | `useful / total`, при `total = 0` строки нет (FR-012) |

## Период

| Поле | Тип | Описание |
|---|---|---|
| from | LocalDate | Начало, включительно; по умолчанию `to − 29` |
| to | LocalDate | Конец, включительно; по умолчанию сегодня |
| фильтр | — | `updated_at ∈ [from 00:00, to + 1 день)` |

## Источник данных

```text
recommendation_feedback f
  JOIN offers o      ON o.id = f.offer_id
  JOIN categories c  ON c.id = o.category_id
GROUP BY c.id, c.name
SELECT c.id, c.name, COUNT(f), SUM(CASE WHEN f.useful THEN 1 ELSE 0 END)
WHERE f.updated_at >= :from AND f.updated_at < :toExclusive
```

Одна строка на категорию. Пары «пользователь + оффер» не дублируются благодаря
уникальному индексу из фичи 002.

## Сортировка (правило продукта)

1. `total` по убыванию — категории с достаточной выборкой выше;
2. при равенстве `ratio` по возрастанию — хуже качество, выше строка;
3. при равенстве — `categoryName` по возрастанию, чтобы порядок был детерминирован.

## Индексы

Новых не требуется. Существующие: `idx_recommendation_feedback_updated_at`,
первичные ключи `offers.id` и `categories.id`. Решение о `offers.category_id`
принимается по результату замера (research.md, R5).
