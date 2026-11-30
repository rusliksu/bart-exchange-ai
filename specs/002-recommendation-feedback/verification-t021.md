# Проверка миграции 011 на PostgreSQL (T021)

**Feature**: 002-recommendation-feedback | **Дата**: 2026-11-30

## Условия

- PostgreSQL **16.16** в контейнере `postgres:16-alpine` (порт 55432)
- Приложение запущено с профилем `prod`: Liquibase включён, `spring.jpa.hibernate.ddl-auto=validate`
- Чистая база: все 11 changelog-файлов применялись с нуля

## Команды

```powershell
docker run -d --name bart-pg-t021 -e POSTGRES_DB=bartexchange \
  -e POSTGRES_USER=bartuser -e POSTGRES_PASSWORD=testpass \
  -p 55432:5432 postgres:16-alpine

$env:SPRING_PROFILES_ACTIVE = "prod"
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:55432/bartexchange"
$env:DB_PASSWORD = "testpass"
$env:JWT_SECRET = "<длинный тестовый секрет>"
$env:OPENAI_API_KEY = "dummy-key"
$env:SERVER_PORT = "18080"
./gradlew bootRun --console=plain
```

## Результат

| Проверка | Результат |
|---|---|
| Liquibase применён | 11 changeset, в том числе `011-create-recommendation-feedback.yaml` — «ran successfully in 38ms» |
| Hibernate `validate` | приложение стартовало: `Started BartExchangeAiApplication in 15.758 seconds`, ошибок схемы нет |
| Таблица | `recommendation_feedback`: `id bigint identity`, `user_id`, `offer_id`, `useful boolean`, `created_at`, `updated_at` |
| Ограничения | `recommendation_feedback_pkey` (p), `uk_recommendation_feedback_user_offer` (u), `fk_recommendation_feedback_user` (f), `fk_recommendation_feedback_offer` (f) |
| Каскад | `fk_recommendation_feedback_user` → `confdeltype = c` (ON DELETE CASCADE, FR-011) |
| Health | `/actuator/health` → `{"status":"UP"}` |

## Что это доказывает

Пара «сущность + changelog» согласована: `ddl-auto=validate` не нашёл расхождений между
`RecommendationFeedback` и таблицей. Уникальность пары и каскадное удаление оценок
существуют на уровне БД, а не только в коде.

## Ограничения проверки

- Прогон на одноразовом контейнере, не на боевой базе; данные после проверки удалены
  вместе с контейнером.
- OpenAI не вызывался: `OPENAI_API_KEY=dummy-key`, приложение поднималось без обращений к модели.
