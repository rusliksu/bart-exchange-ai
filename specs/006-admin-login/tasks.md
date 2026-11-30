# Tasks: Вход администратора в веб-интерфейс

**Input**: Design documents from `/specs/006-admin-login/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/web-login.md

**Tests**: Обязательны — конституция требует тест-first на изменение поведения.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: можно параллельно (разные файлы)
- **[Story]**: US1…US4

## Phase 1: Setup

- [ ] T001 [P] Конфигурация сессии в `application.properties`: `server.servlet.session.timeout=30m`, `cookie.http-only=true`, `cookie.same-site=lax`; в `application-prod.properties`: `cookie.secure=true` (FR-007, FR-011)
- [ ] T002 [P] `security/LoginAttemptService.java`: счётчик неудач и время блокировки в `ConcurrentHashMap`, 5 попыток / 15 минут, `reset(login)` (research.md R4)

## Phase 2: Foundational

- [ ] T003 Падающий тест `security/LoginAttemptServiceTest.java`: 4 неудачи не блокируют, 5 — блокируют, успех сбрасывает, истёкшая блокировка снимается
- [ ] T004 Реализовать `LoginAttemptService` до зелёного T003
- [ ] T005 Разделить `SecurityConfig` на две цепочки: `/web/**` — сессия, form-login, CSRF; всё остальное — прежний stateless JWT. `JwtAuthenticationFilter` только в API-цепочке (research.md R1, R2)

**Checkpoint**: веб-контур и API-контур больше не пересекаются.

## Phase 3: User Story 1 — вход и карточка (P1) 🎯 MVP

**Goal**: администратор входит через браузер и видит карточку качества.

**Independent Test**: GET `/web/login` отдаёт форму; POST с верными данными создаёт сессию,
и `/web` показывает карточку.

- [ ] T006 [US1] Тест `controller/WebLoginTest.java`: `GET /web/login` → 200, есть поля логина и пароля и CSRF-маркер (FR-001)
- [ ] T007 [US1] `GET /web/login` в `WebController` + `templates/login.html` + ссылка «Войти» в `fragments/navbar.html`
- [ ] T008 [US1] Тест: POST `/web/login` с CSRF и верными данными `ADMIN` → редирект на `/web`; следующий GET `/web` с сессией содержит карточку качества (FR-002, FR-003, SC-001)
- [ ] T009 [US1] `formLogin` в веб-цепочке + `AdminLoginSuccessHandler` (только `ADMIN`) + `LoginFailureHandler` (FR-003, FR-004, research.md R3)

**Checkpoint**: MVP — вход работает, карточка видна человеку в браузере.

## Phase 4: User Story 2 — одинаковый ответ на ошибку (P2)

- [ ] T010 [US2] Тест: несуществующий логин, верный логин с неверным паролем и пользователь без `ADMIN` дают одинаковый редирект `?error` и одинаковый текст (FR-005, SC-003)
- [ ] T011 [US2] Довести хендлеры: единый текст ошибки, аннулирование сессии для не-админа

## Phase 5: User Story 3 — выход и таймаут (P2)

- [ ] T012 [US3] Тест: POST `/web/logout` с CSRF → редирект `?logout`, после этого карточки на `/web` нет (FR-006, SC-006)
- [ ] T013 [US3] `logout()` в веб-цепочке + форма «Выйти» в `home.html` (только для вошедшего)
- [ ] T014 [US3] Проверка таймаута: тест читает `server.servlet.session.timeout` = `30m` и флаги cookie (FR-007, FR-011)

## Phase 6: User Story 4 — API остаётся отдельным контуром (P2)

- [ ] T015 [US4] Тест `controller/WebSessionApiIsolationTest.java`: после входа cookie не даёт доступа к `GET /api/users` (401); запрос с JWT-заголовком на `/web` не показывает карточку без сессии (FR-008, SC-004)

## Phase 7: CSRF и блокировка попыток

- [ ] T016 [P] Тест: POST `/web/login` без CSRF-маркера → 403, форма не обрабатывается (FR-009, SC-005)
- [ ] T017 [P] Тест: после 5 неудач даже верные данные отклоняются; после успешного входа счётчик сбрасывается (FR-010, SC-007)
- [ ] T018 `LoginAttemptFilter` + инкремент в failure handler, сброс в success handler; регистрация фильтра только в веб-цепочке

## Phase 8: Polish

- [ ] T019 [P] README: раздел про вход в веб-интерфейс (страница `/web/login`, сессия только для веб, API на JWT)
- [ ] T020 [P] `./gradlew build` и `./gradlew dependencyCheckAnalyze --rerun-tasks` — оба зелёные
- [ ] T021 Проверить регрессии: карточка качества (005) и защита API остаются зелёными (FR-013)
- [ ] T022 Пройти сценарии `quickstart.md` — покрыто автотестами T006–T017; отметить в PR, что ручной прогон не нужен

## Dependencies

```text
Phase 1 (T001, T002)
   └─► Phase 2 (T003 → T004, T005)
          ├─► US1 (T006 → T007 → T008 → T009)   ← MVP
          ├─► US2 (T010, T011)                  требует T009
          ├─► US3 (T012, T013, T014)            требует T009
          ├─► US4 (T015)                        требует T005 и T009
          └─► CSRF/блокировка (T016–T018)       требуют T009 и T004
                 └─► Phase 8 (T019 … T022)
```

- T005 (разделение цепочек) блокирует всё веб-поведение.
- T015 зависит и от цепочек, и от работающего входа.
- Блокировка (T017, T018) требует сервиса счётчика и хендлеров.

## Parallel Execution Examples

**Phase 1**: T001 (конфигурация) и T002 (сервис) — разные файлы.

**Phase 7**: T016 (CSRF) и T017 (блокировка) — разные сценарии, разные тестовые методы.

**Phase 8**: T019, T020 — независимы.

## Implementation Strategy

1. **MVP**: Phase 1 + Phase 2 + US1 (T001…T009).
2. **Инкремент 2**: US2 — одинаковый ответ на ошибку.
3. **Инкремент 3**: US3 — выход и таймаут.
4. **Финал**: US4, CSRF, блокировка, polish.

Тесты пишутся до реализации в каждой фазе (конституция, принцип III).
