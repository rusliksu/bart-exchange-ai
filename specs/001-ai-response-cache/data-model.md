# Data Model: Кэш рекомендаций

**Feature**: 001-ai-response-cache | **Date**: 2026-11-29

Сущностей базы данных фича не добавляет: всё живёт в памяти процесса.

## CacheKey

| Поле | Тип | Описание |
|---|---|---|
| userId | Long | Владелец рекомендаций; изоляция пользователей (FR-002) |
| promptVersion | String | Версия промпта/алгоритма; по умолчанию `"v1"`, меняется при правке промпта |

Ключ неизменяем; сравнение по обоим полям.

## CacheEntry

| Поле | Тип | Описание |
|---|---|---|
| recommendations | List<RecommendationDto> | Готовый ответ модели, уже ограниченный `max-results` |
| empty | boolean | Пустой результат живёт сокращённый срок (FR-010) |
| createdAt | Instant | Момент записи; используется `Expiry` |
| hits | long | Служебный счётчик попаданий для отладки (не вместо Micrometer) |

## Политика хранения

| Параметр | Значение по умолчанию | Источник |
|---|---|---|
| app.recommendation.cache.enabled | true | FR-008 |
| app.recommendation.cache.ttl | 10m | FR-005 |
| app.recommendation.cache.empty-ttl | 2m | FR-010 |
| app.recommendation.cache.max-size | 1000 | FR-006 |

## Инвалидация

| Источник изменения | Действие | FR |
|---|---|---|
| `UserServiceImpl.update` | `invalidate(userId)` | FR-003 |
| `OfferServiceImpl.create/update` | `invalidateAll()` | FR-003 |
| `ExchangeServiceImpl.create/updateStatus/complete/cancel` | `invalidateAll()` | FR-003 |
| `ReviewServiceImpl.create/update` | `invalidateAll()` | FR-003 |

## Состояние вне кэша

Схема БД, сущности и DTO не меняются; `application.properties` получает четыре новых
свойства в префиксе `app.recommendation.cache`.
