# Tasks: Динамика качества рекомендаций по неделям

**Input**: Design documents from `/specs/004-weekly-quality/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/weekly-quality-api.md

**Tests**: Обязательны — конституция требует тест-first на изменение поведения.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: можно параллельно (разные файлы)
- **[Story]**: US1…US4

## Phase 1: Setup

- [x] T001 [P] DTO `dto/recommendation/WeeklyQualityDto.java`: `weekStart`, `weekEnd`, `total`, `useful`, `ratio` (data-model.md)
- [x] T002 [P] Метод `weeklyVotes` в `repository/RecommendationFeedbackRepository.java`: JPQL `SELECT f.updatedAt, f.useful` с фильтром периода `[from, toExclusive)` (research.md R1)

## Phase 2: Foundational

- [x] T003 Падающий тест `service/impl/RecommendationFeedbackRepositoryTest.java`: выборка возвращает только оценки внутри периода, вне периода — пусто
- [x] T004 Реализовать `weeklyVotes` до зелёного T003
- [x] T005 Падающий тест сервиса: границы недели (понедельник/воскресенье), разрыв между неделями, порядок по возрастанию, период по умолчанию 84 дня, `from > to` → `InvalidOperationException`
- [x] T006 Сервис: `resolvePeriod(from, to, defaultDays)` (30 — старые отчёты, 84 — динамика) и `weeklySummary(from, to)` с группировкой по неделе и сортировкой (research.md R2, R3)

**Checkpoint**: недели считаются верно на уровне сервиса.

## Phase 3: User Story 1 — динамика по неделям (P1) 🎯 MVP

**Goal**: администратор получает по строке на каждую неделю с оценками.

**Independent Test**: при известном наборе оценок за две недели возвращаются две строки с корректными числами и границами.

- [x] T007 [US1] Тест сервиса: две недели дают две строки, `ratio = useful/total`, `weekEnd = weekStart + 6` (FR-001, FR-013)
- [x] T008 [US1] `GET /api/recommendations/quality/weekly` в `controller/RecommendationFeedbackController.java`: необязательные `from`/`to`, `@PreAuthorize("hasRole('ADMIN')")` (FR-007, contracts/weekly-quality-api.md)

**Checkpoint**: эндпоинт отдаёт динамику, MVP готов.

## Phase 4: User Story 2 — разрыв вместо нуля (P2)

- [x] T009 [US2] Тест сервиса: оценки только в первой и третьей неделе периода дают ровно две строки, недели между ними нет (FR-005, US2)

## Phase 5: User Story 3 — хронологический порядок (P3)

- [x] T010 [US3] Тест сортировки: недели, переданные в произвольном порядке, возвращаются от ранней к поздней; дублей нет (FR-006, SC-006)

## Phase 6: User Story 4 — доступ, пустой период, согласованность (P3)

- [x] T011 [US4] Контроллерные тесты: 200 с массивом, 401 без токена, 403 без `ADMIN`, 400 при `from > to`, 200 и `[]` для пустого периода (FR-007, FR-008, FR-012)
- [x] T012 [US4] Интеграционный тест `service/impl/WeeklyQualityConsistencyTest.java`: сумма `total` по неделям равна `summary().getTotal()` за тот же период (FR-009, SC-002)

## Phase 7: Polish

- [x] T013 [P] Замер `perf/WeeklyQualityPerformanceTest.java`: 10 000 оценок, 20 замеров, печать p50/p95/p99, порог 150 мс под `SC004_STRICT=true` (SC-003). Если p95 > 150 мс — перейти на SQL-группировку и зафиксировать это в PR, а не молча Результат: p50 11.56 мс, p95 16.63 мс, p99 21.53 мс на 10 000 оценок за 84 дня — группировка в Java остаётся, SQL-fallback не нужен
- [x] T014 [P] Обновить `README.md`: строка эндпоинта в API surface
- [x] T015 [P] `./gradlew build` и `./gradlew dependencyCheckAnalyze --rerun-tasks` — оба зелёные
- [x] T016 Проверить, что кэш и выдача рекомендаций не затронуты: `RecommendationFeedbackCacheIsolationTest` и `RecommendationCacheHttpIntegrationTest` зелёные (FR-010)
- [x] T017 Пройти сценарии `quickstart.md` — покрыто автотестами T007–T012; отметить в PR, что ручной прогон не нужен

## Dependencies

```text
Phase 1 (T001, T002)
   └─► Phase 2 (T003 → T004, T005 → T006)
          ├─► US1 (T007, T008)    ← MVP
          ├─► US2 (T009)          требует T006
          ├─► US3 (T010)          требует T006
          └─► US4 (T011, T012)    требуют T008
                 └─► Phase 7 (T013 … T017)
```

- Phase 2 блокирует всё: без выборки и группировки нечего проверять.
- US2 и US3 независимы друг от друга, обе опираются на T006.
- T013 решает только вопрос «Java или SQL»; функциональность от него не зависит.

## Parallel Execution Examples

**Phase 1**: T001 (DTO) и T002 (запрос) — разные файлы.

**Polish**: T013, T014, T015 — разные области.

## Implementation Strategy

1. **MVP**: Phase 1 + Phase 2 + US1 (T001…T008).
2. **Инкремент 2**: US2 — разрыв без ложного нуля.
3. **Инкремент 3**: US3 — порядок.
4. **Финал**: US4 и Phase 7 — доступ, согласованность, замер, README, сборка.

Тесты пишутся до реализации в каждой фазе (конституция, принцип III).
