# Implementation Plan: Карточка качества рекомендаций на веб-дашборде

**Branch**: `005-quality-card` | **Date**: 2026-11-30 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/005-quality-card/spec.md`

## Summary

На существующей серверной странице `/web` (Thymeleaf, шаблон `home`) добавляем блок
«Качество рекомендаций». Данные берём из уже готовых метрик фич 002–004, не пересчитываем.
Страница открыта анонимно (`/web/**` в `SecurityConfig` — `permitAll`), поэтому защита
строится на данных: для пользователя без `ADMIN` модель не заполняется, шаблон не рендерит
карточку, в HTML не попадает ни разметки, ни чисел.

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 3.5.16, Spring MVC + Thymeleaf, Spring Security
(уже в проекте). Новых зависимостей нет.

**Storage**: те же таблицы, что в 002–004; новых запросов к схеме не добавляется —
используются существующие методы репозитория/сервиса.

**Testing**: JUnit 5 + MockMvc для HTML-ответов; сервисные тесты сборки карточки;
опциональный замер страницы на 10 000 оценок.

**Target Platform**: JVM в Linux-контейнере.

**Project Type**: одиночный Spring Boot сервис с серверным UI.

**Performance Goals**: ответ страницы `/web` p95 ≤ 500 мс на 10 000 оценок.

**Constraints**: без клиентского JS и новых фреймворков; контракты API не меняются;
схема БД не меняется.

**Scale/Scope**: до 4 недель и 5 категорий в карточке.

## Constitution Check

| Принцип | Как соблюдается | Статус |
|---|---|---|
| I. Слои и контракты | Сборка карточки в сервисе, контроллер только рендерит; наружу DTO | PASS |
| II. Безопасность и зависимости | Данные только для `ADMIN`; новых зависимостей нет | PASS |
| III. Тест-first | Падающие тесты: нет карточки для не-админа, заглушки, лимиты | PASS |
| IV. Схема через миграцию | Схема не меняется | PASS |
| V. Простота | Существующая страница и шаблон, без JS и новых страниц | PASS |

**Complexity Tracking**: пусто.

## Project Structure

```text
specs/005-quality-card/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── quality-card-ui.md
└── checklists/requirements.md

src/main/java/com/example/bartexchangeai/
├── dto/recommendation/QualityCardDto.java      сводка + недели + категории + флаги
├── service/RecommendationFeedbackService.java  + qualityCard(from, to)
├── service/impl/RecommendationFeedbackServiceImpl.java
│       сборка карточки из summary/categorySummary/weeklySummary
├── controller/WebController.java               заполнение модели только для ADMIN
└── security/AuthorizationService.java          + isAdmin(Authentication)

src/main/resources/templates/home.html          блок карточки

src/test/java/com/example/bartexchangeai/
├── service/impl/RecommendationFeedbackServiceImplTest.java   лимиты, флаги, порядок
├── controller/WebControllerQualityCardTest.java              ADMIN / USER /匿名 / пусто / сбой
└── perf/QualityCardPagePerformanceTest.java                  p95 страницы на 10 000 оценок
```

## Phase 0 — Research

Решения: [research.md](./research.md). Итог: существующая страница `/web` и шаблон `home`,
сборка карточки в сервисе, проверка роли в контроллере, try/catch на метриках.

## Phase 1 — Design

- Модель представления: [data-model.md](./data-model.md)
- HTML-контракт: [contracts/quality-card-ui.md](./contracts/quality-card-ui.md)
- Проверка: [quickstart.md](./quickstart.md)

## Traceability

| Требование | Где реализуется |
|---|---|
| FR-001 | `QualityCardDto` + блок в `home.html`; числа из `summary` |
| FR-002 | `weeklySummary` за 4 недели, последние 4 строки, по возрастанию |
| FR-003 | `categorySummary` за 4 недели, первые 5 строк (порядок уже задан сервисом) |
| FR-004 | карточка собирается из тех же методов, что отдают API |
| FR-005 | `AuthorizationService.isAdmin(Authentication)` (новый метод) + проверка в `WebController` до заполнения модели; шаблон рендерит блок только при наличии данных |
| FR-006 | пустой период → `empty=true`, шаблон показывает «Данных пока нет» |
| FR-007 | `metricsAvailable=false` при исключении; остальная страница рендерится |
| FR-008 | шаблон `home`, без JS и новых страниц |
| FR-009 | контроллеры API и их DTO не меняются |
| FR-010 | миграций нет |
| FR-011 | период карточки — последние 28 дней, пользователь его не выбирает |
| FR-012 | порядок категорий наследуется из `categorySummary` (детерминированный) |

## Next

`/speckit-tasks` — задачи: DTO, сборка в сервисе, модель в контроллере, шаблон,
тесты видимости и заглушек, замер.
