# Implementation Plan: Динамика качества рекомендаций по неделям

**Branch**: `004-weekly-quality` | **Date**: 2026-11-30 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/004-weekly-quality/spec.md`

## Summary

Один read-only эндпоинт: за период выгружаем пары «время последнего изменения оценки +
полезность», группируем в Java по календарной неделе и отдаём строки по возрастанию недели.
Группировка в приложении выбрана осознанно: `date_trunc('week')` есть и в H2, и в PostgreSQL,
но семантика первого дня недели и тип результата различаются между диалектами, а цена ошибки —
сдвиг всех недель на один день. Схема БД не меняется.

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 3.5.16, Spring Data JPA, Spring Security (method security
уже включена). Новых зависимостей нет.

**Storage**: PostgreSQL в prod, H2 в dev; читается `recommendation_feedback`.

**Testing**: JUnit 5 + Mockito; сервисные, репозиторные, интеграционные, контроллерные тесты;
опциональный замер на 10 000 оценок.

**Target Platform**: JVM в Linux-контейнере.

**Project Type**: одиночный Spring Boot сервис.

**Performance Goals**: динамика — один запрос, p95 ≤ 150 мс на 10 000 оценок.

**Constraints**: схема не меняется; `/quality` и `/quality/by-category` не затрагиваются.

**Scale/Scope**: 12 недель по умолчанию, до 10 000 оценок в периоде.

## Constitution Check

| Принцип | Как соблюдается | Статус |
|---|---|---|
| I. Слои и контракты | DTO → сервис → контроллер, наружу только DTO | PASS |
| II. Безопасность и зависимости | Новых зависимостей нет; `@PreAuthorize("hasRole('ADMIN')")` | PASS |
| III. Тест-first | Падающие тесты: границы недель, отсутствие пустых недель, порядок, 403 | PASS |
| IV. Схема через миграцию | Схема не меняется — миграция не нужна | PASS |
| V. Простота | Один запрос, группировка в Java, без новых сущностей и кэшей | PASS |

**Complexity Tracking**: пусто.

## Project Structure

```text
specs/004-weekly-quality/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── weekly-quality-api.md
└── checklists/requirements.md

src/main/java/com/example/bartexchangeai/
├── dto/recommendation/WeeklyQualityDto.java        weekStart, weekEnd, total, useful, ratio
├── repository/RecommendationFeedbackRepository.java + weeklyVotes(from, to)
├── service/RecommendationFeedbackService.java       + weeklySummary
├── service/impl/RecommendationFeedbackServiceImpl.java
│       resolvePeriod(from, to, defaultDays) + группировка по неделе
└── controller/RecommendationFeedbackController.java + GET /quality/weekly

src/test/java/com/example/bartexchangeai/
├── service/impl/RecommendationFeedbackServiceImplTest.java   недели, порядок, период
├── service/impl/RecommendationFeedbackRepositoryTest.java    выборка пар за период
├── service/impl/WeeklyQualityConsistencyTest.java            сумма = общая сводка
├── controller/RecommendationFeedbackControllerTest.java      200/403/400/[]
└── perf/WeeklyQualityPerformanceTest.java                    10 000 оценок
```

## Phase 0 — Research

Решения: [research.md](./research.md). Итог: группировка в Java, общий период с настраиваемым
окном по умолчанию, отсутствие пустых недель — следствие группировки только по имеющимся строкам.

## Phase 1 — Design

- Модель и правила недели: [data-model.md](./data-model.md)
- Контракт: [contracts/weekly-quality-api.md](./contracts/weekly-quality-api.md)
- Проверка: [quickstart.md](./quickstart.md)

## Traceability

| Требование | Где реализуется |
|---|---|
| FR-001 | `weeklySummary` → `List<WeeklyQualityDto>` |
| FR-002 | `weekStart = date.with(previousOrSame(MONDAY))`, `weekEnd = weekStart + 6` |
| FR-003 | `resolvePeriod(from, to, 84)`; остальные отчёты используют 30 дней |
| FR-004 | уникальность пары из фичи 002; дополнительных действий не требуется |
| FR-005 | строки появляются только там, где есть оценки |
| FR-006 | сортировка по `weekStart` по возрастанию |
| FR-007 | `@PreAuthorize("hasRole('ADMIN')")` |
| FR-008 | пустой результат → пустой список, код 200 |
| FR-009 | интеграционный тест: сумма total по неделям = total сводки |
| FR-010 | сервис не инжектит `RecommendationCache` и не меняет оценки |
| FR-011 | миграции не добавляются |
| FR-012 | `from > to` → `InvalidOperationException` → 400 |
| FR-013 | ratio = useful / total, total > 0 у каждой строки |

## Next

`/speckit-tasks` — задачи: запрос пар, DTO, группировка, контроллер, тесты, замер.
