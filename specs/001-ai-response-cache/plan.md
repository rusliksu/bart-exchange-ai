# Implementation Plan: Кэширование ответов Spring AI с инвалидацией

**Branch**: `001-ai-response-cache` | **Date**: 2026-11-29 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/001-ai-response-cache/spec.md`

## Summary

Сейчас рекомендации помечены `@Cacheable(value = "recommendations", key = "#userId")`, то есть
ключ не учитывает изменения данных, а пустые ответы живут те же 10 минут, что и полные.
План заменяет аннотацию на явный компонент `RecommendationCache` поверх Caffeine:

1. single-flight загрузка через `Cache.get(key, loader)` — один вызов модели на ключ;
2. разный срок жизни: 10 минут для непустого результата, 2 минуты для пустого;
3. точечная инвалидация по пользователю и массовая для изменений, влияющих на всех
   (офферы, обмены, отзывы);
4. статистика попаданий/промахов через `recordStats()` и Micrometer (Actuator уже подключён);
5. отключение кэша свойством без правки кода.

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 3.5.16, Spring AI 1.0.9 (openai-starter), Caffeine
(уже в `build.gradle`), Actuator, MapStruct, Liquibase. Новых зависимостей не требуется.

**Storage**: PostgreSQL в prod, H2 в dev; кэш — in-memory Caffeine в процессе.

**Testing**: JUnit 5, Mockito, `spring-security-test`; прогон — `./gradlew build`.

**Target Platform**: JVM в Linux-контейнере (Docker), один экземпляр приложения.

**Project Type**: одиночный Spring Boot сервис (REST + Thymeleaf-дашборд).

**Performance Goals**: попадание в кэш — p95 ≤ 50 мс; повторный запрос не обращается к модели.

**Constraints**: без новых зависимостей; схемы БД не касается; кэш не переживает рестарт;
несколько инстансов не синхронизируются.

**Scale/Scope**: до 1000 записей, около 5 рекомендаций на пользователя.

## Constitution Check

*GATE: проверяется до Phase 0 и повторно после Phase 1.*

| Принцип | Как соблюдается | Статус |
|---|---|---|
| I. Слои и контракты | Компонент живёт в `service/cache`, вызывается из `RecommendationServiceImpl`; DTO и контроллеры не меняются | PASS |
| II. Безопасность и зависимости | Новых зависимостей нет, Caffeine уже подключён; секреты не затрагиваются; `dependencyCheckAnalyze` остаётся зелёным | PASS |
| III. Тест-first | Сначала падающие тесты на попадание/промах, сроки жизни, single-flight и инвалидацию, затем реализация | PASS |
| IV. Схема БД | Миграции не нужны, сущности не меняются | PASS |
| V. Простота | Один компонент вместо магии аннотаций; без Redis и внешних кэшей; отключение одним свойством | PASS |

**Complexity Tracking**: пусто — нарушений нет.

## Project Structure

### Documentation (this feature)

```text
specs/001-ai-response-cache/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── recommendation-cache.md
└── checklists/
    └── requirements.md
```

### Source Code (repository root)

```text
src/main/java/com/example/bartexchangeai/
├── config/
│   ├── RecommendationCacheConfig.java        новый бин кэша и метрик
│   └── RecommendationCacheProperties.java    app.recommendation.cache.*
├── service/cache/
│   └── RecommendationCache.java              get / invalidate / invalidateAll / stats
└── service/impl/
    ├── RecommendationServiceImpl.java        убрать @Cacheable, вызывать кэш
    ├── UserServiceImpl.java                  invalidate(userId) после update
    ├── OfferServiceImpl.java                 invalidateAll() после create/update
    ├── ExchangeServiceImpl.java              invalidateAll() после create/updateStatus/complete/cancel
    └── ReviewServiceImpl.java                invalidateAll() после create/update

src/main/resources/application.properties     свойства кэша

src/test/java/com/example/bartexchangeai/
├── cache/RecommendationCacheTest.java        hit/miss, TTL, пустой результат, disabled
├── cache/RecommendationCacheConcurrencyTest.java   single-flight на 100 потоках
└── service/RecommendationCacheInvalidationTest.java  инвалидация из сервисов
```

## Phase 0 — Research

Решения и альтернативы: [research.md](./research.md). Итог: отдельный Caffeine-компонент,
single-flight через `Cache.get`, кастомный `Expiry`, инвалидация двух уровней,
метрики через `CaffeineCacheMetrics`.

## Phase 1 — Design

- Модель данных и свойства: [data-model.md](./data-model.md)
- Контракт компонента: [contracts/recommendation-cache.md](./contracts/recommendation-cache.md)
- Проверочный сценарий: [quickstart.md](./quickstart.md)

## Traceability

| Требование | Где реализуется |
|---|---|
| FR-001, FR-002 | `RecommendationCache.get`, ключ — идентификатор пользователя (`Long`) |
| FR-003 | вызовы `invalidate`/`invalidateAll` в сервисах-источниках |
| FR-004 | ошибка модели не попадает в запись: `Cache.get` не сохраняет исключения |
| FR-005, FR-010 | кастомный `Expiry`: 10 минут и 2 минуты для пустого результата |
| FR-006 | `maximumSize` в конфигурации Caffeine |
| FR-007 | `recordStats()` + `CaffeineCacheMetrics.monitor` |
| FR-008 | `app.recommendation.cache.enabled=false` — pass-through |
| FR-009 | атомарность `Cache.get` |
| FR-011 | `log.debug`/info при инвалидации без персональных данных |
| FR-012 | исключение пробрасывается в существующий `GlobalExceptionHandler` |

## Next

`/speckit-tasks` — разложить план на задачи по фазам и приоритетам историй.
