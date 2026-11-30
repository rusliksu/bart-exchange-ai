# Data Model: Кэш рекомендаций

**Feature**: 001-ai-response-cache | **Date**: 2026-11-29

Сущностей базы данных фича не добавляет: всё живёт в памяти процесса.

## CacheKey

| Поле | Тип | Описание |
|---|---|---|
| userId | Long | Владелец рекомендаций; изоляция пользователей (FR-002) |

Ключ — идентификатор пользователя. Версия промпта/алгоритма в ключ не входит:
параметры рекомендаций фиксированы конфигурацией, при их изменении приложение
перезапускается с пустым кэшем. Если версия промпта когда-нибудь станет меняться на
лету, ключ расширяется до составного — это отдельное изменение контракта.

## CacheEntry

| Поле | Тип | Описание |
|---|---|---|
| recommendations | List<RecommendationDto> | Готовый ответ модели, уже ограниченный `max-results`; в Caffeine это само значение записи |

Отдельных полей `empty`, `createdAt` и `hits` нет: пустота вычисляется по размеру
списка внутри `Expiry`, срок жизни отсчитывается Caffeine от момента записи, а
попадания и промахи считает Micrometer.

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
