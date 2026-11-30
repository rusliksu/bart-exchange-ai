# Tasks: Разрез качества рекомендаций по категориям

**Input**: Design documents from `/specs/003-category-quality/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/category-quality-api.md

**Tests**: Обязательны — конституция требует тест-first на изменение поведения.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: можно параллельно (разные файлы)
- **[Story]**: к какой истории относится (US1…US4)

## Phase 1: Setup (Shared Infrastructure)

- [x] T001 [P] DTO `src/main/java/com/example/bartexchangeai/dto/recommendation/CategoryQualityDto.java`: `categoryId`, `categoryName`, `total`, `useful`, `ratio` (data-model.md: CategoryQualityDto)
- [x] T002 [P] Метод `aggregateByCategory` в `repository/RecommendationFeedbackRepository.java`: JPQL `JOIN f.offer o JOIN o.category c`, `GROUP BY c.id, c.name`, `COUNT(f)` и `SUM(CASE WHEN f.useful = true THEN 1 ELSE 0 END)`, период по `updatedAt` (research.md R1, data-model.md: Источник данных)

## Phase 2: Foundational (Blocking Prerequisites)

- [x] T003 Падающий тест `service/impl/RecommendationFeedbackRepositoryTest.java`: две категории дают две строки с корректными `count`/`sum`; оценки вне периода не учитываются
- [x] T004 Реализовать `aggregateByCategory` до зелёного T003; вернуть `List<Object[]>` с колонками `id, name, count, useful`
- [x] T005 Падающий тест сервиса `service/impl/RecommendationFeedbackServiceImplTest.java`: сортировка (total desc, ratio asc, name asc), период по умолчанию 30 дней, `from > to` → `InvalidOperationException`, пустой результат → пустой список
- [x] T006 Сервис: вынести приватный `resolvePeriod(from, to)` и использовать в `summary` и новом `categorySummary(from, to)`; сортировка компаратором; маппинг `Object[]` → DTO (research.md R2, R3, R6)

**Checkpoint**: данные группируются и отдаются в правильном порядке на уровне сервиса.

## Phase 3: User Story 1 — разрез по категориям (P1) 🎯 MVP

**Goal**: администратор получает по строке на каждую категорию с оценками за период.

**Independent Test**: при известном наборе оценок разрез возвращает корректные числа по категориям.

- [x] T007 [US1] Тест сервиса: две категории с разным числом оценок и долей полезных дают две строки с `ratio = useful/total` (FR-001, FR-012)
- [x] T008 [US1] `GET /api/recommendations/quality/by-category` в `controller/RecommendationFeedbackController.java`: необязательные `from`/`to`, `@PreAuthorize("hasRole('ADMIN')")` (FR-006, contracts/category-quality-api.md)

**Checkpoint**: эндпоинт отдаёт разрез, MVP готов.

## Phase 4: User Story 2 — проблемные категории наверху (P2)

**Goal**: порядок строк помогает найти категорию с достаточной выборкой и худшим качеством.

**Independent Test**: три категории возвращаются в ожидаемом порядке по всем трём правилам, включая tie-break по имени.

- [x] T009 [US2] Тест сортировки: total desc → ratio asc → name asc на трёх-четырёх категориях (FR-005, US2)

## Phase 5: User Story 3 — согласованность с общей сводкой (P3)

**Goal**: сумма оценок по категориям равна `total` существующей сводки за тот же период.

**Independent Test**: для одного периода сумма `total` разреза равна `total` `GET /quality`.

- [x] T010 [US3] Интеграционный тест `service/impl/CategoryQualityConsistencyTest.java`: создать оценки в двух категориях, сравнить сумму `total` разреза с `summary()` за тот же период (FR-008, SC-002)

## Phase 6: User Story 4 — доступ и пустой период (P3)

- [x] T011 [US4] Контроллерные тесты: 200 с массивом, 403 без роли `ADMIN`, 400 при `from > to`, 200 и `[]` для пустого периода (FR-007, FR-011, SC-004, SC-006)

## Phase 7: Polish & Cross-Cutting

- [x] T012 [P] Замер `perf/CategoryQualityPerformanceTest.java`: 100 пользователей × 100 офферов = 10 000 оценок через репозитории, 3 прогрева и 20 замеров агрегата, печать p50/p95/p99, строгий порог 150 мс под `SC003_STRICT=true` (SC-003, research.md R5). Результат: p50 1.59 мс, p95 2.80 мс, p99 4.03 мс — индекс `offers.category_id` не нужен, миграция `012` не требуется
- [x] T013 [P] Обновить `README.md`: строка эндпоинта в API surface
- [x] T014 [P] Прогнать `./gradlew build` и `./gradlew dependencyCheckAnalyze --rerun-tasks` — оба зелёные
- [x] T015 Пройти сценарии `quickstart.md` — покрыто автотестами T007–T011; отметить в PR, что ручной прогон не нужен
- [x] T016 Проверить, что рекомендации и кэш не затронуты: существующие тесты `RecommendationFeedbackCacheIsolationTest` и `RecommendationCacheHttpIntegrationTest` зелёные (FR-009)

## Dependencies

```text
Phase 1 (T001, T002)
   └─► Phase 2 (T003 → T004, T005 → T006)
          ├─► US1 (T007, T008)          ← MVP
          ├─► US2 (T009)                требует T006
          ├─► US3 (T010)                требует T006 и существующей summary
          └─► US4 (T011)                требует T008
                 └─► Phase 7 (T012 … T016)
```

- Phase 2 блокирует всё: без запроса и сервиса нечего проверять.
- US2 и US3 зависят от сортировки и периода из T006, но не друг от друга.
- Замер T012 не блокирует функциональность — он решает вопрос индекса.

## Parallel Execution Examples

**Phase 1**: T001 (DTO) и T002 (запрос) — разные файлы.

**US1/US2**: T007 и T009 — один тестовый класс, поэтому последовательно; T008 (контроллер) можно вести параллельно T009.

**Polish**: T012, T013, T014 — разные области, параллельны.

## Implementation Strategy

1. **MVP**: Phase 1 + Phase 2 + US1 (T001…T008) — разрез отдаётся.
2. **Инкремент 2**: US2 — порядок строк.
3. **Инкремент 3**: US3, US4 — согласованность и доступ.
4. **Финал**: Phase 7 — замер, README, сборка, проверка отсутствия побочных эффектов.

Тесты пишутся до реализации в каждой фазе (конституция, принцип III).
