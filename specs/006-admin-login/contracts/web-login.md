# Contract: Вход администратора в веб-интерфейс

**Feature**: 006-admin-login | **Type**: серверный HTML + сессия

## GET /web/login

Доступно анонимно. Возвращает 200 и страницу с формой.

**Разметка**

```html
<form method="post" action="/web/login">
  <input type="hidden" name="_csrf" value="...">
  <input name="username" autocomplete="username" required>
  <input name="password" type="password" autocomplete="current-password" required>
  <button type="submit">Войти</button>
</form>
```

| Параметр | Значение |
|---|---|
| `?error` | «Неверный логин или пароль» |
| `?logout` | «Вы вышли из системы» |

## POST /web/login

| Ситуация | Ответ |
|---|---|
| Верные данные и роль `ADMIN` | 302 → `/web`; создаётся сессия |
| Верные данные без `ADMIN` | 302 → `/web/login?error`; сессия аннулируется |
| Неверный логин или пароль | 302 → `/web/login?error` (тот же текст) |
| Нет CSRF-маркера | 403, форма не обрабатывается |
| Логин заблокирован | 302 → `/web/login?error` без проверки пароля |

## POST /web/logout

Требует CSRF-маркер. Успех — 302 → `/web/login?logout`, сессия завершена.

## Cookie сессии

| Атрибут | Значение |
|---|---|
| `HttpOnly` | да |
| `SameSite` | `Lax` |
| `Secure` | да в prod-профиле |
| Таймаут | 30 минут бездействия |

## Изоляция API

Сессионная cookie не даёт доступа к REST API: запрос к защищённому эндпоинту без заголовка
`Authorization` получает 401. JWT-заголовок, наоборот, не создаёт веб-сессию и не показывает
карточку качества.

## Проверки

`WebLoginTest`: вход, ошибка, CSRF, выход, блокировка после 5 неудач, отсутствие карточки
без входа. `WebSessionApiIsolationTest`: cookie не открывает API.
