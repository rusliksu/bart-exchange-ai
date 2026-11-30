# Data Model: Динамика качества по неделям

**Feature**: 004-weekly-quality | **Date**: 2026-11-30

Схема БД не меняется: читается `recommendation_feedback`.

## WeeklyQualityDto (проекция, не таблица)

| Поле | Тип | Описание |
|---|---|---|
| weekStart | LocalDate | Понедельник недели |
| weekEnd | LocalDate | Воскресенье недели (`weekStart + 6`) |
| total | long | Оценок за неделю (в пределах периода) |
| useful | long | Из них полезных |
| ratio | double | `useful / total` |

## Правило недели

```text
weekStart = updatedAt.toLocalDate().with(previousOrSame(MONDAY))
weekEnd   = weekStart.plusDays(6)
```

Понедельник — первый день недели (ISO-8601). Даты считаются в часовом поясе приложения,
как и период отчётов.

## Период

| Поле | Описание |
|---|---|
| from | Начало, включительно; по умолчанию `to − 83` (12 недель) |
| to | Конец, включительно; по умолчанию сегодня |
| фильтр | `updated_at ∈ [from 00:00, to + 1 день)` |

Первая и последняя недели периода могут быть неполными — это следствие границ.

## Источник данных

```text
SELECT f.updated_at, f.useful
FROM recommendation_feedback f
WHERE f.updated_at >= :from AND f.updated_at < :toExclusive
```

Группировка в сервисе: каждая пара попадает ровно в одну неделю, сумма строк равна числу
отобранных оценок.

## Индексы

Новых не требуется: `idx_recommendation_feedback_updated_at` покрывает фильтр периода.
