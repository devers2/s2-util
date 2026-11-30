package io.github.devers2.s2util.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

/** {@link S2Cache#invalidate(String)} — 이름이 같은 동적 캐시만 버리고, 다음 조회가 다시 읽는다. */
@SuppressWarnings("rawtypes")
class S2CacheInvalidateTest {

    @Test
    void invalidate_drops_only_the_named_cache_and_reloads() {
        AtomicInteger loads = new AtomicInteger();
        AtomicInteger otherLoads = new AtomicInteger();
        Supplier<Optional<List>> get = () -> S2Cache.resolve("test-invalidate", "k", String.class, List.class, 10,
                k -> Optional.of(List.of(loads.incrementAndGet())));
        Supplier<Optional<List>> other = () -> S2Cache.resolve("test-invalidate-other", "k", String.class, List.class, 10,
                k -> Optional.of(List.of(otherLoads.incrementAndGet())));

        assertEquals(Optional.of(List.of(1)), get.get());
        assertEquals(Optional.of(List.of(1)), get.get());
        other.get();

        assertEquals(1, S2Cache.invalidate("test-invalidate"));
        assertEquals(Optional.of(List.of(2)), get.get());
        other.get();
        assertEquals(1, otherLoads.get());

        assertEquals(0, S2Cache.invalidate("test-invalidate-missing"));
        assertEquals(0, S2Cache.invalidate(null));
    }

    @Test
    void invalidate_covers_every_key_and_value_type_of_the_name() {
        S2Cache.resolve("test-invalidate-types", "k", String.class, String.class, 10, k -> Optional.of("v"));
        S2Cache.resolve("test-invalidate-types", 1, Integer.class, String.class, 10, k -> Optional.of("v"));
        assertEquals(2, S2Cache.invalidate("test-invalidate-types"));
    }
}
