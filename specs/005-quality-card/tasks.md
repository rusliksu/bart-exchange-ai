# Tasks: Карточка качества рекомендаций на веб-дашборде

**Input**: Design documents from `/specs/005-quality-card/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/quality-card-ui.md

**Tests**: Обязательны — конституция требует тест-first на изменение поведения.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: можно параллельно (разные файлы)
- **[Story]**: US1…US4

## Phase 1: Setup

- [x] T001 [P] DTO `dto/recommendation/QualityCardDto.java`: `total`, `useful`, `ratio`, `weeks`, `categories`, `empty`, `metricsAvailable` (data-model.md)
- [x] T002 [P] Метод `isAdmin(Authentication)` в `security/AuthorizationService.java` + unit-тест: `ROLE_ADMIN` → true, остальные и `null` → false

## Phase 2: Foundational

- [x] T003 Падающий тест сервиса: `qualityCard(null, null)` собирает сводку, берёт не больше 4 последних недель и не больше 5 категорий, `empty` верен, период по умолчанию — 28 дней
- [x] T004 Сервис: `qualityCard(from, to)` в интерфейсе и `impl`; сборка из `summary`, `weeklySummary`, `categorySummary` без повторного расчёта (research.md R3, R4)
- [x] T005 Падающий тест: исключение при получении метрики → `metricsAvailable = false`, исключение наружу не уходит
- [x] T006 Обработка сбоя в сборке карточки: `try/catch` с `log.warn` (research.md R5)

**Checkpoint**: карточка собирается и переживает сбой метрики.

## Phase 3: User Story 1 — сводка для администратора (P1) 🎯 MVP

**Goal**: администратор видит на `/web` число оценок и долю полезных за 4 недели.

**Independent Test**: HTML для `ADMIN` содержит блок «Качество рекомендаций» и числа, совпадающие с API.

- [x] T007 [US1] Тест `WebControllerQualityCardTest`: `ADMIN` → в HTML есть «Качество рекомендаций», число оценок и доля (FR-001)
- [x] T008 [US1] `WebController`: для `ADMIN` заполняет модель карточкой за 28 дней; шаблон `home.html`: блок сводки (FR-001, research.md R1)

**Checkpoint**: MVP — администратор видит сводку на дашборде.

## Phase 4: User Story 2 — недели и категории (P2)

- [x] T009 [US2] Тест: в HTML для `ADMIN` не больше 4 недель (по возрастанию) и не больше 5 категорий, порядок как в `categorySummary` (FR-002, FR-003, SC-006)
- [x] T010 [US2] Шаблон: списки недель и категорий, доля в процентах с одним знаком, даты `dd.MM.yyyy` (research.md R6, contracts/quality-card-ui.md)

## Phase 5: User Story 3 — данные не видят посторонние (P2)

- [x] T011 [US3] Тест: для пользователя без `ADMIN` и для анонима в HTML нет строки «Качество рекомендаций» и нет чисел качества (FR-005, SC-002)
- [x] T012 [US3] `WebController`: проверка роли через `AuthorizationService.isAdmin` до заполнения модели; без роли атрибут не добавляется (research.md R2)

## Phase 6: User Story 4 — пусто и сбой не ломают страницу (P3)

- [x] T013 [US4] Тест: пустой период → «Данных пока нет», код 200, нулей нет (FR-006, SC-003)
- [x] T014 [US4] Тест: сервис карточки бросает исключение → «Данные недоступны», код 200, остальные блоки на месте (FR-007)
- [x] T015 [US4] Шаблон: ветки заглушек для пустого периода и недоступности метрики

## Phase 7: Polish

- [x] T016 [P] Замер `perf/QualityCardPagePerformanceTest.java`: 10 000 оценок, 20 запросов `/web`, печать p50/p95/p99, порог 500 мс под `SC005_STRICT=true` (SC-004) Результат: p50 16.33 мс, p95 20.91 мс, p99 21.90 мс на 10 000 оценок — порог 500 мс пройден
- [x] T017 [P] README: описание карточки в разделе веб-интерфейса
- [x] T018 [P] `./gradlew build` и `./gradlew dependencyCheckAnalyze --rerun-tasks` — оба зелёные
- [x] T019 Прогнать существующие тесты веб-страниц и API: регрессий 0 (SC-005, FR-009)
- [x] T020 Пройти сценарии `quickstart.md` — покрыто автотестами T007–T014; отметить в PR, что ручной прогон не нужен

## Dependencies

```text
Phase 1 (T001, T002)
   └─► Phase 2 (T003 → T004, T005 → T006)
          ├─► US1 (T007, T008)        ← MVP
          ├─► US2 (T009, T010)        требует T008
          ├─► US3 (T011, T012)        требует T008
          └─► US4 (T013–T015)         требует T008
                 └─► Phase 7 (T016 … T020)
```

- Phase 2 блокирует всё: без сборки карточки нечего рендерить.
- US2, US3, US4 независимы друг от друга, но все опираются на шаблон из T008.
- T016 — замер, функциональность от него не зависит.

## Parallel Execution Examples

**Phase 1**: T001 (DTO) и T002 (роль) — разные файлы.

**Polish**: T016, T017, T018 — разные области.

## Implementation Strategy

1. **MVP**: Phase 1 + Phase 2 + US1 (T001…T008).
2. **Инкремент 2**: US2 — недели и категории.
3. **Инкремент 3**: US3 — данные не для посторонних.
4. **Финал**: US4 и Phase 7 — заглушки, замер, README, сборка.

Тесты пишутся до реализации в каждой фазе (конституция, принцип III).
