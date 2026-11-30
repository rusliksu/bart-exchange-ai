# Tasks: Кэширование ответов Spring AI с инвалидацией

**Input**: Design documents from `/specs/001-ai-response-cache/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/recommendation-cache.md

**Tests**: Обязательны — конституция проекта требует тест-first на изменение поведения.

**Organization**: Задачи сгруппированы по историям из spec.md; каждая история даёт
самостоятельный инкремент.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: можно делать параллельно (разные файлы, нет зависимостей)
- **[Story]**: к какой истории относится (US1…US4)

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: свойства и типизированная конфигурация

- [x] T001 [P] Добавить в `src/main/resources/application.properties` свойства `app.recommendation.cache.enabled=true`, `app.recommendation.cache.ttl=10m`, `app.recommendation.cache.empty-ttl=2m`, `app.recommendation.cache.max-size=1000` (data-model.md: app.recommendation.cache.*)
- [x] T002 [P] Создать `src/main/java/com/example/bartexchangeai/config/RecommendationCacheProperties.java` — `@ConfigurationProperties(prefix = "app.recommendation.cache")`, поля `enabled`, `ttl`, `emptyTtl`, `maxSize`; валидация: `ttl > 0`, `0 < emptyTtl <= ttl`, `maxSize > 0` (data-model.md: CacheEntry.empty, политика хранения)

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: сам компонент кэша, без него истории не проверить

- [x] T003 Создать падающий тест `src/test/java/com/example/bartexchangeai/cache/RecommendationCacheTest.java`: попадание не вызывает loader, промах вызывает ровно один раз, `enabled=false` — pass-through (contracts/recommendation-cache.md)
- [x] T004 Реализовать `src/main/java/com/example/bartexchangeai/service/cache/RecommendationCache.java`: `get(userId, loader)` через `Cache.get`, `invalidate(userId)`, `invalidateAll()`, `stats()` (data-model.md: CacheKey, CacheEntry)
- [x] T005 Реализовать кастомный `Expiry` в `RecommendationCache.java`: непустой результат — `ttl`, пустой — `emptyTtl` (FR-005, FR-010)
- [x] T006 Тест TTL на управляемых часах: полный ответ живёт 10 минут, пустой — 2 минуты
- [x] T007 Создать `src/main/java/com/example/bartexchangeai/config/RecommendationCacheConfig.java`: бин Caffeine с `maximumSize(maxSize)`, `recordStats()`, `CaffeineCacheMetrics.monitor(registry, cache, "recommendations-ai")`

**Checkpoint**: компонент кэша покрыт тестами и умеет включаться/выключаться.

## Phase 3: User Story 1 — повторный запрос не оплачивается (P1) 🎯 MVP

**Goal**: второй одинаковый запрос возвращается из кэша, модель вызывается один раз.

**Independent Test**: два вызова `getRecommendationsForUser` подряд → мок `ChatClient` вызван один раз.

- [x] T008 [P] [US1] Падающий тест `src/test/java/com/example/bartexchangeai/service/RecommendationServiceCacheTest.java`: два вызова подряд → `chatClient.prompt()` ровно один раз, ответы идентичны
- [x] T009 [US1] Убрать `@Cacheable` из `RecommendationServiceImpl` и делегировать загрузку в `RecommendationCache` (FR-001, FR-002)
- [x] T010 [US1] Тест: ошибка модели не кэшируется — второй вызов снова обращается к модели, исключение оборачивается в `InvalidOperationException` как раньше (FR-004, FR-012)
- [x] T011 [US1] Прогнать `./gradlew test` — зелёный; старые тесты рекомендаций не сломаны

**Checkpoint**: MVP готов — кэш работает, модель вызывается один раз на ключ.

## Phase 4: User Story 2 — устаревшие рекомендации не показываются (P2)

**Goal**: изменение профиля, офферов, обменов и отзывов сбрасывает связанные записи.

**Independent Test**: изменить профиль через сервис → следующий запрос идёт в модель.

- [x] T012 [P] [US2] Тест `src/test/java/com/example/bartexchangeai/cache/RecommendationCacheInvalidationTest.java`: `invalidate(userId)` сбрасывает только свой ключ, `invalidateAll()` — все
- [x] T013 [P] [US2] `UserServiceImpl.update` → `invalidate(userId)` после сохранения (FR-003)
- [x] T014 [P] [US2] `OfferServiceImpl.create` и `update` → `invalidateAll()` (FR-003)
- [x] T015 [P] [US2] `ExchangeServiceImpl.create`, `updateStatus`, `complete`, `cancel` → `invalidateAll()` (FR-003)
- [x] T016 [P] [US2] `ReviewServiceImpl.create` и `update` → `invalidateAll()` (FR-003)
- [x] T017 [US2] Тест инвалидации из сервисов: Mockito `verify` на вызов кэша в каждой из четырёх точек, после инвалидации запрос — промах
- [x] T018 [US2] Логирование инвалидаций без персональных данных: событие, причина, количество записей (FR-011) + тест на отсутствие имени пользователя в сообщении

**Checkpoint**: данные меняются — кэш не отдаёт старое.

## Phase 5: User Story 3 — изоляция и ошибки (P3)

**Goal**: пользователи не получают чужие рекомендации, пустой ответ кэшируется отдельно.

**Independent Test**: два пользователя с одинаковыми параметрами получают разные записи.

- [x] T019 [P] [US3] Тест изоляции: результаты двух `userId` не пересекаются, ключи независимы (FR-002, SC-005)
- [x] T020 [P] [US3] Тест пустого результата: пустой список кэшируется на `emptyTtl`, второй вызов не идёт в модель (FR-010)
- [x] T021 [US3] Тест: исключение модели пробрасывается в `GlobalExceptionHandler` без подмены устаревшими данными (FR-012)

## Phase 6: User Story 4 — наблюдаемость и отключение (P3)

**Goal**: видно попадания и промахи; кэш отключается свойством.

- [x] T022 [P] [US4] Тест `src/test/java/com/example/bartexchangeai/cache/RecommendationCacheMetricsTest.java`: после попадания растёт `cache.gets`, бин metrics зарегистрирован (FR-007)
- [x] T023 [P] [US4] Тест `enabled=false`: loader вызывается на каждый запрос, кэш пуст (FR-008, SC-006)
- [x] T024 [US4] Описать в `README.md` раздел «Кэш рекомендаций»: свойства, метрики, как отключить

## Phase 7: Concurrency (FR-009, SC-007)

- [x] T025 Тест `src/test/java/com/example/bartexchangeai/cache/RecommendationCacheConcurrencyTest.java`: 100 потоков на один ключ → loader вызван один раз, все получили одинаковый результат

## Phase 8: Polish & Cross-Cutting

- [x] T026 [P] Убедиться, что `@Cacheable(value = "dashboard_stats")` и `spring.cache.caffeine.spec` не конфликтуют с новым компонентом; при необходимости оставить их как есть и зафиксировать в README
- [x] T027 [P] Прогнать `./gradlew build` и `./gradlew dependencyCheckAnalyze` — оба зелёные, без новых подавлений
- [x] T028 Пройти 4 сценария из `quickstart.md` на dev-профиле и записать результат в PR

- [x] T029 Замерить SC-002 на прогретом приложении и записать результат в `specs/001-ai-response-cache/perf/sc-002.md`

## Dependencies

```text
Phase 1 (T001, T002)
   └─► Phase 2 (T003 → T004 → T005 → T006, T007)
          ├─► US1 (T008 → T009 → T010 → T011)  ← MVP
          │      └─► US3 (T019, T020, T021)
          ├─► US2 (T012 … T018) — нужен компонент из Phase 2; сквозная проверка после T009
          └─► US4 (T022, T023, T024) — нужен Phase 2 и T009 для попаданий
                 └─► Phase 7 (T025)
                        └─► Phase 8 (T026 … T028)
```

- Phase 2 блокирует всё: без компонента нет ни одной проверки.
- US1 и US2 независимы по файлам, но US2-тесты сквозного уровня требуют T009.
- US3 и US4 опираются на US1 только в части попаданий.

## Parallel Execution Examples

**Phase 1**: T001 и T002 — разные файлы, стартуют одновременно.

**US2**: T013, T014, T015, T016 можно вести параллельно — четыре разных `*ServiceImpl`,
конфликтов нет; T017 идёт после них.

**US3/US4**: T019, T020, T022, T023 — разные тестовые классы, параллельны.

## Implementation Strategy

1. **MVP**: Phase 1 + Phase 2 + US1 (T001…T011). Уже даёт главный эффект — второй запрос
   не оплачивается.
2. **Инкремент 2**: US2 — инвалидация, без неё кэш опасен для данных.
3. **Инкремент 3**: US3, US4, Phase 7 — изоляция, наблюдаемость, защита от лавины.
4. **Финал**: Phase 8 — сборка, OWASP-скан, ручные сценарии.

Тесты пишутся до реализации в каждой фазе (конституция, принцип III). Если тест
невозможно написать до кода, задача переформулируется, а не пропускается.
