# Implementation Plan: Разрез качества рекомендаций по категориям

**Branch**: `003-category-quality` | **Date**: 2026-11-30 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/003-category-quality/spec.md`

## Summary

Добавляем один read-only эндпоинт: агрегат оценок с группировкой по категории оффера.
Запрос идёт от таблицы оценок (там есть индекс по `updated_at`), джойнит оффер и
категорию, считает `COUNT` и условную сумму. Порядок строк задаётся в сервисе — так
правило сортировки видно в коде и не зависит от диалекта SQL. Схема БД не меняется.

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 3.5.16, Spring Data JPA, MapStruct, Spring Security
(method security уже включена). Новых зависимостей нет.

**Storage**: PostgreSQL в prod, H2 в dev; читаются существующие таблицы
`recommendation_feedback`, `offers`, `categories`.

**Testing**: JUnit 5 + Mockito; сервисные, репозиторные и контроллерные тесты; отдельный
замер на 10 000 оценок.

**Target Platform**: JVM в Linux-контейнере.

**Project Type**: одиночный Spring Boot сервис.

**Performance Goals**: агрегат по категориям — один запрос, p95 ≤ 150 мс на 10 000 оценок.

**Constraints**: схема не меняется; контракт `/quality` и кэш рекомендаций не затрагиваются.

**Scale/Scope**: десятки категорий, тысячи оценок за 30 дней.

## Constitution Check

| Принцип | Как соблюдается | Статус |
|---|---|---|
| I. Слои и контракты | DTO → сервис → контроллер; наружу только DTO | PASS |
| II. Безопасность и зависимости | Новых зависимостей нет; `@PreAuthorize("hasRole('ADMIN')")` | PASS |
| III. Тест-first | Сначала падающие тесты: сортировка, согласованность сумм, 403 | PASS |
| IV. Схема через миграцию | Схема не меняется — миграция не нужна | PASS |
| V. Простота | Один запрос, сортировка в Java, без новых сущностей и кэшей | PASS |

**Complexity Tracking**: пусто.

## Project Structure

### Documentation

```text
specs/003-category-quality/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── category-quality-api.md
└── checklists/
    └── requirements.md
```

### Source Code

```text
src/main/java/com/example/bartexchangeai/
├── dto/recommendation/
│   └── CategoryQualityDto.java        категория, total, useful, ratio
├── repository/
│   └── RecommendationFeedbackRepository.java   + aggregateByCategory
├── service/RecommendationFeedbackService.java   + categorySummary
├── service/impl/RecommendationFeedbackServiceImpl.java
│       resolvePeriod (общий для обоих отчётов) + сортировка
└── controller/RecommendationFeedbackController.java  + GET /quality/by-category

src/test/java/com/example/bartexchangeai/
├── service/impl/RecommendationFeedbackServiceImplTest.java   + сортировка и период
├── service/impl/RecommendationFeedbackRepositoryTest.java    + группировка и согласованность
├── controller/RecommendationFeedbackControllerTest.java      + 200/403/400
└── perf/CategoryQualityPerformanceTest.java                  замер на 10 000 оценок
```

## Phase 0 — Research

Решения: [research.md](./research.md). Итог: группировка в SQL, сортировка в Java,
общий метод периода, без нового индекса до замера.

## Phase 1 — Design

- Проекция и правила: [data-model.md](./data-model.md)
- Контракт: [contracts/category-quality-api.md](./contracts/category-quality-api.md)
- Проверка: [quickstart.md](./quickstart.md)

## Traceability

| Требование | Где реализуется |
|---|---|
| FR-001 | `aggregateByCategory` + `categorySummary` → `List<CategoryQualityDto>` |
| FR-002, FR-011 | `resolvePeriod(from, to)`: те же правила, что у общей сводки |
| FR-003 | уникальность пары из фичи 002; дополнительных действий не требуется |
| FR-004 | join `f.offer → o.category`; `Offer.category` NOT NULL, группа «без категории» невозможна |
| FR-005 | компаратор в сервисе: total desc → ratio asc → name asc |
| FR-006 | `@PreAuthorize("hasRole('ADMIN')")` на методе контроллера |
| FR-007 | пустой результат запроса → пустой список, код 200 |
| FR-008 | интеграционный тест: сумма total по категориям = total сводки |
| FR-009 | сервис не инжектит `RecommendationCache` и не меняет оценки |
| FR-010 | миграции не добавляются |
| FR-012 | ratio считается в одном месте; при total = 0 строки не существует |

## Next

`/speckit-tasks` — задачи: запрос, DTO, сервис, контроллер, тесты и замер.
