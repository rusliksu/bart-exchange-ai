# Contract: RecommendationCache

**Feature**: 001-ai-response-cache | **Type**: внутренний контракт компонента

```java
package com.example.bartexchangeai.service.cache;

public class RecommendationCache {
    List<RecommendationDto> get(Long userId, Supplier<List<RecommendationDto>> loader);
    void invalidate(Long userId);
    void invalidateAll();
    CacheStats stats(); // com.github.benmanes.caffeine.cache.stats.CacheStats
    boolean enabled();
}
```

## Поведение

- **Получение**: если запись есть и не истекла — возвращается она, `loader` не вызывается
  (FR-001). Иначе `loader` вызывается один раз на ключ, результат сохраняется (FR-009).
- **Ошибка загрузчика**: исключение пробрасывается, запись не создаётся (FR-004).
- **Пустой результат**: сохраняется со сроком `empty-ttl`, по умолчанию 2 минуты (FR-010).
- **Инвалидация по пользователю**: удаляет только ключ `userId` (FR-003).
- **Полная инвалидация**: очищает все записи; логируется факт и причина без персональных
  данных (FR-011).
- **Отключённый кэш**: `enabled=false` — компонент вызывает `loader` и ничего не
  сохраняет (FR-008).

## Ограничения

- Кэш не переживает перезапуск и не разделяется между инстансами.
- Ключ не учитывает содержимое профиля — актуальность обеспечивается инвалидацией.
- Максимальный размер ограничен `max-size`; при переполнении Caffeine вытесняет
  записи по давности и частоте использования (встроенная политика W-TinyLFU, FR-006).

## Метрики

`/actuator/metrics/cache.gets`, `cache.evictions`, `cache.size` с тегом
`cache=recommendations-ai` (FR-007).
