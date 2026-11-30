# Implementation Plan: Обратная связь по рекомендациям

**Branch**: `002-recommendation-feedback` | **Date**: 2026-11-30 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/002-recommendation-feedback/spec.md`

## Summary

Добавляем хранение оценок полезности рекомендаций и агрегат качества. Оценка — это
upsert по паре «пользователь + оффер», агрегат — один SQL-запрос с условной суммой за
период. Оценки не участвуют в промпте и не трогают кэш: это зафиксированное решение,
а не временное упрощение.

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 3.5.16, Spring Data JPA, Liquibase, MapStruct,
Spring Security (method security уже включена для `UserController`). Новых зависимостей нет.

**Storage**: PostgreSQL в prod, H2 в dev; новая таблица `recommendation_feedback`.

**Testing**: JUnit 5 + Mockito; сервисные, контроллерные и репозиторные тесты; прогон `./gradlew build`.

**Target Platform**: JVM в Linux-контейнере.

**Project Type**: одиночный Spring Boot сервис.

**Performance Goals**: агрегат за 30 дней — один запрос; p95 рекомендаций не меняется (≤ 50 мс).

**Constraints**: схема — только через миграцию `011`; данные не попадают в промпт и кэш;
существующие changelog-файлы не редактируются.

**Scale/Scope**: оценки одного пользователя — единицы в день; агрегат по всей таблице за период.

## Constitution Check

| Принцип | Как соблюдается | Статус |
|---|---|---|
| I. Слои и контракты | DTO с валидацией → MapStruct → сервис → контроллер; наружу только DTO | PASS |
| II. Безопасность и зависимости | Новых зависимостей нет; агрегат только `ADMIN`; ошибки через `GlobalExceptionHandler` | PASS |
| III. Тест-first | Сначала падающие тесты: upsert, 404 неактивного оффера, период, 403 агрегата | PASS |
| IV. Схема через миграцию | Новая таблица — `db/changelog/011-create-recommendation-feedback.yaml`, пара «сущность + changelog» | PASS |
| V. Простота | Одна таблица, один агрегатный запрос, без новых сервисов и кэшей | PASS |

**Complexity Tracking**: пусто — нарушений нет.

## Project Structure

### Documentation

```text
specs/002-recommendation-feedback/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── recommendation-feedback-api.md
└── checklists/
    └── requirements.md
```

### Source Code

```text
src/main/java/com/example/bartexchangeai/
├── model/recommendation/
│   └── RecommendationFeedback.java        сущность, extends BaseEntity
├── repository/
│   └── RecommendationFeedbackRepository.java   upsert-поиск + агрегат
├── dto/recommendation/
│   ├── RecommendationFeedbackRequest.java      {useful}
│   ├── RecommendationFeedbackDto.java          ответ на оценку
│   └── QualitySummaryDto.java                  агрегат качества
├── mapper/
│   └── RecommendationFeedbackMapper.java        MapStruct
├── service/
│   ├── RecommendationFeedbackService.java
│   └── impl/RecommendationFeedbackServiceImpl.java   upsert + агрегат
├── controller/
│   └── RecommendationFeedbackController.java    POST /api/recommendations/{offerId}/feedback
│                                                GET  /api/recommendations/quality
└── exception/                                  без изменений, используем существующие типы

src/main/resources/db/changelog/
├── 011-create-recommendation-feedback.yaml    новая таблица, FK, уникальный индекс
└── db.changelog-master.yaml                   + include 011

src/test/java/com/example/bartexchangeai/
├── service/impl/RecommendationFeedbackServiceImplTest.java
├── service/impl/RecommendationFeedbackRepositoryTest.java   агрегат на реальной БД
└── controller/RecommendationFeedbackControllerTest.java     201/200/400/403/404
```

## Phase 0 — Research

Решения и альтернативы: [research.md](./research.md). Итог: upsert через репозиторий,
агрегат одним запросом, `@PreAuthorize("hasRole('ADMIN')")` на агрегате, путь
`/{offerId}/feedback`, кэш не трогаем.

## Phase 1 — Design

- Модель и миграция: [data-model.md](./data-model.md)
- API-контракт: [contracts/recommendation-feedback-api.md](./contracts/recommendation-feedback-api.md)
- Проверочный сценарий: [quickstart.md](./quickstart.md)

## Traceability

| Требование | Где реализуется |
|---|---|
| FR-001, FR-002 | `RecommendationFeedbackServiceImpl.rate`: поиск по паре, обновление вместо вставки |
| FR-003 | `RecommendationFeedback extends BaseEntity`: `created_at`, `updated_at` |
| FR-004 | проверка оффера: существует и `ACTIVE`, иначе `ResourceNotFoundException` → 404 |
| FR-005, FR-006 | сервис не вызывает `RecommendationCache`; тест «кэш не инвалидируется» |
| FR-007, FR-012 | `summary(from, to)`: значения по умолчанию 30 дней, валидация `from ≤ to` |
| FR-008 | уникальность пары в БД, агрегат по строкам таблицы |
| FR-009 | `ResponseEntity` 201/200, исключения → 400/403/404 |
| FR-010 | миграция `011` + `include` в мастер |
| FR-011 | FK `user_id` с `ON DELETE CASCADE` |
| FR-013 | `@PreAuthorize("hasRole('ADMIN')")` на методе агрегата |

## Next

`/speckit-tasks` — задачи по фазам: миграция и сущность → upsert → агрегат → тесты.
