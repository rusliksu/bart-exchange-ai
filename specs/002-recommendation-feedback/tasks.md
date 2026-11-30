# Tasks: Обратная связь по рекомендациям

**Input**: Design documents from `/specs/002-recommendation-feedback/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/recommendation-feedback-api.md

**Tests**: Обязательны — конституция проекта требует тест-first на изменение поведения.

**Organization**: Задачи по историям из spec.md; каждая история даёт самостоятельный инкремент.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: можно делать параллельно (разные файлы, нет зависимостей)
- **[Story]**: к какой истории относится (US1…US4)

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: схема и сущность — фундамент для всех историй

- [x] T001 [P] Создать миграцию `src/main/resources/db/changelog/011-create-recommendation-feedback.yaml`: таблица `recommendation_feedback` (id identity, user_id → users on delete cascade, offer_id → offers, useful boolean not null, created_at, updated_at), уникальный индекс `uk_recommendation_feedback_user_offer (user_id, offer_id)`, индекс по `updated_at` (data-model.md: RecommendationFeedback)
- [x] T002 [P] Добавить `include file="011-create-recommendation-feedback.yaml"` в `db/changelog/db.changelog-master.yaml`; файлы 001–010 не трогать (конституция, принцип IV)
- [x] T003 Сущность `src/main/java/com/example/bartexchangeai/model/recommendation/RecommendationFeedback.java`: `extends BaseEntity`, `@ManyToOne User user`, `@ManyToOne Offer offer`, `boolean useful`, `@Table(uniqueConstraints = @UniqueConstraint(name = "uk_recommendation_feedback_user_offer", columnNames = {"user_id", "offer_id"}))` (data-model.md: RecommendationFeedback.useful)

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: слой доступа к данным и контракты DTO

- [x] T004 [P] `src/main/java/com/example/bartexchangeai/repository/RecommendationFeedbackRepository.java`: `Optional<RecommendationFeedback> findByUserIdAndOfferId(Long userId, Long offerId)`; `@Query("select count(f), coalesce(sum(case when f.useful = true then 1 else 0 end), 0) from RecommendationFeedback f where f.updatedAt >= :from and f.updatedAt < :toExclusive")` → `Object[]` (research.md R2)
- [x] T005 [P] DTO в `dto/recommendation/`: `RecommendationFeedbackRequest` (`@NotNull Boolean useful`), `RecommendationFeedbackDto` (id, offerId, useful, createdAt, updatedAt), `QualitySummaryDto` (from, to, total, useful, ratio) — контракт contracts/recommendation-feedback-api.md
- [x] T006 [P] MapStruct-маппер `mapper/RecommendationFeedbackMapper.java`: entity → `RecommendationFeedbackDto` с `@Mapping(source = "offer.id", target = "offerId")`
- [x] T007 Тест репозитория `src/test/java/com/example/bartexchangeai/service/impl/RecommendationFeedbackRepositoryTest.java`: агрегат считает total/useful за период, границы включительно, пустой период даёт `0/0`

**Checkpoint**: схема, сущность и запросы готовы — истории можно проверять.

## Phase 3: User Story 1 — оценить рекомендацию (P1) 🎯 MVP

**Goal**: пользователь ставит оценку, повтор меняет её без дубля.

**Independent Test**: два POST по одному офферу с разными значениями → одна строка, `updatedAt` изменился.

- [x] T008 [P] [US1] Падающий тест `service/impl/RecommendationFeedbackServiceImplTest.java`: первая оценка создаёт запись, повторная обновляет и не создаёт дубль (FR-002, SC-001)
- [x] T009 [US1] Сервис `service/RecommendationFeedbackService.java` + `service/impl/RecommendationFeedbackServiceImpl.java`: `rate(String username, Long offerId, boolean useful)`, поиск пользователя по username, проверка существования и `OfferStatus.ACTIVE` (FR-004), upsert, возврат `FeedbackResult(dto, created)`
- [x] T010 [US1] Тест: отсутствующий и неактивный оффер → `ResourceNotFoundException` (FR-004, 404)
- [x] T011 [US1] Контроллер `controller/RecommendationFeedbackController.java`: `POST /api/recommendations/{offerId}/feedback`, `ResponseEntity` 201 при создании и 200 при обновлении (FR-009, contracts/recommendation-feedback-api.md)
- [x] T012 [US1] Контроллерный тест `controller/RecommendationFeedbackControllerTest.java`: 201, 200, 400 без `useful`, 404 по неизвестному офферу

**Checkpoint**: MVP — оценка собирается и корректно обновляется.

## Phase 4: User Story 2 — агрегат качества (P2)

**Goal**: администратор видит количество оценок и долю полезных за период.

**Independent Test**: агрегат совпадает с ручным подсчётом; за пустой период — нули без ошибки.

- [x] T013 [P] [US2] Падающий тест сервиса: период по умолчанию 30 дней, `from > to` → `InvalidOperationException`, пустой период → `total = 0, ratio = 0.0` (FR-007, FR-012)
- [x] T014 [US2] `summary(from, to)` в сервисе: подстановка дат по умолчанию (`to = сегодня`, `from = to − 29`), валидация, вызов агрегата, расчёт `ratio` (research.md R3)
- [x] T015 [US2] `GET /api/recommendations/quality` в контроллере с `@PreAuthorize("hasRole('ADMIN')")` и необязательными `from`/`to` (FR-013)
- [x] T016 [US2] Тест контроллера: 200 с числами, 403 без роли `ADMIN`, 400 при `from > to` (SC-005, SC-004)

## Phase 5: User Story 3 — оценки не влияют на выдачу (P3)

**Goal**: оценки не инвалидируют кэш и не меняют рекомендации.

**Independent Test**: после нескольких оценок повторный запрос рекомендаций берётся из кэша.

- [x] T017 [US3] Тест `RecommendationFeedbackCacheIsolationTest`: закэшировать рекомендации, поставить 10 оценок, повторить запрос — модель не вызвана, кэш не инвалидирован (FR-005, FR-006, SC-003)

## Phase 6: User Story 4 — защита от чужих действий (P3)

**Goal**: оценка только от своего имени, агрегат только администратору.

**Independent Test**: оценка неаутентифицированным → 401; агрегат обычным пользователем → 403.

- [x] T018 [US4] Тест безопасности контроллера: неаутентифицированный `POST` → 401; обычный пользователь на `GET /quality` → 403; оценка пишется от имени из аутентификации (SC-004)

## Phase 7: Polish & Cross-Cutting

- [x] T019 [P] Обновить `README.md`: раздел API surface (оценка и качество) и описание, что оценки не влияют на промпт
- [x] T020 [P] Прогнать `./gradlew build` и `./gradlew dependencyCheckAnalyze --rerun-tasks` — оба зелёные, новых подавлений нет
- [ ] T021 Поднять prod-профиль (`docker compose up -d`), прогнать Liquibase и убедиться, что `ddl-auto=validate` проходит с новой таблицей (FR-010, принцип IV).
  Частично: `LiquibaseChangelogTest` применяет changelog 001–011 на H2 в режиме PostgreSQL и проверяет таблицу и уникальный индекс. Проверка `validate` на реальном PostgreSQL требует запущенного Docker Desktop и пока не выполнена.
- [x] T022 Пройти сценарии из `quickstart.md` — покрыто автотестами: `RecommendationFeedbackControllerTest` (201/200/400/403/404), `RecommendationFeedbackCacheIsolationTest` (кэш не инвалидируется), `RecommendationFeedbackRepositoryTest` (агрегат)

## Dependencies

```text
Phase 1 (T001, T002, T003)
   └─► Phase 2 (T004, T005, T006, T007)
          ├─► US1 (T008 → T009 → T010, T011 → T012)   ← MVP
          ├─► US2 (T013 → T014 → T015 → T016)          требует T004
          ├─► US3 (T017)                               требует US1
          └─► US4 (T018)                               требует T011 и T015
                 └─► Phase 7 (T019 … T022)
```

- Phase 2 блокирует все истории: без репозитория и DTO нечего проверять.
- US1 — единственный источник данных для US2, но код US2 не зависит от контроллера US1.
- US3 проверяет отсутствие связи с кэшем — нужен готовый US1.

## Parallel Execution Examples

**Phase 1**: T001 (миграция) и T002 (include) можно свести вместе, T003 (сущность) — параллельно им.

**Phase 2**: T004, T005, T006 — разные файлы, стартуют одновременно; T007 после T004.

**US1/US2**: T008 и T013 — разные тестовые классы, параллельны; T011 и T015 — разные контроллеры.

## Implementation Strategy

1. **MVP**: Phase 1 + Phase 2 + US1 (T001…T012) — оценки уже собираются.
2. **Инкремент 2**: US2 — агрегат для администратора.
3. **Инкремент 3**: US3, US4 — гарантии и доступ.
4. **Финал**: Phase 7 — сборка, OWASP, проверка миграции на prod-профиле, сценарии.

Тесты пишутся до реализации в каждой фазе (конституция, принцип III).
