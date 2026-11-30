# Implementation Plan: Вход администратора в веб-интерфейс

**Branch**: `006-admin-login` | **Date**: 2026-11-30 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/006-admin-login/spec.md`

## Summary

Добавляем вторую цепочку безопасности для `/web/**`: сессия, форма входа, выход и CSRF —
только для веб-страниц. Существующая цепочка API остаётся stateless с JWT, к ней добавляется
лишь более узкий `securityMatcher`, чтобы контуры не пересекались. Вход разрешён только
роли `ADMIN`; неверные данные дают одинаковый ответ; попытки ограничиваются в памяти.

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 3.5.16, Spring Security, Thymeleaf. Новых зависимостей
нет — форма входа, сессии и CSRF есть в Spring Security; `thymeleaf-extras-springsecurity`
не добавляем (см. research.md R5).

**Storage**: схема не меняется; счётчик неудачных попыток — в памяти процесса.

**Testing**: JUnit 5 + MockMvc с реальным контекстом безопасности; сервисный тест счётчика.

**Target Platform**: JVM в Linux-контейнере.

**Project Type**: одиночный Spring Boot сервис (REST API + серверный веб-интерфейс).

**Performance Goals**: вход и рендер страницы входа — без тяжёлых операций; отдельных
критериев производительности нет.

**Constraints**: API-контракты не меняются; схема БД не меняется; новых зависимостей нет.

**Scale/Scope**: вход администратора раз в сессию; до 5 попыток на логин.

## Constitution Check

| Принцип | Как соблюдается | Статус |
|---|---|---|
| I. Слои и контракты | Контроллер отдаёт страницу, фильтры/хендлеры — в `security`; API не трогаем | PASS |
| II. Безопасность и зависимости | CSRF, HttpOnly, SameSite, Secure в prod, блокировка попыток; новых зависимостей нет | PASS |
| III. Тест-first | Падающие тесты: вход, ошибка, CSRF, блокировка, изоляция API | PASS |
| IV. Схема через миграцию | Схема не меняется | PASS |
| V. Простота | Встроенный form-login, счётчик в памяти, без новых сервисов и таблиц | PASS |

**Complexity Tracking**: пусто.

## Project Structure

```text
specs/006-admin-login/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── web-login.md
└── checklists/requirements.md

src/main/java/com/example/bartexchangeai/
├── config/SecurityConfig.java                     две цепочки: /web/** и остальное
├── security/LoginAttemptService.java              счётчик 5 попыток / 15 минут в памяти
├── security/LoginAttemptFilter.java               блокировка до попытки аутентификации
├── security/AdminLoginSuccessHandler.java         только ADMIN, иначе сессия аннулируется
├── security/LoginFailureHandler.java              единый ответ на любые неверные данные
└── controller/WebController.java                  GET /web/login → шаблон login

src/main/resources/
├── templates/login.html
├── templates/fragments/navbar.html                ссылка «Войти»
├── templates/home.html                            форма «Выйти» для вошедшего
└── application.properties (+ prod)                cookie сессии и таймаут 30 минут

src/test/java/com/example/bartexchangeai/
├── security/LoginAttemptServiceTest.java
├── controller/WebLoginTest.java                   вход, ошибки, CSRF, выход, блокировка
└── controller/WebSessionApiIsolationTest.java     cookie не даёт доступа к API
```

## Phase 0 — Research

Решения: [research.md](./research.md). Итог: две цепочки фильтров, встроенный form-login
с двумя хендлерами, блокировка в памяти, без новых зависимостей.

## Phase 1 — Design

- Состояние сессии и попыток: [data-model.md](./data-model.md)
- Поведение формы: [contracts/web-login.md](./contracts/web-login.md)
- Проверка: [quickstart.md](./quickstart.md)

## Traceability

| Требование | Где реализуется |
|---|---|
| FR-001 | `GET /web/login` в `WebController` + `login.html` |
| FR-002 | Веб-цепочка с сессией (`SessionCreationPolicy.IF_REQUIRED`) |
| FR-003 | Карточка качества читает `Authentication` из сессии; вход даёт `ROLE_ADMIN` |
| FR-004 | `AdminLoginSuccessHandler`: не-админ → сессия аннулируется и редирект на ошибку |
| FR-005 | `LoginFailureHandler` всегда редиректит на `/web/login?error` с одним текстом |
| FR-006 | `logout()` на `POST /web/logout` + форма в `home.html` |
| FR-007 | `server.servlet.session.timeout=30m` |
| FR-008 | API-цепочка остаётся stateless; JWT-фильтр только в ней; веб-цепочка его не содержит |
| FR-009 | CSRF включён только в веб-цепочке; API-цепочка `csrf.disable()` |
| FR-010 | `LoginAttemptService` + `LoginAttemptFilter` + failure handler |
| FR-011 | `server.servlet.session.cookie.http-only=true`, `same-site=lax`, prod: `secure=true` |
| FR-012 | миграций нет |
| FR-013 | API-контроллеры и DTO не меняются |

## Next

`/speckit-tasks` — задачи: цепочки, хендлеры, страница входа, шаблоны, тесты, конфигурация.
