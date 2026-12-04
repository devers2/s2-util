/**
 * S2Util Library
 *
 * Copyright 2020 - 2026 devers2 (이승수, Daejeon, Korea)
 * Contact: eseungsu.dev@gmail.com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * For more information, please see the LICENSE file in the root directory.
 */
package io.github.devers2.s2util.core;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import io.github.devers2.s2util.core.S2Cache.MethodHandleResolver.LookupType;
import io.github.devers2.s2util.core.S2Cache.MethodHandleResolver.MethodKey;
import io.github.devers2.s2util.core.cache.CacheAdapter;
import io.github.devers2.s2util.core.cache.CaffeineCacheAdapter;
import io.github.devers2.s2util.core.cache.SimpleCacheAdapter;
import io.github.devers2.s2util.log.S2LogManager;
import io.github.devers2.s2util.log.S2Logger;

/**
 * Central cache management class for the S2Util library (Optimized for Java 17+).
 * <p>
 * This class serves as a high-performance registry for expensive objects such as regex patterns,
 * {@link java.lang.invoke.MethodHandle}s, and reflection metadata. It uses <b>Caffeine Cache</b>
 * when available, or falls back to a lightweight ConcurrentHashMap-based cache to ensure
 * scalability and stability in high-concurrency environments.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * S2Util 라이브러리 내부에서 사용하는 핵심 캐시 관리 클래스입니다 (Java 17+ 최적화).
 * <p>
 * 정규식 패턴(Pattern), MethodHandle, 리플렉션 메타데이터 등 생성 비용이 큰 객체들을 메모리에 캐싱하여 재사용합니다.
 * Caffeine이 클래스패스에 있으면 고성능 캐싱을 제공하고, 없으면 경량 캐시로 대체됩니다.
 * </p>
 *
 * <h3>Design Philosophy and Infrastructure (설계 철학 및 기반 기술)</h3>
 * <ul>
 * <li><b>Adaptive Caching:</b> Automatically selects Caffeine Cache (W-TinyLFU algorithm) when available,
 * or uses a lightweight ConcurrentHashMap-based cache for minimal dependencies.</li>
 * <li><b>Memory and Thread Safety:</b> Thread-safe by design using {@link java.util.concurrent.ConcurrentHashMap}
 * and optimized cache implementations.</li>
 * <li><b>MethodHandle Optimization:</b> Combines Java 17's {@link java.lang.invoke.MethodHandle} with
 * caching for near-native performance for dynamic operations.</li>
 * </ul>
 *
 * <h3>System Properties for Configuration (시스템 설정 프로퍼티)</h3>
 * <ul>
 * <li><b>{@code s2.cache.stats.enabled}</b> (boolean, default: {@code false}):
 * Enables cache performance statistics collection.</li>
 * <li><b>{@code s2.cache.listener.enabled}</b> (boolean, default: {@code false}):
 * Enables removal listeners for logging eviction events (Caffeine only).</li>
 * </ul>
 *
 * @author devers2
 * @version 1.5
 * @since 1.0
 * @see java.lang.invoke.MethodHandle
 */
public class S2Cache {

    private static final S2Logger logger = S2LogManager.getLogger(S2Cache.class);

    /**
     * Whether to enable cache statistics collection.
     * <p>
     * Configured via system property {@code s2.cache.stats.enabled}.
     * When enabled, metrics such as hit rate and eviction count are recorded,
     * which can be accessed via {@link com.github.benmanes.caffeine.cache.Cache#stats()}.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 캐시 성능 통계 수집 활성화 여부입니다.
     * <p>
     * 시스템 프로퍼티 {@code s2.cache.stats.enabled} 값을 통해 설정하며, 활성화 시 캐시 적중률(Hit Rate),
     * 배출 횟수(Eviction Count) 등의 지표를 기록하여 {@link com.github.benmanes.caffeine.cache.Cache#stats()}를
     * 통해 확인할 수 있게 합니다.
     * </p>
     */
    private static final boolean STATS_ENABLED = Boolean.getBoolean("s2.cache.stats.enabled");

    /**
     * Whether to enable cache removal listeners.
     * <p>
     * Configured via system property {@code s2.cache.listener.enabled}.
     * When enabled, removal events (Eviction, Replacement, etc.) are logged
     * for diagnostic purposes.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 캐시 이벤트 리스너(제거 알림) 활성화 여부입니다.
     * <p>
     * 시스템 프로퍼티 {@code s2.cache.listener.enabled} 값을 통해 설정하며, 데이터가 캐시에서
     * 제거될 때(Eviction, Replacement 등) 원인과 함께 로그를 기록하여 진단 정보를 제공합니다.
     * </p>
     */
    private static final boolean LISTENER_ENABLED = Boolean.getBoolean("s2.cache.listener.enabled");

    /**
     * Map for converting Wrapper classes to Primitive classes.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * Wrapper 클래스에서 Primitive 클래스로의 변환 맵입니다.
     */
    public static final Map<Class<?>, Class<?>> WRAPPER_TO_PRIMITIVE_MAP = new ConcurrentHashMap<>();

    /**
     * Map for converting Primitive classes to Wrapper classes.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * Primitive 클래스에서 Wrapper 클래스로의 변환 맵입니다.
     */
    public static final Map<Class<?>, Class<?>> PRIMITIVE_TO_WRAPPER_MAP = new ConcurrentHashMap<>();

    static {
        var w2p = Map.of(
                Integer.class, int.class,
                Long.class, long.class,
                Double.class, double.class,
                Float.class, float.class,
                Boolean.class, boolean.class,
                Byte.class, byte.class,
                Short.class, short.class,
                Character.class, char.class);

        WRAPPER_TO_PRIMITIVE_MAP.putAll(w2p);
        w2p.forEach((k, v) -> PRIMITIVE_TO_WRAPPER_MAP.put(v, k));
    }

    /**
     * Caffeine 사용 가능 여부를 캐싱하는 변수.
     * <p>
     * 클래스 로더를 통해 Caffeine 클래스 존재 여부를 확인하여 설정됩니다.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * Caffeine이 클래스패스에 존재하는지 여부를 저장합니다.
     */
    private static final boolean CAFFEINE_AVAILABLE = isCaffeineAvailable();

    /**
     * Meta-registry storing dynamically created cache adapter instances, keyed by
     * {@code (cacheName, keyType, valueType)} and paired with the {@code maxSize}/{@code expiryMs}
     * that instance was created with (see {@link DynamicCacheEntry}).
     * <p>
     * Each cache uses either Caffeine (W-TinyLFU) or lightweight ConcurrentHashMap implementation
     * depending on availability.
     * </p>
     * <p>
     * <b>Caution:</b> entries in this registry itself are never evicted (only the entries
     * *inside* each individual cache adapter are); it is instead hard-capped at
     * {@link #MAX_DYNAMIC_CACHES}. Callers must use a fixed, bounded set of cache names —
     * never a dynamically generated one (e.g. per request/tenant ID).
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 동적으로 생성된 캐시 어댑터 인스턴스들을 {@code (cacheName, keyType, valueType)}로 식별하여
     * 저장하는 메타 저장소이며, 생성 시점의 {@code maxSize}/{@code expiryMs}도 함께 보관합니다
     * ({@link DynamicCacheEntry} 참고).
     * <p>
     * Caffeine 사용 가능 여부에 따라 적절한 캐시 구현체를 사용합니다.
     * </p>
     * <p>
     * <b>상한:</b> 이 레지스트리 자체의 항목은 개별 캐시처럼 오래된 순으로 축출되지 않으므로,
     * {@link #MAX_DYNAMIC_CACHES}개로 물리적 상한을 둡니다. {@link #resolve}에 전달된
     * {@code (cacheName, keyType, valueType)} 조합마다 항목이 하나씩 생기므로, cacheName은 반드시
     * 고정된 유한 개의 상수만 사용해야 합니다. 상한을 넘어서는 새 조합은 캐싱 없이(매 호출마다 재계산)
     * 동작하도록 우아하게 저하되며, 예외를 던지거나 기존 캐시를 밀어내지 않습니다.
     * </p>
     */
    private static final Map<CacheKey, DynamicCacheEntry> DYNAMIC_CACHES = new ConcurrentHashMap<>();

    /**
     * Hard cap on the number of distinct dynamic cache instances (see {@link #DYNAMIC_CACHES}).
     * Internal usage only ever needs 2 (fields, resource bundles); the generous default headroom
     * is purely a guardrail against external misuse (e.g. a dynamically generated cacheName).
     * Configurable via {@code s2.cache.dynamic.max_caches}. | 동적 캐시 인스턴스 최대 개수(하드 상한).
     * 내부 사용은 2개(필드, 리소스 번들)면 충분하고, 넉넉한 기본값은 순수히 외부 오용(동적으로 생성된
     * cacheName 등) 방어용이다. {@code s2.cache.dynamic.max_caches}로 조정 가능.
     */
    private static final int MAX_DYNAMIC_CACHES = Integer.getInteger("s2.cache.dynamic.max_caches", 500);

    /** Ensures the capacity-limit warning below is logged only once, not on every overflowing call. | 아래 상한 초과 경고를 매 호출이 아닌 최초 1회만 로깅하도록 보장 */
    private static final AtomicBoolean DYNAMIC_CACHE_LIMIT_WARNED = new AtomicBoolean(false);

    private static final String RESOURCE_BUNDLE_CACHE_NAME = "s2.cache.resource_bundle";

    /**
     * Per-class cache of the proxy-stripped real class. {@link ClassValue} is the JDK's lock-free per-class
     * store and does not prevent unloading of the class (and its class loader).
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 클래스별로 프록시를 걷어낸 실제 클래스를 저장합니다. {@link ClassValue}는 JDK 의 락 없는 클래스별 저장소이며
     * 클래스(와 그 클래스로더)의 언로드를 막지 않습니다.
     */
    private static final ClassValue<Class<?>> REAL_CLASS = new ClassValue<>() {
        @Override
        protected Class<?> computeValue(Class<?> type) {
            String name = type.getName();
            if (name.contains("$$") || name.contains("CGLIB") || name.contains("HibernateProxy")) {
                Class<?> superclass = type.getSuperclass();
                return superclass != null ? superclass : type;
            }
            return type;
        }
    };

    /**
     * Per-class cache of declared fields made accessible where the module allows it (others are left as is). Kept in a {@link ClassValue} so redeployed or
     * reloaded classes are not retained by this static cache.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 클래스별로 접근 가능하게 설정한 선언 필드를 저장합니다. {@link ClassValue}에 두어 재배포·재로딩된 클래스를
     * 이 정적 캐시가 붙잡지 않게 합니다.
     */
    private static final ClassValue<Field[]> DECLARED_FIELDS = new ClassValue<>() {
        @Override
        protected Field[] computeValue(Class<?> type) {
            Field[] fieldArray = type.getDeclaredFields();

            // 모든 필드에 대해 접근 권한 부여를 시도함 — 열리지 않은 모듈(JDK 클래스 등)의 필드는 예외 없이 그대로 둔다
            for (Field field : fieldArray) {
                field.trySetAccessible();
            }
            return fieldArray;
        }
    };

    private S2Cache() {
        // Prevent instantiation
    }

    /**
     * Caffeine 클래스가 클래스패스에 존재하는지 확인합니다.
     * <p>
     * 클래스 로더를 통해 Caffeine 클래스를 로드하여 존재 여부를 판단합니다.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * Caffeine이 사용 가능한지 확인합니다.
     *
     * @return Caffeine 사용 가능 여부
     */
    private static boolean isCaffeineAvailable() {
        boolean available;
        try {
            Class.forName("com.github.benmanes.caffeine.cache.Caffeine");
            available = true;
        } catch (ClassNotFoundException e) {
            available = false;
        }
        // 클래스 로딩 시점에 한 번만 로깅함 (isCaffeineEnabled()는 순수 getter로 유지하기 위함) | Logged once at class-init, so isCaffeineEnabled() stays a side-effect-free getter
        logCacheBackend(available);
        return available;
    }

    /**
     * Logs which cache backend is active. Called exactly once during static initialization.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 현재 사용 중인 캐시 백엔드를 로깅합니다. 정적 초기화 시점에 단 한 번만 호출됩니다.
     *
     * @param caffeineAvailable Whether Caffeine is on the classpath | Caffeine 사용 가능 여부
     */
    private static void logCacheBackend(boolean caffeineAvailable) {
        if (caffeineAvailable) {
            if (S2Util.isKorean()) {
                logger.info("Caffeine 캐시 사용 중 (고성능)");
            } else {
                logger.info("Using Caffeine Cache (High Performance)");
            }
        } else {
            if (S2Util.isKorean()) {
                logger.info("경량 캐시 사용 중 (ConcurrentHashMap)");
            } else {
                logger.info("Using Lightweight Cache (ConcurrentHashMap)");
            }
        }
    }

    /**
     * Creates a cache adapter instance based on Caffeine availability.
     * <p>
     * If Caffeine is available, creates a CaffeineCacheAdapter with advanced features.
     * Otherwise, creates a SimpleCacheAdapter with basic caching functionality.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * Caffeine 사용 가능 여부에 따라 적절한 캐시 어댑터를 생성합니다.
     * <p>
     * Caffeine이 있으면 고성능 어댑터를, 없으면 경량 어댑터를 생성합니다.
     * </p>
     *
     * @param <K>       캐시 키의 타입
     * @param <V>       캐시 값의 타입
     * @param maxSize   최대 캐시 크기
     * @param expiryMs  만료 시간 (밀리초, 0이면 만료 없음)
     * @param cacheName 캐시 이름 (로깅용)
     * @return 생성된 캐시 어댑터
     */
    private static <K, V> CacheAdapter<K, V> createCacheAdapter(int maxSize, long expiryMs, String cacheName) {
        if (CAFFEINE_AVAILABLE) {
            try {
                // Removal Listener 설정
                com.github.benmanes.caffeine.cache.RemovalListener<K, V> removalListener = LISTENER_ENABLED
                        ? (key, value, cause) -> {
                            if (logger.isDebugEnabled()) {
                                logRemovalEvent(cacheName, key, cause);
                            }
                        }
                        : null;

                // Caffeine 어댑터 생성 (유지보수는 Caffeine 기본 실행기 사용 — 공용 실행기는 외부에서 종료될 수 있어 쓰지 않음)
                var caffeineCache = CaffeineCacheAdapter.<K, V>createCache(
                        maxSize, expiryMs, STATS_ENABLED, removalListener);
                var adapter = new CaffeineCacheAdapter<K, V>(caffeineCache);

                if (logger.isDebugEnabled()) {
                    logger.debug("[S2Cache] Caffeine adapter created for cache: {}", cacheName);
                }

                return adapter;
            } catch (Throwable t) {
                // Caffeine 생성 실패 또는 LinkageError(버전 불일치 등)를 포함한 모든 오류에 대해 경량 캐시로 안전하게 폴백
                logger.warn("[S2Cache] Failed to initialize Caffeine adapter (fallback to simple cache): {}",
                        t.toString());
            }
        }

        // 경량 캐시 어댑터 생성
        if (logger.isDebugEnabled()) {
            logger.debug("[S2Cache] Simple cache adapter created for cache: {} (Caffeine not available)", cacheName);
        }
        // 만료 시간도 넘긴다 — 이전에는 경량 캐시가 expiryMs 를 무시해 Caffeine 이 없으면 값이 만료되지 않았다
        return new SimpleCacheAdapter<>(maxSize, expiryMs, STATS_ENABLED);
    }

    /**
     * Pass-through adapter used once {@link #MAX_DYNAMIC_CACHES} is reached: stores nothing and
     * simply invokes the loader on every call, so overflowing cache names still work correctly,
     * just without caching. | {@link #MAX_DYNAMIC_CACHES} 도달 시 사용되는 통과형 어댑터. 아무것도
     * 저장하지 않고 매 호출마다 loader를 실행하므로, 상한을 넘는 캐시 이름도 캐싱만 없을 뿐 정상 동작한다.
     */
    private static final class NoOpCacheAdapter<K, V> implements CacheAdapter<K, V> {
        @Override
        public V get(K key, Function<K, V> loader) {
            return loader.apply(key);
        }

        @Override
        public String getStats() {
            return "Disabled (DYNAMIC_CACHES capacity limit of " + MAX_DYNAMIC_CACHES + " reached)";
        }

        @Override
        public void clear() {
            // No state to clear.
        }

        @Override
        public void invalidate(K key) {
            // No state to clear.
        }

        @Override
        public long estimatedSize() {
            return 0;
        }
    }

    /**
     * Value type stored in {@link #DYNAMIC_CACHES}: the adapter plus the {@code maxSize}/
     * {@code expiryMs} it was created with, so later {@link #resolve} calls for the same
     * {@link CacheKey} can cheaply detect a config mismatch (two comparisons, no allocation).
     * {@code mismatchWarned} gates that warning to once per entry regardless of how many
     * mismatching calls follow.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * {@link #DYNAMIC_CACHES}에 저장되는 값 타입입니다: 어댑터와 함께 생성 당시의
     * {@code maxSize}/{@code expiryMs}를 보관하여, 이후 같은 {@link CacheKey}로 들어오는
     * {@link #resolve} 호출에서 설정 불일치를 값 비교 두 번만으로(할당 없이) 저렴하게 감지합니다.
     * {@code mismatchWarned}는 이후 몇 번을 더 불일치해도 경고를 항목당 한 번만 남기도록 막습니다.
     */
    private static final class DynamicCacheEntry {
        final CacheAdapter<?, ?> adapter;
        final int maxSize;
        final long expiryMs;
        final AtomicBoolean mismatchWarned = new AtomicBoolean(false);

        DynamicCacheEntry(CacheAdapter<?, ?> adapter, int maxSize, long expiryMs) {
            this.adapter = adapter;
            this.maxSize = maxSize;
            this.expiryMs = expiryMs;
        }
    }

    /**
     * Logs a cache removal event.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 캐시 제거 이벤트를 로깅합니다.
     *
     * @param cacheName Name of the cache | 캐시 이름
     * @param key       Removed key | 제거된 키
     * @param cause     Reason for removal | 제거 사유
     */
    private static void logRemovalEvent(String cacheName, Object key, Object cause) {
        if (S2Util.isKorean()) {
            logger.debug("캐시 항목 제거됨. 이름: {}, 키: {}, 사유: {}", cacheName, key, cause);
        } else {
            logger.debug("Cache entry removed. name: {}, key: {}, cause: {}", cacheName, key, cause);
        }
    }

    /**
     * Returns whether Caffeine Cache is currently being used.
     * <p>
     * Returns true if high-performance caching via Caffeine is enabled,
     * or false if lightweight caching via ConcurrentHashMap is being used.
     * Side-effect-free: the backend choice is logged once at class-init
     * time ({@link #logCacheBackend}), not on every call.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * Caffeine 캐시 사용 여부를 반환합니다.
     * <p>
     * true이면 Caffeine 기반 고성능 캐싱을, false이면 ConcurrentHashMap 기반 경량 캐싱을 사용 중임을 의미합니다.
     * 부작용이 없는 순수 조회 메서드이며, 백엔드 선택 로그는 매 호출이 아닌 클래스 초기화 시점에 한 번만
     * 남습니다({@link #logCacheBackend}).
     * </p>
     *
     * @return True if Caffeine is enabled | Caffeine 사용 가능 여부
     */
    public static boolean isCaffeineEnabled() {
        return CAFFEINE_AVAILABLE;
    }

    /**
     * A unique key record for identifying cache instances.
     * <p>
     * By including type information for both keys and values, it isolates caches
     * with the same name but different types, preventing {@link ClassCastException}.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 캐시 인스턴스를 식별하기 위한 고유 키 레코드입니다.
     * <p>
     * 이름뿐만 아니라 키와 값의 타입 정보를 포함함으로써, 동일한 이름을 사용하더라도
     * 타입이 다를 경우 서로 다른 캐시로 격리하여 {@link ClassCastException}을 방지합니다.
     * </p>
     *
     * @param name      Unique name of the cache | 캐시 식별 이름
     * @param keyType   Class type of the cache key | 캐시 키의 클래스 타입
     * @param valueType Class type of the cache value | 캐시 값의 클래스 타입
     */
    private record CacheKey(String name, Class<?> keyType, Class<?> valueType) {
    }

    /**
     * Retrieves a value from the cache or loads it using the provided loader if not present.
     * <p>
     * This method provides a default expiration of 0 (no expiration).
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 캐시에서 값을 조회하거나, 없을 경우 생성 로직을 실행하여 결과를 캐싱하고 반환합니다.
     * <p>
     * 별도의 만료 시간 설정 없이 영구 보관(메모리 부족 전까지)하는 기본 처리 방식입니다.
     * </p>
     *
     * @param <K>       The type of the cache key | 캐시 키의 타입
     * @param <V>       The type of the cache value | 캐시 값의 타입
     * @param cacheName Unique name of the cache instance. Must be a fixed, bounded constant
     *                  (never dynamically generated, e.g. per request/tenant ID) — see
     *                  {@link #DYNAMIC_CACHES} | 캐시 인스턴스의 고유 이름. 반드시 고정된 상수를 사용해야
     *                  하며(요청/테넌트 ID처럼 동적으로 생성하면 안 됨) {@link #DYNAMIC_CACHES} 참고
     * @param key       The key to look up | 조회할 키
     * @param keyType   Class of the key (used for registry isolation) | 키 클래스 (메타 저장소 격리용)
     * @param valueType Class of the value (used for registry isolation) | 값 클래스 (메타 저장소 격리용)
     * @param maxSize   Maximum size if a new cache instance needs to be created | 새 캐시 인스턴스 생성 시 최대 크기
     * @param loader    Function to generate the value if not in cache. Should return
     *                  {@code Optional.empty()}, never a raw {@code null} — a raw null is
     *                  defensively substituted with {@code Optional.empty()}, but only after
     *                  paying for an extra wrapper allocation on the Caffeine-backed path (see
     *                  {@link #resolve}'s implementation) | 캐시에 없을 경우 값을 생성할 함수. 반드시
     *                  {@code Optional.empty()}를 반환해야 하며, raw {@code null}은 안 됨 — raw null이
     *                  와도 {@code Optional.empty()}로 방어적으로 치환되지만, 그 경우 Caffeine 백엔드에서만
     *                  래퍼 할당 비용이 추가로 든다({@link #resolve} 구현 참고)
     * @return An Optional containing the value, or empty if generation fails | 값을 포함한 Optional, 생성 실패 시 빈 Optional
     */
    public static <K, V> Optional<V> resolve(String cacheName, K key, Class<K> keyType, Class<V> valueType, int maxSize,
            Function<K, Optional<V>> loader) {
        return resolve(cacheName, key, keyType, valueType, maxSize, 0, loader);
    }

    /**
     * Retrieves a value from the cache or loads it using the provided loader if not present.
     * <p>
     * This method combines cache instance management (Get-or-Create) and value retrieval
     * into a single atomic operation point.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 캐시에서 값을 조회하거나, 없을 경우 생성 로직을 실행하여 캐싱 후 반환합니다.
     * <p>
     * 캐시 인스턴스의 생성 관리와 값 조회를 하나의 진입점으로 통합한 핵심 메서드입니다.
     * </p>
     *
     * @param <K>       The type of the cache key | 캐시 키의 타입
     * @param <V>       The type of the cache value | 캐시 값의 타입
     * @param cacheName Unique name of the cache instance. Must be a fixed, bounded constant
     *                  (never dynamically generated, e.g. per request/tenant ID) — see
     *                  {@link #DYNAMIC_CACHES} | 캐시 인스턴스의 고유 이름. 반드시 고정된 상수를 사용해야
     *                  하며(요청/테넌트 ID처럼 동적으로 생성하면 안 됨) {@link #DYNAMIC_CACHES} 참고
     * @param key       The key to look up | 조회할 키
     * @param keyType   Class of the key (used for registry isolation) | 키 클래스 (메타 저장소 격리용)
     * @param valueType Class of the value (used for registry isolation) | 값 클래스 (메타 저장소 격리용)
     * @param maxSize   Maximum size if a new cache instance needs to be created | 새 캐시 인스턴스 생성 시 최대 크기
     * @param expiryMs  Expiration time in milliseconds (0 for no expiration) | 만료 시간 (ms, 0은 만료 없음)
     * @param loader    Function to generate the value if not in cache. Should return
     *                  {@code Optional.empty()}, never a raw {@code null} — a raw null is
     *                  defensively substituted with {@code Optional.empty()}, but only after
     *                  paying for an extra wrapper allocation on the Caffeine-backed path (see
     *                  {@link #resolve}'s implementation) | 캐시에 없을 경우 값을 생성할 함수. 반드시
     *                  {@code Optional.empty()}를 반환해야 하며, raw {@code null}은 안 됨 — raw null이
     *                  와도 {@code Optional.empty()}로 방어적으로 치환되지만, 그 경우 Caffeine 백엔드에서만
     *                  래퍼 할당 비용이 추가로 든다({@link #resolve} 구현 참고)
     * @return An Optional containing the value, or empty if generation fails | 값을 포함한 Optional, 생성 실패 시 빈 Optional
     */
    public static <K, V> Optional<V> resolve(String cacheName, K key, Class<K> keyType, Class<V> valueType, int maxSize,
            long expiryMs, Function<K, Optional<V>> loader) {
        if (key == null) {
            return Optional.empty();
        }

        // 1. 레코드 기반 고유 식별자 생성함
        CacheKey cacheKey = new CacheKey(cacheName, keyType, valueType);

        // 2. 해당 식별자에 맞는 캐시 어댑터를 가져오거나 생성함 (상한 초과 시 캐싱 없이 매번 재계산하도록 저하됨)
        // 주의: size() 체크와 삽입 사이에 원자성이 없어 완벽한 상한은 아님 — 서로 다른 새 캐시 이름이 상한
        // 근처에서 동시에 등록되면 동시성 수준만큼 살짝 초과될 수 있음(내부 사용은 2개뿐이라 사실상 무해함) |
        // Caution: not a perfectly atomic cap — the size() check and insertion aren't a single atomic
        // step, so concurrent first-time registrations of different cache names right at the boundary
        // can overshoot by roughly the concurrency level (harmless in practice since internal usage is
        // only 2 names).
        DynamicCacheEntry entry = DYNAMIC_CACHES.computeIfAbsent(cacheKey, ck -> {
            if (DYNAMIC_CACHES.size() >= MAX_DYNAMIC_CACHES) {
                if (DYNAMIC_CACHE_LIMIT_WARNED.compareAndSet(false, true)) {
                    if (S2Util.isKorean()) {
                        logger.warn(
                                "[S2Cache] 동적 캐시 레지스트리 상한({}개)에 도달했습니다. cacheName을 고정 상수로 사용 중인지 확인하세요. "
                                        + "상한을 넘는 신규 캐시 이름은 캐싱 없이 매번 재계산됩니다.",
                                MAX_DYNAMIC_CACHES);
                    } else {
                        logger.warn(
                                "[S2Cache] Dynamic cache registry hit its cap ({}). Check that cacheName is a fixed constant. "
                                        + "Names beyond the cap will bypass caching and recompute on every call.",
                                MAX_DYNAMIC_CACHES);
                    }
                }
                return new DynamicCacheEntry(new NoOpCacheAdapter<>(), maxSize, expiryMs);
            }
            return new DynamicCacheEntry(createCacheAdapter(maxSize, expiryMs, ck.name()), maxSize, expiryMs);
        });

        // 2-1. 설정 불일치 감지: 값 비교 두 번뿐이라 핫패스 비용은 사실상 0 (같은 캐시 이름을 다른
        // maxSize/expiryMs로 재요청하면 최초 생성 시 설정이 그대로 유지되고 이후 값은 무시되므로,
        // 항목당 1회만 경고해 원인 파악을 돕는다) | Config-mismatch guard: just two comparisons, so the
        // hot-path cost is effectively zero (re-requesting the same cache name with a different
        // maxSize/expiryMs keeps the settings from the first creation and silently drops the rest,
        // so this warns once per entry to aid diagnosis)
        if ((entry.maxSize != maxSize || entry.expiryMs != expiryMs)
                && entry.mismatchWarned.compareAndSet(false, true)) {
            if (S2Util.isKorean()) {
                logger.warn(
                        "[S2Cache] 캐시 '{}'가 이미 다른 설정(maxSize={}, expiryMs={})으로 생성되어 있어, "
                                + "이번 요청의 설정(maxSize={}, expiryMs={})은 무시됩니다.",
                        cacheName, entry.maxSize, entry.expiryMs, maxSize, expiryMs);
            } else {
                logger.warn(
                        "[S2Cache] Cache '{}' was already created with different settings (maxSize={}, expiryMs={}); "
                                + "this call's settings (maxSize={}, expiryMs={}) are ignored.",
                        cacheName, entry.maxSize, entry.expiryMs, maxSize, expiryMs);
            }
        }

        @SuppressWarnings("unchecked")
        CacheAdapter<K, Optional<V>> cache = (CacheAdapter<K, Optional<V>>) entry.adapter;

        // 3. 입력 데이터 타입 검증함 (O(1))
        if (!keyType.isInstance(key)) {
            throw new IllegalArgumentException(
                    String.format(
                            "[S2Cache] Type mismatch: cache '%s' requires a key of type %s but got %s",
                            cacheName, keyType.getSimpleName(), key.getClass().getSimpleName()));
        }

        // 4. 로딩 수행
        // Caffeine 백엔드는 loader가 raw null을 반환하면 캐싱을 건너뛰고 매번 재계산하므로(SimpleCacheAdapter는
        // NULL_HOLDER로 이미 안전하게 처리함), Caffeine 경로에서만 null -> Optional.empty() 방어 래퍼를 씌운다.
        // 삼항 연산자의 두 분기는 서로 다른 람다 콜사이트라 실행되지 않는 쪽은 할당되지 않으므로, 정상적으로
        // Optional을 반환하는 loader(내부 loader 전부 포함)의 핫패스 비용은 instanceof 검사 한 번뿐이다. |
        // The Caffeine backend skips caching (and recomputes every time) when loader returns raw null
        // (SimpleCacheAdapter already handles it safely via NULL_HOLDER), so the null -> Optional.empty()
        // guard is only applied on the Caffeine path. Each ternary branch is a distinct lambda call
        // site, so the unused one is never allocated — well-behaved loaders (all internal ones included)
        // pay only a single instanceof check on the hot path.
        Function<K, Optional<V>> safeLoader = (cache instanceof CaffeineCacheAdapter)
                ? k -> {
                    Optional<V> result = loader.apply(k);
                    return result != null ? result : Optional.empty();
                }
                : loader;
        Optional<V> value = cache.get(key, Objects.requireNonNull(safeLoader));

        // 5. 반환 값 타입 검증 및 Null Safety
        if (value == null) {
            // S2OptimisticCache가 Null Holder를 반환했거나, 로더가 null을 반환한 경우
            // Optional 타입이므로 null 대신 empty를 반환하는 것이 안전함.
            return Optional.empty();
        }

        // 값 타입 검사는 로그 수준과 무관하게 항상 한다(isInstance 한 번) — 이전에는 DEBUG 일 때만 해서 동작이 로그 설정에 따라 달랐다
        if (value.isPresent() && !valueType.isInstance(value.get())) {
            DYNAMIC_CACHES.remove(cacheKey);
            throw new IllegalStateException("[S2Cache] Corrupted cache '" + cacheName + "': expected a value of type "
                    + valueType.getSimpleName() + " but got " + value.get().getClass().getSimpleName());
        }

        return value;
    }

    /**
     * Drops every cached value of the dynamic caches named {@code cacheName} (all key and value types). The next
     * {@link #resolve} call loads again and creates the cache with the settings it passes.
     * <p>
     * Use it when the source of cached values changed and waiting for expiry is not acceptable (an operator edited a
     * setting), and when an application context stops: on a hot restart (Spring Boot DevTools, redeploy in the same
     * JVM) the values were made by the old class loader, and a cache whose value type is a JDK class such as
     * {@code List} would hand them to the new code, causing {@code ClassCastException}.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 이름이 {@code cacheName} 인 동적 캐시(키·값 타입 무관)의 값을 모두 버립니다. 다음 {@link #resolve} 호출이 다시 읽어 오고, 그때 넘긴 설정으로
     * 캐시를 새로 만듭니다.
     * <p>
     * 캐시한 값의 원본이 바뀌어 만료를 기다릴 수 없을 때(운영자가 설정값을 고침)와 애플리케이션 컨텍스트가 멈출 때 씁니다. 같은 JVM 안에서 다시 시작하면
     * (Spring Boot DevTools, 재배포) 값은 이전 클래스 로더가 만든 것이라, 값 타입이 {@code List} 같은 JDK 클래스인 캐시는 그 값을 새 코드에 넘겨
     * {@code ClassCastException} 이 납니다.
     * </p>
     *
     * @param cacheName Cache name given to {@link #resolve} | {@link #resolve} 에 넘긴 캐시 이름
     * @return Number of caches dropped | 버린 캐시 수
     */
    public static int invalidate(String cacheName) {
        return invalidateCaches(cacheName);
    }

    /**
     * Drops the cached value of one key in the dynamic caches named {@code cacheName} whose key type accepts it.
     * The next {@link #resolve} call for that key loads again; other keys stay cached.
     * <p>
     * Use it when one entry's source changed (one user's setting) — {@link #invalidate(String)} would make every
     * key load again at once.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 이름이 {@code cacheName} 인 동적 캐시 중 키 타입이 맞는 것에서 키 하나의 값만 버립니다. 그 키의 다음 {@link #resolve} 호출이 다시 읽고,
     * 다른 키는 그대로 캐시에 남습니다.
     * <p>
     * 값 하나의 원본이 바뀌었을 때(사용자 한 명의 설정) 씁니다 — {@link #invalidate(String)} 은 모든 키를 한꺼번에 다시 읽게 합니다.
     * </p>
     *
     * @param cacheName Cache name given to {@link #resolve} | {@link #resolve} 에 넘긴 캐시 이름
     * @param key       Key given to {@link #resolve} | {@link #resolve} 에 넘긴 키
     * @return Number of caches the key was dropped from | 키를 지운 캐시 수
     */
    @SuppressWarnings("unchecked")
    public static int invalidate(String cacheName, Object key) {
        if (cacheName == null || key == null) {
            return 0;
        }
        int touched = 0;
        for (Map.Entry<CacheKey, DynamicCacheEntry> e : DYNAMIC_CACHES.entrySet()) {
            CacheKey cacheKey = e.getKey();
            if (cacheName.equals(cacheKey.name()) && toWrapper(cacheKey.keyType()).isInstance(key)) {
                ((CacheAdapter<Object, ?>) e.getValue().adapter).invalidate(key);
                touched++;
            }
        }
        return touched;
    }

    private static Class<?> toWrapper(Class<?> type) {
        return type.isPrimitive() ? PRIMITIVE_TO_WRAPPER_MAP.getOrDefault(type, type) : type;
    }

    private static int invalidateCaches(String cacheName) {
        if (cacheName == null) {
            return 0;
        }
        int[] removed = { 0 };
        DYNAMIC_CACHES.keySet().removeIf(key -> {
            boolean match = cacheName.equals(key.name());
            if (match) {
                removed[0]++;
            }
            return match;
        });
        return removed[0];
    }

    /**
     * Returns a consolidated string representation of all active cache statistics.
     * <p>
     * Requires {@code s2.cache.stats.enabled=true} to provide meaningful metrics.
     * Useful for health monitoring and performance tuning.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 활성화된 모든 동적 캐시의 현재 통계 정보를 문자열로 반환합니다.
     * <p>
     * 시스템 프로퍼티 {@code s2.cache.stats.enabled}가 true인 경우에만 유의미한 지표가 출력됩니다.
     * 자가 진단 및 튜닝 시 활용 가능합니다.
     * </p>
     *
     * @return A multi-line summary of cache hit rates, eviction counts, etc.
     */
    public static String getCacheStats() {
        if (!STATS_ENABLED) {
            return "Cache statistics are disabled. (Set -Ds2.cache.stats.enabled=true)";
        }

        StringBuilder sb = new StringBuilder("\n--- S2Cache Global Statistics ---\n");

        sb.append(
                """
                        [S2Cache Statistics]
                        - MethodCache: %s
                        - PatternCache: %s
                        """.formatted(
                        MethodHandleResolver.getStats(),
                        PatternResolver.CACHE.getStats()));

        DYNAMIC_CACHES.forEach((ck, entry) -> {
            sb.append(
                    String.format(
                            "[%s <%s>] %s%n",
                            ck.name(),
                            ck.valueType().getSimpleName(),
                            entry.adapter.getStats()));
        });
        return sb.toString();
    }

    /**
     * Resolves the actual class type from an object instance, stripping away proxies.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 객체 인스턴스로부터 프록시가 제거된 실제 클래스 타입을 추출합니다.
     *
     * @param object The target object instance | 대상 객체 인스턴스
     * @return The underlying target class, or null if object is null | 실제 대상 클래스 (객체가 null이면 null)
     */
    public static Class<?> getRealClass(Object object) {
        if (object == null)
            return null;
        return getRealClass(object.getClass());
    }

    /**
     * Resolves the actual class type from a given class, stripping away proxies.
     * <p>
     * Detects and unwraps common proxy patterns: legacy CGLIB/Javassist proxies
     * ({@code Entity$$EnhancerByCGLIB$$...}, {@code Entity_$$_javassist_0}) and modern
     * Hibernate ByteBuddy proxies ({@code Entity$HibernateProxy$...}, no double-dollar).
     * This ensures that reflection and caching lookups target the correct underlying
     * entity and not the temporary proxy wrapper.
     * </p>
     * <p>
     * <b>Why name matching, not {@code instanceof}/type identity:</b> this is a multi-module
     * Gradle build where the root artifact re-compiles the same sources as the submodules
     * (e.g. {@code s2-util} bundles {@code s2-core}'s sources). If both end up on the same
     * classpath, the "same" class can exist as two distinct {@code Class} objects. A
     * classloader-agnostic name check still recognizes both as proxies; a type/identity
     * check (e.g. {@code HibernateProxy.class.isInstance(obj)}) could silently miss one.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 클래스 타입으로부터 프록시가 제거된 실제 클래스 타입을 추출합니다.
     * <p>
     * 구형 CGLIB/Javassist 프록시({@code Entity$$EnhancerByCGLIB$$...}, {@code Entity_$$_javassist_0})와
     * 현재 Hibernate 기본값인 ByteBuddy 프록시({@code Entity$HibernateProxy$...}, 더블 달러 없음)를 모두 탐지하여
     * 해당 프록시의 부모인 실제 엔티티 클래스를 반환합니다. 이를 통해 정확한 메서드 탐색 및 캐싱 키 생성을 보장합니다.
     * </p>
     * <p>
     * <b>{@code instanceof}/타입 동일성이 아닌 이름 매칭을 쓰는 이유:</b> 이 프로젝트는 루트 아티팩트가
     * 서브모듈과 동일한 소스를 다시 컴파일하는 멀티 모듈 구조입니다(예: {@code s2-util}이 {@code s2-core}의
     * 소스를 함께 번들링). 두 아티팩트가 같은 클래스패스(같은 앱 컨텍스트)에 함께 있으면 "같은" 클래스가
     * 서로 다른 {@code Class} 객체 두 개로 존재할 수 있습니다. 클래스로더에 의존하지 않는 이름 기반 검사는
     * 이런 상황에서도 둘 다 프록시로 인식하지만, 타입/식별자 비교({@code HibernateProxy.class.isInstance(obj)} 등)는
     * 한쪽을 조용히 놓칠 수 있습니다.
     * </p>
     *
     * @param clazz The class to inspect | 조사할 클래스
     * @return The underlying target class, or the original class if it's not a proxy | 실제 대상 클래스 (프록시가 아니면 원본 클래스)
     */
    private static Class<?> getRealClass(Class<?> clazz) {
        if (clazz == null) {
            return null;
        }
        return REAL_CLASS.get(clazz);
    }

    /**
     * Retrieves a {@link MethodHandle} for a method or field from the cache based on {@link MethodKey}.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * {@link MethodKey}를 기반으로 캐시에서 메서드 또는 필드에 대한 {@link MethodHandle}을 조회합니다.
     *
     * @param key  Identification key containing target class and member info | 대상 클래스 및 멤버 정보를 포함하는 식별 키
     * @param type Search scope (METHOD, FIELD, or BOTH) | 검색 범위 (METHOD, FIELD, 또는 BOTH)
     * @return An Optional containing the MethodHandle if found, or empty if resolution fails | 발견된 경우 MethodHandle을 포함하는 Optional, 실패 시 빈 Optional
     */
    public static Optional<MethodHandle> getMethodHandle(MethodKey key, LookupType type) {
        return MethodHandleResolver.resolve(key, type);
    }

    /**
     * Retrieves a compiled and cached {@link Pattern} for the given regex string.
     * <p>
     * Compiling regular expressions is expensive; this method ensures that identical regex
     * patterns are reused across the system.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 지정된 정규식 문자열에 대해 컴파일 및 캐싱된 {@link Pattern} 객체를 반환합니다.
     * <p>
     * 정규식 컴파일은 비용이 많이 드는 작업이므로, 동일한 패턴이 시스템 전반에서 재사용되도록 보장합니다.
     * </p>
     *
     * @param regex The regular expression string | 정규식 문자열
     * @return The compiled Pattern object wrapped in an Optional, or empty if regex is invalid | Optional로 감싸진 컴파일된 Pattern 객체, 유효하지 않은 정규식인 경우 빈 Optional
     */
    public static Optional<Pattern> getPattern(String regex) {
        return PatternResolver.resolve(regex);
    }

    /**
     * Retrieves all declared fields for a class, leveraging high-performance caching.
     * <p>
     * Fields are made accessible with {@link java.lang.reflect.Field#trySetAccessible()} where the module allows it;
     * fields of modules that are not open (e.g. JDK classes) are left as is instead of throwing.
     * The returned array is shared by all callers and must not be modified.
     * If {@code clazz} is a proxy (Hibernate/CGLIB), it is resolved to the real entity
     * class via {@link #getRealClass(Class)} first, so callers get the entity's actual
     * fields (not the proxy's synthetic ones) and share one cache entry regardless of
     * which proxy subclass was passed in.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 캐싱을 적용하여 클래스의 모든 선언된 필드(Declared Fields)를 반환합니다.
     * <p>
     * 조회된 필드들은 가능하면 접근 가능하도록 설정되어 있습니다(열리지 않은 모듈의 필드, 예: JDK 클래스는 그대로이며 예외를 내지 않음).
     * 반환 배열은 모든 호출자가 공유하므로 수정하면 안 됩니다.
     * {@code clazz}가 프록시(Hibernate/CGLIB)라면 먼저 {@link #getRealClass(Class)}로 실제 엔티티 클래스를
     * 구해서 사용하므로, 프록시의 합성 필드가 아닌 엔티티의 실제 필드를 얻으며 어떤 프록시 서브클래스가
     * 들어와도 캐시 항목을 공유합니다.
     * </p>
     *
     * @param clazz Target class | 대상 클래스
     * @return An Optional containing the array of fields | 필드 배열을 포함하는 Optional
     */
    public static Optional<Field[]> getFields(Class<?> clazz) {
        if (clazz == null)
            return Optional.empty();

        return Optional.of(DECLARED_FIELDS.get(getRealClass(clazz)));
    }

    /**
     * Retrieves a cached {@link ResourceBundle} for localization.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 다국어 처리를 위한 {@link ResourceBundle}을 조회합니다 (캐싱 적용).
     *
     * @param basename Base path of the resource bundle (e.g., "messages/validation") | 리소스 번들 기본 경로
     * @param locale   Target locale (defaults to {@link Locale#getDefault()} if null) | 대상 로케일 (null인 경우 기본값 사용)
     * @return An Optional containing the ResourceBundle | ResourceBundle을 포함하는 Optional
     */
    public static Optional<ResourceBundle> getResourceBundle(String basename, Locale locale) {
        return ResourceBundleResolver.resolve(basename, locale);
    }

    /**
     * Resolver for {@link java.lang.invoke.MethodHandle}s.
     * <p>
     * Automatically discovers, creates, and caches MethodHandles based on {@link MethodKey}.
     * It follows a prioritized search strategy (public methods first, then declared methods)
     * and implements "Negative Caching" for non-existent members to prevent repetitive,
     * expensive reflection attempts.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * MethodHandle 리졸버입니다.
     * <p>
     * MethodKey로 요청된 메서드 핸들을 자동으로 탐색·생성·캐싱합니다.
     * Public 메서드 → Declared 메서드 순으로 탐색하며, 존재하지 않는 멤버에 대해서도
     * 결과(Optional.empty())를 캐싱하여 무분별한 리플렉션 시도를 방지합니다.
     * </p>
     */
    public static class MethodHandleResolver {

        /**
         * Per-class cache for {@link MethodHandle} objects discovered via reflection.
         * <p>
         * Each class keeps its own map in a {@link ClassValue}, so lookups are lock-free and the cache never
         * retains a class (or its class loader) after it is redeployed or reloaded. Classes whose loader cannot
         * see this library (JDK classes, parent/shared loaders) use the bounded {@code SHARED_CACHE} instead:
         * storing this library's key objects in their {@link ClassValue} would pin this library's class loader
         * from a longer-lived class, while those classes outlive the application anyway. To bound memory when
         * member names come from untrusted input, at most {@code s2.cache.method.max_per_class} (default 512)
         * results are cached per class; further results are resolved on every call.
         * </p>
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 리플렉션을 통해 조회된 {@link MethodHandle} 객체들의 클래스별 캐시입니다.
         * <p>
         * 클래스마다 {@link ClassValue}에 자기 맵을 두므로 락 없이 조회하고, 재배포·재로딩된 클래스(와 그 클래스로더)를
         * 붙잡지 않습니다. 이 라이브러리를 볼 수 없는 로더의 클래스(JDK·상위/공유 로더)는 상한이 있는 {@code SHARED_CACHE}를
         * 씁니다. 그런 클래스의 {@link ClassValue}에 이 라이브러리의 키 객체를 넣으면 더 오래 사는 클래스가 이 라이브러리의
         * 클래스로더를 붙잡게 되고, 반대로 그 클래스들은 어차피 애플리케이션보다 오래 살기 때문입니다. 멤버 이름이 외부 입력에서 올 때의 메모리 증가를 막기 위해 클래스당 최대
         * {@code s2.cache.method.max_per_class}(기본 512)개까지만 캐싱하고, 그 이상은 매번 조회합니다.
         * </p>
         */
        private static final ClassValue<ConcurrentHashMap<ResolveKey, Optional<MethodHandle>>> CACHE = new ClassValue<>() {
            @Override
            protected ConcurrentHashMap<ResolveKey, Optional<MethodHandle>> computeValue(Class<?> type) {
                return seesThisLibrary(type) ? new ConcurrentHashMap<>() : USE_SHARED_CACHE;
            }
        };

        /** 클래스별 캐시 대신 공용 캐시를 쓰라는 표시(비어 있는 JDK 맵이라 어떤 로더도 붙잡지 않음). */
        private static final ConcurrentHashMap<ResolveKey, Optional<MethodHandle>> USE_SHARED_CACHE = new ConcurrentHashMap<>(1);

        /** JDK·상위 로더 클래스용 공용 캐시(상한 있음). */
        private static final CacheAdapter<ResolveKey, Optional<MethodHandle>> SHARED_CACHE = createCacheAdapter(10000, 0,
                "MethodHandleResolver");

        /**
         * Whether the class's loader is this library's loader or a descendant of it (it can see this library).
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 클래스의 로더가 이 라이브러리의 로더이거나 그 자식인지(이 라이브러리를 볼 수 있는지) 확인합니다.
         */
        private static boolean seesThisLibrary(Class<?> type) {
            ClassLoader libraryLoader = S2Cache.class.getClassLoader();
            for (ClassLoader l = type.getClassLoader(); l != null; l = l.getParent()) {
                if (l == libraryLoader) {
                    return true;
                }
            }
            return false;
        }

        private static final int MAX_KEYS_PER_CLASS = Integer.getInteger("s2.cache.method.max_per_class", 512);

        private static final LongAdder HITS = new LongAdder();
        private static final LongAdder MISSES = new LongAdder();

        /**
         * Returns hit/miss statistics of the per-class method handle cache.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 클래스별 메서드 핸들 캐시의 적중·미스 통계를 반환합니다.
         *
         * @return Statistics text | 통계 문자열
         */
        static String getStats() {
            long hits = HITS.sum();
            long misses = MISSES.sum();
            long total = hits + misses;
            return String.format("PerClass(ClassValue)[maxPerClass=%d, hits=%d, misses=%d, hitRate=%.2f%%], Shared: %s",
                    MAX_KEYS_PER_CLASS, hits, misses, total > 0 ? 100.0 * hits / total : 0.0, SHARED_CACHE.getStats());
        }

        private record ResolveKey(MethodKey key, LookupType type) {
        }


        /**
         * Target lookup scope for member discovery.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 멤버 탐색 시 대상이 되는 탐색 범위 타입입니다.
         */
        public enum LookupType {
            /** 메서드만 검색 */
            METHOD,
            /** 필드만 검색 */
            FIELD,
            /** 메서드와 필드 모두 검색 */
            BOTH,
            /**
             * Field write handle for writing a field directly when no setter exists (static and final fields
             * excluded) | 필드 쓰기 핸들 — setter 가 없을 때 필드에 직접 값을 쓴다(static·final 필드 제외)
             */
            FIELD_SETTER
        }

        /** Map GET MethodHandle 키 */
        public static final MethodKey MAP_GET_KEY = new MethodKey(Map.class, "get", Object.class);
        /** Map PUT MethodHandle 키 */
        public static final MethodKey MAP_PUT_KEY = new MethodKey(Map.class, "put", Object.class, Object.class);

        // 하이패스용 메서드 핸들 사전 정의 (자주 사용되는 메서드 선언)
        private static final MethodHandle MAP_GET;
        private static final MethodHandle MAP_PUT;
        private static final MethodHandle MAP_CONTAINS;
        private static final MethodHandle LIST_GET;
        private static final MethodHandle COLLECTION_SIZE;
        private static final MethodHandle OBJECT_TO_STRING;
        private static final MethodHandle OPTIONAL_GET;
        private static final MethodHandle OPTIONAL_IS_PRESENT;

        static {
            try {
                MethodHandles.Lookup lookup = MethodHandles.lookup();

                // 빈번하게 사용되는 표준 메서드들을 정적 초기화 시점에 미리 로드한다.
                MAP_GET = lookup.findVirtual(Map.class, "get", MethodType.methodType(Object.class, Object.class));
                MAP_PUT = lookup.findVirtual(Map.class, "put",
                        MethodType.methodType(Object.class, Object.class, Object.class));
                MAP_CONTAINS = lookup.findVirtual(Map.class, "containsKey",
                        MethodType.methodType(boolean.class, Object.class));
                LIST_GET = lookup.findVirtual(List.class, "get", MethodType.methodType(Object.class, int.class));
                COLLECTION_SIZE = lookup.findVirtual(Collection.class, "size", MethodType.methodType(int.class));
                OBJECT_TO_STRING = lookup.findVirtual(Object.class, "toString", MethodType.methodType(String.class));
                OPTIONAL_GET = lookup.findVirtual(Optional.class, "get", MethodType.methodType(Object.class));
                OPTIONAL_IS_PRESENT = lookup.findVirtual(Optional.class, "isPresent",
                        MethodType.methodType(boolean.class));
            } catch (NoSuchMethodException | IllegalAccessException e) {
                throw new ExceptionInInitializerError("[MethodHandleResolver] Static initialization failed: " + e.getMessage());
            }
        }

        private static final Class<?>[] EMPTY_TYPES = new Class<?>[0];

        /**
         * Immutable key used to uniquely identify a method or field within a specific class.
         * <p>
         * Designed for high-frequency lookup scenarios, leveraging Java 17's {@code record}
         * for built-in immutability and memory efficiency.
         * </p>
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 특정 클래스의 메서드나 필드를 고유하게 식별하기 위한 불변 키 클래스입니다.
         * <p>
         * 빈번한 캐시 조회 성능을 최적화하기 위해 Java 17의 {@code record}를 사용하여 설계되었습니다.
         * </p>
         *
         * @param targetClass The class containing the member | 멤버를 포함하는 클래스
         * @param methodName  Name of the method (use {@code "<init>"} for constructors) | 메서드 이름 (생성자의 경우 {@code "<init>"} 사용)
         * @param fieldName   Optional field name for setter/getter type inference | 세터/게터 타입 추론을 위한 선택적 필드 이름
         * @param paramTypes  Array of parameter types (empty for fields) | 파라미터 타입 배열 (필드의 경우 빈 배열)
         */
        public record MethodKey(Class<?> targetClass, String methodName, String fieldName, Class<?>[] paramTypes) {

            /* 가변인자 최적화 - paramType 3개 까지는 일반 매개변수로 받고 4개 이상은 가변인자로 받는다. */

            /**
             * Constructor without fieldName.
             * <p>
             * <b>CAUTION:</b> Keys created without a fieldName are distinct from those with one.
             * This may bypass field-type based setter inference; use only for explicit method calls.
             * </p>
             *
             * <p>
             * <b>[한국어 설명]</b>
             * </p>
             * fieldName이 없는 공통 생성자입니다.
             * <p>
             * <b>주의:</b> fieldName이 누락된 경우 다른 키로 인식되며, 필드 타입 기반의 Setter 추론 기능이
             * 작동하지 않으므로 명확한 메서드 호출 시에만 사용하십시오.
             * </p>
             *
             * @param targetClass Target class | 대상 클래스
             * @param methodName  Method name (e.g., "getName") | 메서드 이름 (예: "getName")
             */
            public MethodKey(Class<?> targetClass, String methodName) {
                this(targetClass, methodName, null, EMPTY_TYPES);
            }

            /**
             * Constructor without fieldName (for single parameter).
             * <p>
             * <b>CAUTION:</b> Keys created without a fieldName are distinct from those with one.
             * </p>
             *
             * <p>
             * <b>[한국어 설명]</b>
             * </p>
             * fieldName 없이 단일 파라미터 타입을 받는 생성자입니다.
             * <p>
             * <b>주의:</b> fieldName이 누락된 경우, fieldName이 있는 키와 서로 다른 키로 인식됩니다.
             * </p>
             *
             * @param targetClass Target class | 대상 클래스
             * @param methodName  Method name (e.g., "getName", "setName") | 메서드 이름 (예: "getName", "setName")
             * @param paramType   Parameter type | 파라미터 타입
             */
            public MethodKey(Class<?> targetClass, String methodName, Class<?> paramType) {
                this(targetClass, methodName, null, new Class<?>[] { paramType });
            }

            /**
             * Creates a MethodKey with two parameter types.
             *
             * <p>
             * <b>[한국어 설명]</b>
             * </p>
             * fieldName 없이 두 개의 파라미터 타입을 받는 생성자입니다.
             *
             * @param targetClass Target class | 대상 클래스
             * @param methodName  Method name | 메서드 이름
             * @param paramType1  First parameter type | 첫 번째 파라미터 타입
             * @param paramType2  Second parameter type | 두 번째 파라미터 타입
             */
            public MethodKey(Class<?> targetClass, String methodName, Class<?> paramType1, Class<?> paramType2) {
                this(targetClass, methodName, null, new Class<?>[] { paramType1, paramType2 });
            }

            /**
             * 생성자 (fieldName 없이 호출 가능)
             * <p>
             * <b>❗주의:</b> fieldName이 누락된 경우, fieldName이 있는 키와 서로 다른 키로 인식됩니다.
             * Setter 추론(Inference) 기능이 작동하지 않으므로, Map.get/put 등 명확한 메서드 호출 시에만 사용하십시오.
             * </p>
             *
             * @param targetClass 대상 클래스
             * @param methodName  메서드 이름(예: "getName", "setName")
             * @param paramType1  파라미터 타입1
             * @param paramType2  파라미터 타입2
             * @param paramType3  파라미터 타입3
             */
            public MethodKey(Class<?> targetClass, String methodName, Class<?> paramType1, Class<?> paramType2,
                    Class<?> paramType3) {
                this(targetClass, methodName, null, new Class<?>[] { paramType1, paramType2, paramType3 });
            }

            /**
             * 생성자 (fieldName 없이 호출 가능)
             * <p>
             * <b>❗주의:</b> fieldName이 누락된 경우, fieldName이 있는 키와 서로 다른 키로 인식됩니다.
             * Setter 추론(Inference) 기능이 작동하지 않으므로, Map.get/put 등 명확한 메서드 호출 시에만 사용하십시오.
             * </p>
             *
             * @param targetClass 대상 클래스
             * @param methodName  메서드 이름(예: "getName", "setName")
             * @param paramType1  파라미터 타입1
             * @param paramType2  파라미터 타입2
             * @param paramType3  파라미터 타입3
             * @param paramType4  파라미터 타입4
             * @param paramTypes  파라미터 가변 인자(없을 경우 생략)
             */
            public MethodKey(Class<?> targetClass, String methodName, Class<?> paramType1, Class<?> paramType2,
                    Class<?> paramType3, Class<?> paramType4, Class<?>... paramTypes) {
                this(targetClass, methodName, null,
                        combine(paramType1, paramType2, paramType3, paramType4, paramTypes));
            }

            /**
             * 생성자
             *
             * @param targetClass 대상 클래스
             * @param methodName  메서드 이름(예: "getName", "setName")
             * @param fieldName   필드 이름 (Setter 검색 실패 시 필드 타입 추론용, null 가능)
             */
            public MethodKey(Class<?> targetClass, String methodName, String fieldName) {
                this(targetClass, methodName, fieldName, EMPTY_TYPES);
            }

            /**
             * 생성자
             *
             * @param targetClass 대상 클래스
             * @param methodName  메서드 이름(예: "getName", "setName")
             * @param fieldName   필드 이름 (Setter 검색 실패 시 필드 타입 추론용, null 가능)
             * @param paramType   파라미터 타입
             */
            public MethodKey(Class<?> targetClass, String methodName, String fieldName, Class<?> paramType) {
                this(targetClass, methodName, fieldName, new Class<?>[] { paramType });
            }

            /**
             * 생성자
             *
             * @param targetClass 대상 클래스
             * @param methodName  메서드 이름(예: "getName", "setName")
             * @param fieldName   필드 이름 (Setter 검색 실패 시 필드 타입 추론용, null 가능)
             * @param paramType1  파라미터 타입1
             * @param paramType2  파라미터 타입2
             */
            public MethodKey(Class<?> targetClass, String methodName, String fieldName, Class<?> paramType1,
                    Class<?> paramType2) {
                this(targetClass, methodName, fieldName, new Class<?>[] { paramType1, paramType2 });
            }

            /**
             * 생성자
             *
             * @param targetClass 대상 클래스
             * @param methodName  메서드 이름(예: "getName", "setName")
             * @param fieldName   필드 이름 (Setter 검색 실패 시 필드 타입 추론용, null 가능)
             * @param paramType1  파라미터 타입1
             * @param paramType2  파라미터 타입2
             * @param paramType3  파라미터 타입3
             */
            public MethodKey(Class<?> targetClass, String methodName, String fieldName, Class<?> paramType1,
                    Class<?> paramType2, Class<?> paramType3) {
                this(targetClass, methodName, fieldName, new Class<?>[] { paramType1, paramType2, paramType3 });
            }

            /**
             * 생성자
             *
             * @param targetClass 대상 클래스
             * @param methodName  메서드 이름(예: "getName", "setName")
             * @param fieldName   필드 이름 (Setter 검색 실패 시 필드 타입 추론용, null 가능)
             * @param paramType1  파라미터 타입1
             * @param paramType2  파라미터 타입2
             * @param paramType3  파라미터 타입3
             * @param paramType4  파라미터 타입4
             * @param paramTypes  파라미터 가변 인자(없을 경우 생략)
             */
            public MethodKey(Class<?> targetClass, String methodName, String fieldName, Class<?> paramType1,
                    Class<?> paramType2, Class<?> paramType3, Class<?> paramType4, Class<?>... paramTypes) {
                this(targetClass, methodName, fieldName,
                        combine(paramType1, paramType2, paramType3, paramType4, paramTypes));
            }

            /**
             * Combines multiple individual parameter types and a variadic array into a single array.
             *
             * <p>
             * <b>[한국어 설명]</b>
             * </p>
             * 개별적으로 전달된 파라미터 타입들과 가변 인자 배열을 하나의 배열로 통합합니다.
             *
             * @param p1   First parameter type
             * @param p2   Second parameter type
             * @param p3   Third parameter type
             * @param p4   Fourth parameter type
             * @param rest Additional variadic parameter types
             * @return A consolidated array of parameter types
             */
            private static Class<?>[] combine(Class<?> p1, Class<?> p2, Class<?> p3, Class<?> p4, Class<?>... rest) {
                var combined = new Class<?>[4 + (rest != null ? rest.length : 0)];
                combined[0] = p1;
                combined[1] = p2;
                combined[2] = p3;
                combined[3] = p4;
                if (rest != null && rest.length > 0) {
                    System.arraycopy(rest, 0, combined, 4, rest.length);
                }
                return combined;
            }

            /**
             * 콤팩트 생성자를 통한 유효성 검사 및 방어적 복사
             */
            public MethodKey {
                Objects.requireNonNull(targetClass, "[MethodKey] targetClass is required");
                if (methodName == null || methodName.isBlank()) {
                    throw new IllegalArgumentException("[MethodKey] methodName is required");
                }
                paramTypes = (paramTypes == null) ? EMPTY_TYPES : paramTypes.clone();
            }

            // record에서 배열 필드는 기본 equals/hashCode가 참조 비교를 수행하므로,
            // 내용 기반 비교를 위해 명시적으로 재정의한다. (성능 최적화된 기존 로직 계승)

            @Override
            public boolean equals(Object o) {
                if (this == o) {
                    return true;
                }
                if (!(o instanceof MethodKey that)) {
                    return false;
                }
                // Class 객체는 JVM 내에서 싱글톤이므로 '==' 비교가 가장 빠름
                return targetClass == that.targetClass &&
                        methodName.equals(that.methodName) &&
                        Objects.equals(fieldName, that.fieldName) &&
                        Arrays.equals(paramTypes, that.paramTypes);
            }

            @Override
            public int hashCode() {
                // Objects.hash() 대신 오버헤드가 적은 직접 계산 방식 유지
                int result = targetClass.hashCode();
                result = 31 * result + methodName.hashCode();
                result = 31 * result + (fieldName != null ? fieldName.hashCode() : 0);
                result = 31 * result + Arrays.hashCode(paramTypes);
                return result;
            }

        }

        /**
         * Resolves a MethodHandle based on the key and lookup type.
         * <p>
         * First checks for fast-pass targets, and scans for the appropriate member if not cached.
         * Managed via {@link S2Cache#resolve} for centralized cache storage.
         * </p>
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 지정된 키와 조회 타입을 기반으로 MethodHandle을 조회합니다. (캐싱 적용)
         * <p>
         * 먼저 하이패스 대상을 조회하며, 캐시에 없을 경우 적절한 대상을 스캔하여 결과를 반환합니다.
         * 내부적으로 {@link S2Cache#resolve}를 사용하여 공통 캐시 저장소에서 관리합니다.
         * </p>
         *
         * @param key  Identification key for method or field | 메서드 또는 필드 식별 정보
         * @param type Search scope (METHOD, FIELD, or BOTH) | 검색 대상 범위 (METHOD, FIELD, BOTH 중 하나)
         * @return An Optional containing the resolved MethodHandle | 검색된 MethodHandle을 담은 Optional 객체
         */
        private static Optional<MethodHandle> resolve(MethodKey key, LookupType type) {
            if (key == null)
                return Optional.empty();

            // 캐시 접근 전 즉시 반환 가능한 핸들이 있는지 확인
            MethodHandle fastHandle = type == LookupType.FIELD_SETTER ? null : getFastHandle(key);
            if (fastHandle != null)
                return Optional.of(fastHandle);

            // 프록시 체크 및 키 최적화
            Class<?> realClass = getRealClass(key.targetClass());
            MethodKey refinedKey = (realClass != null && realClass != key.targetClass())
                    ? new MethodKey(realClass, key.methodName(), key.fieldName(), key.paramTypes())
                    : key;

            // 조회 종류에 따른 탐색 플래그를 미리 확정
            final boolean isNotField = (type != LookupType.FIELD);
            final boolean isNotMethod = (type != LookupType.METHOD);
            final boolean allowPrivate = isNotMethod; // METHOD 타입이 아니면 private 허용
            final boolean fieldSetter = (type == LookupType.FIELD_SETTER);

            ConcurrentHashMap<ResolveKey, Optional<MethodHandle>> perClass = CACHE.get(refinedKey.targetClass());
            ResolveKey resolveKey = new ResolveKey(refinedKey, type);
            if (perClass == USE_SHARED_CACHE) {
                return SHARED_CACHE.get(resolveKey, rk -> lookup(rk.key(), isNotField, isNotMethod, allowPrivate, fieldSetter));
            }
            Optional<MethodHandle> cached = perClass.get(resolveKey);
            if (cached != null) {
                if (STATS_ENABLED) {
                    HITS.increment();
                }
                return cached;
            }
            if (STATS_ENABLED) {
                MISSES.increment();
            }

            // 락 밖에서 조회한다(동시에 같은 키를 조회하면 중복 계산될 수 있으나 결과는 같다)
            Optional<MethodHandle> resolved = lookup(refinedKey, isNotField, isNotMethod, allowPrivate, fieldSetter);
            if (perClass.size() < MAX_KEYS_PER_CLASS) {
                Optional<MethodHandle> previous = perClass.putIfAbsent(resolveKey, resolved);
                if (previous != null) {
                    return previous;
                }
            }
            return resolved;
        }

        /**
         * Scans methods and/or fields for the key according to the lookup flags.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 조회 플래그에 따라 메서드·필드를 탐색합니다.
         */
        private static Optional<MethodHandle> lookup(MethodKey k, boolean isNotField, boolean isNotMethod,
                boolean allowPrivate, boolean fieldSetter) {
            if (fieldSetter) {
                return Optional.ofNullable(scanFieldSetter(k));
            }
            // 메서드 → 필드 순으로 탐색
            if (isNotField) {
                MethodHandle methodHandle = scanMethod(k, allowPrivate);
                if (methodHandle != null)
                    return Optional.of(methodHandle);
            }

            if (isNotMethod) {
                MethodHandle fieldHandle = scanField(k);
                if (fieldHandle != null)
                    return Optional.of(fieldHandle);
            }

            return Optional.empty();
        }

        /**
         * Quickly retrieves fast-pass targets (standard methods of common classes).
         * Returns handles for common methods in Map, List, Collection, and Object directly.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 하이패스 대상(자주 사용되는 표준 클래스의 메서드)을 캐시 접근 없이 빠르게 조회합니다.
         * Map, List, Collection 및 Object의 기본 메서드들에 대한 핸들을 즉시 반환합니다.
         *
         * @param key Member identification info | 메서드 식별 정보
         * @return Pre-defined MethodHandle, or null if not applicable | 미리 정의된 MethodHandle, 해당 사항이 없으면 null 반환
         */
        private static MethodHandle getFastHandle(MethodKey key) {
            Class<?> clazz = key.targetClass();
            String methodName = key.methodName();
            int paramTypeLength = key.paramTypes().length;

            // 컬렉션 프레임워크 관련 인터페이스 및 구현체인지 확인함
            if (Map.class.isAssignableFrom(clazz)) {
                if ("get".equals(methodName) && paramTypeLength == 1)
                    return MAP_GET;
                if ("put".equals(methodName) && paramTypeLength == 2)
                    return MAP_PUT;
                if ("containsKey".equals(methodName) && paramTypeLength == 1)
                    return MAP_CONTAINS;
            } else if (List.class.isAssignableFrom(clazz) && "get".equals(methodName) && paramTypeLength == 1) {
                Class<?> paramType = key.paramTypes()[0];
                if (paramType == int.class || paramType == Integer.class) {
                    return LIST_GET;
                }
            } else if (Collection.class.isAssignableFrom(clazz) && "size".equals(methodName) && paramTypeLength == 0) {
                return COLLECTION_SIZE;
            }

            // 기본 Object 메서드 및 Optional 관련 처리를 수행함
            if ("toString".equals(methodName) && paramTypeLength == 0)
                return OBJECT_TO_STRING;
            if (clazz == Optional.class) {
                if ("get".equals(methodName))
                    return OPTIONAL_GET;
                if ("isPresent".equals(methodName))
                    return OPTIONAL_IS_PRESENT;
            }

            return null;
        }

        /**
         * Scans for a method based on the key.
         * Performs sequential searches: normal search, type-conversion-based search, and field-type-inference-based search.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 키 정보를 기반으로 메서드를 스캔합니다.
         * 일반 검색, 타입 변환 기반 검색, 필드 타입 추론 기반 검색을 순차적으로 수행합니다.
         *
         * @param key          Member identification info | 메서드 식별 정보
         * @param allowPrivate Whether to allow private access | private 메서드 접근 허용 여부
         * @return Resolved MethodHandle, or null if not found | 검색된 MethodHandle, 찾지 못한 경우 null 반환
         */
        private static MethodHandle scanMethod(MethodKey key, boolean allowPrivate) {
            Class<?> clazz = key.targetClass();

            // 1. 일반적인 방식으로 메서드를 검색
            MethodHandle methodHandle = findMethodRecursive(key, allowPrivate);
            if (methodHandle != null)
                return methodHandle;

            // 2. 파라미터가 있는 경우 래퍼/기본 타입 변환 후 재시도
            if (key.paramTypes().length > 0) {
                methodHandle = findWithConvertedTypes(key, allowPrivate);
                if (methodHandle != null)
                    return methodHandle;
            }

            // 3. 세터(Setter)의 경우 필드 타입을 추론하여 검색을 시도
            if (key.fieldName() != null && key.paramTypes().length == 1) {
                Class<?> fieldType = findFieldTypeRecursive(clazz, key.fieldName());
                if (fieldType != null && fieldType != key.paramTypes()[0]) {
                    MethodKey inferredKey = new MethodKey(clazz, key.methodName(), key.fieldName(),
                            new Class<?>[] { fieldType });
                    methodHandle = findMethodRecursive(inferredKey, allowPrivate);
                    if (methodHandle != null)
                        return methodHandle;
                }
            }

            return null;
        }

        /**
         * Recursively searches for a method up the class hierarchy.
         * Handles constructor requests if methodName is {@code "<init>"}, otherwise searches for matching declared methods.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 클래스 계층 구조를 올라가며 재귀적으로 메서드를 조회합니다.
         * 생성자 요청 시 생성자를 생성하며, 일반 메서드는 선언된 메서드에서 매칭되는 항목을 찾습니다.
         *
         * @param key          Member identification info | 메서드 식별 정보
         * @param allowPrivate Whether to allow private access | 프라이빗 접근 허용 여부
         * @return Resolved MethodHandle, or null if lookup fails | 검색된 MethodHandle, 검색 실패 시 null 반환
         */
        private static MethodHandle findMethodRecursive(MethodKey key, boolean allowPrivate) {
            Class<?> current = key.targetClass();

            if ("<init>".equals(key.methodName()))
                // 생성자 요청 처리
                return createConstructor(current, key.paramTypes(), allowPrivate);

            if (allowPrivate) {
                /*
                 * [Private Access Mode] Private/Protected 를 포함한 모든 메서드를 찾는다.
                 * getDeclaredMethod(): 해당 클래스에만 선언된 메서드만 탐색하므로 상위 클래스까지 검색한다.
                 *
                 * private/protected 메서드는 상속 계층에서 자동으로 검색되지 않으므로
                 * getDeclaredMethod를 사용하여 부모 클래스 방향으로 수동 스캔을 수행한다.
                 * 성공 시 즉시 반환하여 검색 효율을 높인다.
                 */
                while (current != null && current != Object.class) {
                    try {
                        Method method = current.getDeclaredMethod(key.methodName(), key.paramTypes());
                        return createHandle(method, current, allowPrivate);
                    } catch (NoSuchMethodException e) {
                        // 해당 클래스에 없으면 상위 클래스로 이동하여 재시도함
                        current = current.getSuperclass();
                    }
                }
                return null;
            } else {
                /*
                 * [Public Only Mode - false] Public 메서드만 찾는다.
                 * getMethod(): 해당 클래스 및 모든 상위 클래스와 인터페이스를 탐색한다.
                 *
                 * 실무 환경에서는 존재하는 메서드를 호출할 확률이 압도적으로 높다.
                 * 따라서 루프를 통한 수동 검색보다 JVM 네이티브 레벨에서 최적화된 getMethod()를 호출하는 것이
                 * 성공 케이스(Fast-Path)에서 훨씬 유리하다.
                 * 실패 시 발생하는 예외 비용은 Optional.empty() 캐싱을 통해 최초 1회로 제한한다.
                 * ※ 실패할 확률이 높은 상황에서는 getMethods() 를 사용하는 것이 좋을 수 있다.
                 */
                try {
                    Method method = current.getMethod(key.methodName(), key.paramTypes());
                    return createHandle(method, current, allowPrivate);
                } catch (NoSuchMethodException e) {
                    return null;
                }
            }
        }

        /**
         * Searches for a method considering autoboxing/unboxing between primitive and wrapper types.
         * Retries the search by converting types based on mapping rules.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 기본형(Primitive)과 래퍼(Wrapper) 타입 간의 오토박싱/언박싱을 고려하여 메서드를 검색합니다.
         * 오토박싱/언박싱 상황에 대응하기 위해 각 맵을 기준으로 타입을 변환하여 재검색합니다.
         *
         * @param key          Member identification info | 메서드 식별 정보
         * @param allowPrivate Whether to allow private access | 프라이빗 접근 허용 여부
         * @return Resolved MethodHandle, or null if lookup fails | 변환 후 검색된 MethodHandle, 실패 시 null 반환
         */
        private static MethodHandle findWithConvertedTypes(MethodKey key, boolean allowPrivate) {
            // 래퍼 타입을 기본 타입으로 변환하여 조회를 시도함
            Class<?>[] convertType = convertTypes(key.paramTypes(), WRAPPER_TO_PRIMITIVE_MAP);
            MethodHandle methodHandle = findMethodRecursive(
                    new MethodKey(key.targetClass(), key.methodName(), key.fieldName(), convertType), allowPrivate);
            if (methodHandle != null)
                return methodHandle;

            // 기본 타입을 래퍼 타입으로 변환하여 조회를 시도함
            convertType = convertTypes(key.paramTypes(), PRIMITIVE_TO_WRAPPER_MAP);
            return findMethodRecursive(new MethodKey(key.targetClass(), key.methodName(), key.fieldName(), convertType),
                    allowPrivate);
        }

        /**
         * Converts an array of types to their corresponding counterparts defined in the map.
         * Keeps the original type if no mapping is found.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 주어진 타입 배열을 맵에 정의된 대응 타입으로 변환합니다.
         * 대응하는 타입이 맵에 없는 경우 원본 타입을 유지합니다.
         *
         * @param original Original array of class types | 원본 클래스 타입 배열
         * @param map      Mapping rules | 변환 규칙을 담은 맵
         * @return Converted array of class types | 변환이 완료된 클래스 타입 배열
         */
        private static Class<?>[] convertTypes(Class<?>[] original, Map<Class<?>, Class<?>> map) {
            Class<?>[] converted = new Class<?>[original.length];
            for (int i = 0; i < original.length; i++) {
                // 맵에서 변환 대상을 찾고 없으면 기존 타입 그대로 유지함
                converted[i] = map.getOrDefault(original[i], original[i]);
            }
            return converted;
        }

        /**
         * Traversing the class hierarchy to find the type of a specific field.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 클래스 계층 구조를 순회하며 특정 필드의 타입을 찾습니다.
         *
         * @param clazz     Target class | 대상 클래스
         * @param fieldName Field name | 필드 이름
         * @return Field type, or null if not found | 찾은 필드의 Class 타입, 없으면 null 반환
         */
        private static Class<?> findFieldTypeRecursive(Class<?> clazz, String fieldName) {
            Class<?> current = clazz;
            while (current != null && current != Object.class) {
                try {
                    return current.getDeclaredField(fieldName).getType();
                } catch (NoSuchFieldException e) {
                    current = current.getSuperclass();
                }
            }
            return null;
        }

        /**
         * Scans for a field by traversing the class hierarchy.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 클래스 계층 구조를 순회하며 조건에 맞는 필드를 스캔합니다.
         * 이름이 일치하는 필드를 찾을 때까지 상위 클래스로 올라가며 검색을 수행합니다.
         *
         * @param key Field identification info | 필드 식별 정보
         * @return MethodHandle for the field (getter), or null if not found | 검색된 MethodHandle(Getter), 찾지 못한 경우 null 반환
         */
        private static MethodHandle scanField(MethodKey key) {
            Class<?> current = key.targetClass();

            // Object 클래스에 도달할 때까지 필드 조회를 반복
            while (current != null && current != Object.class) {
                try {
                    Field f = current.getDeclaredField(key.methodName());
                    return createFieldHandle(f, current);
                } catch (NoSuchFieldException e) {
                    // 현재 클래스에 없으면 부모 클래스로 이동
                    current = current.getSuperclass();
                }
            }
            return null;
        }

        /**
         * Finds an instance field (not static, not final) by traversing the class hierarchy and returns a
         * write handle {@code (target, value)}.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 클래스 계층을 따라 인스턴스 필드(static·final 제외)를 찾아 쓰기 핸들 {@code (대상, 값)}을 반환합니다.
         *
         * @param key Field identification info (methodName is the field name) | 필드 식별 정보(methodName 이 필드명)
         * @return Setter MethodHandle for the field, or null if not found or not writable | 필드 쓰기 핸들, 없거나 쓸 수 없으면 null
         */
        private static MethodHandle scanFieldSetter(MethodKey key) {
            for (Class<?> current = key.targetClass(); current != null && current != Object.class; current = current
                    .getSuperclass()) {
                Field f;
                try {
                    f = current.getDeclaredField(key.methodName());
                } catch (NoSuchFieldException e) {
                    continue;
                }
                int modifiers = f.getModifiers();
                if (java.lang.reflect.Modifier.isStatic(modifiers) || java.lang.reflect.Modifier.isFinal(modifiers)) {
                    return null;
                }
                try {
                    f.setAccessible(true);
                    return MethodHandles.privateLookupIn(current, MethodHandles.lookup()).unreflectSetter(f);
                } catch (Exception e) {
                    return null;
                }
            }
            return null;
        }

        /**
         * Creates a MethodHandle from a Method object.
         * Enables accessibility and performs lookup based on privacy settings.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * Method 객체를 이용해 MethodHandle을 생성합니다.
         * 접근 권한을 활성화한 후, 설정에 따라 일반 또는 프라이빗 Lookup을 수행합니다.
         *
         * @param method       Target method object | 대상 메서드 객체
         * @param clazz        Target class | 대상 클래스
         * @param allowPrivate Whether to allow private access | 프라이빗 접근 허용 여부
         * @return Created MethodHandle, or null if creation fails | 생성된 MethodHandle, 실패 시 null 반환
         */
        private static MethodHandle createHandle(Method method, Class<?> clazz, boolean allowPrivate) {
            // 공개 클래스의 공개 메서드는 접근 권한을 바꾸지 않고 만든다 — JDK 클래스(String.length, BigDecimal.scale 등)는
            // 모듈이 열려 있지 않아 privateLookupIn·setAccessible 이 막힌다
            if (isPublicMember(method.getModifiers(), method.getDeclaringClass())) {
                try {
                    return MethodHandles.publicLookup().unreflect(method);
                } catch (IllegalAccessException e) {
                    // 내보내지 않은 패키지 등 — 아래에서 다시 시도
                }
            }
            try {
                // 리플렉션 접근 권한을 강제로 허용함
                method.setAccessible(true);
                var lookup = allowPrivate ? MethodHandles.privateLookupIn(clazz, MethodHandles.lookup())
                        : MethodHandles.lookup();
                return lookup.unreflect(method);
            } catch (Exception e) {
                warnInaccessible(clazz, method.getName(), e);
                return null;
            }
        }

        /**
         * 공개 클래스의 공개 멤버인지. 바깥 클래스는 보지 않는다(getEnclosingClass 는 다른 로더로 다시 로드한 클래스에서
         * IllegalAccessError 를 낼 수 있음) — 바깥이 비공개면 publicLookup 이 IllegalAccessException 을 내고 기존 방식으로 다시 시도한다.
         */
        private static boolean isPublicMember(int memberModifiers, Class<?> declaringClass) {
            return java.lang.reflect.Modifier.isPublic(memberModifiers)
                    && java.lang.reflect.Modifier.isPublic(declaringClass.getModifiers());
        }

        /** 멤버는 있지만 접근할 수 없을 때(열리지 않은 모듈 등) 알린다 — 결과가 빈 값으로 캐시되어 키마다 한 번만 기록됨 */
        private static void warnInaccessible(Class<?> clazz, String member, Exception e) {
            if (S2Util.isKorean()) {
                logger.warn("[S2Cache] {}.{} 에 접근할 수 없어 없는 것으로 처리합니다(모듈이 열려 있지 않으면 opens 가 필요): {}",
                        clazz.getName(), member, e.toString());
            } else {
                logger.warn("[S2Cache] Cannot access {}.{}; treating it as absent (open the module/package if needed): {}",
                        clazz.getName(), member, e.toString());
            }
        }

        /**
         * Creates a MethodHandle for a getter from a Field object.
         * Returns a handle that can read the field's value even with private access.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * Field 객체를 이용해 Getter 목적의 MethodHandle을 생성합니다.
         * 프라이빗 조회를 통해 대상 필드의 값을 읽을 수 있는 핸들을 반환합니다.
         *
         * @param f     Target field object | 대상 필드 객체
         * @param clazz Target class | 대상 클래스
         * @return Getter MethodHandle, or null if creation fails | 필드 Getter 핸들, 실패 시 null 반환
         */
        private static MethodHandle createFieldHandle(Field f, Class<?> clazz) {
            if (isPublicMember(f.getModifiers(), f.getDeclaringClass())) {
                try {
                    return MethodHandles.publicLookup().unreflectGetter(f);
                } catch (IllegalAccessException e) {
                    // 아래에서 다시 시도
                }
            }
            try {
                // 필드 접근 권한을 강제로 허용함
                f.setAccessible(true);
                return MethodHandles.privateLookupIn(clazz, MethodHandles.lookup()).unreflectGetter(f);
            } catch (Exception e) {
                warnInaccessible(clazz, f.getName(), e);
                return null;
            }
        }

        /**
         * Creates a MethodHandle for a class constructor.
         * Constructs the method type based on parameter types and performs lookup.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 클래스 생성자에 접근하는 MethodHandle을 생성합니다.
         * 파라미터 타입을 기반으로 생성자 시그니처를 구성하고 적절한 Lookup을 시도합니다.
         *
         * @param clazz Target class | 대상 클래스
         * @param pts   Constructor parameter types | 생성자 파라미터 타입 배열
         * @param priv  Whether to allow private access | 프라이빗 접근 허용 여부
         * @return Constructor MethodHandle, or null if creation fails | 생성자 MethodHandle, 실패 시 null 반환
         */
        private static MethodHandle createConstructor(Class<?> clazz, Class<?>[] pts, boolean priv) {
            try {
                // 생성자는 반환 타입을 void로 지정하여 타입을 구성함
                var type = MethodType.methodType(void.class, pts);
                var lookup = priv ? MethodHandles.privateLookupIn(clazz, MethodHandles.lookup())
                        : MethodHandles.lookup();
                return lookup.findConstructor(clazz, type);
            } catch (Exception e) {
                // 생성자를 찾지 못한 경우 null을 반환함
                return null;
            }
        }
    }

    /**
     * Resolver for compiled {@link java.util.regex.Pattern}s.
     * <p>
     * Regex compilation is a CPU-intensive operation. This resolver ensures that
     * frequently used patterns are compiled once and reused across the system.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 정규표현식 Pattern 리졸버입니다.
     * <p>
     * 정규식 컴파일은 비용이 많이 드는 작업이므로, 빈번하게 사용되는 패턴을 캐싱하여 시스템 부하를 줄입니다.
     * </p>
     */
    public static class PatternResolver {
        private static final CacheAdapter<String, Optional<Pattern>> CACHE = createCacheAdapter(1000, 0,
                "PatternResolver");

        /**
         * Retrieves a cached Pattern object for the given regex string.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 정규식 문자열을 통해 캐시된 Pattern 객체를 가져옵니다.
         *
         * @param regex Regular expression string | 정규식 문자열
         * @return Compiled Pattern object wrapped in an Optional | 컴파일된 Pattern 객체를 포함한 Optional
         */
        private static Optional<Pattern> resolve(String regex) {
            // 공백 정규식(" ")도 유효한 패턴이다 — 빈 문자열만 없는 것으로 본다
            if (regex == null || regex.isEmpty()) {
                return Optional.empty();
            }
            return CACHE.get(regex, k -> {
                try {
                    return Optional.of(Pattern.compile(k));
                } catch (PatternSyntaxException e) {
                    logger.warn("Invalid pattern: {}", k);
                    return Optional.empty();
                }
            });
        }
    }

    /**
     * Resolver for {@link java.util.ResourceBundle}s.
     * <p>
     * Automatically loads and caches ResourceBundles based on basename and locale.
     * Implements negative caching for missing resources to prevent repetitive lookups.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * ResourceBundle 리졸버입니다.
     * <p>
     * basename과 locale을 기반으로 ResourceBundle을 자동으로 로드 및 캐싱합니다.
     * 존재하지 않는 리소스에 대해서도 결과를 캐싱(Negative Caching)하여 반복적인 탐색 부하를 방지합니다.
     * </p>
     */
    public static class ResourceBundleResolver {

        /**
         * Immutable key record for identifying resource bundles.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 리소스 번들 식별을 위한 고유 키 레코드입니다.
         *
         * @param basename Bundle path | 번들 경로
         * @param locale   Locale information | 로케일 정보
         */
        private record BundleKey(String basename, Locale locale) {
        }

        /**
         * Retrieves a cached {@link java.util.ResourceBundle}.
         * <p>
         * While {@link java.util.ResourceBundle#getBundle} provides internal caching, it does not
         * cache "missing" resources. This resolver implements <b>Negative Caching</b> by storing
         * {@link Optional#empty()} when a bundle is not found, significantly reducing file system
         * or classpath traversal overhead for repeated missing bundle checks.
         * </p>
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * {@link java.util.ResourceBundle}을 캐싱하여 반환합니다.
         * <p>
         * 표준 API는 '존재하지 않는 번들'에 대한 캐싱을 제공하지 않아 반복적인 예외 및 탐색 부하가 발생합니다.
         * 본 리졸버는 네거티브 캐싱(Negative Caching)을 통해 부하를 최소화합니다.
         * </p>
         *
         * @param basename Base name of the resource bundle (e.g. "messages/validation") | 리소스 번들 기본 경로
         * @param locale   Target locale (defaults to {@link Locale#getDefault()} if null) | 대상 로케일 (null 인 경우 기본값 사용)
         * @return An Optional containing the bundle if it exists | 번들이 존재할 경우 이를 포함한 Optional
         */
        @SuppressWarnings("null")
        public static Optional<ResourceBundle> resolve(String basename, Locale locale) {
            if (basename == null || basename.isBlank()) {
                return Optional.empty();
            }
            Locale targetLocale = locale != null ? locale : Locale.getDefault();

            // 번들은 스레드 컨텍스트 클래스로더(웹앱)로 찾는다. 라이브러리 로더와 다르면(여러 웹앱이 라이브러리 jar 를 공유하는 배포)
            // 캐시를 거치지 않고 JDK 에서 바로 찾는다 — 캐시 키에 로더가 없어 다른 앱의 번들이 쓰이거나 웹앱 번들을 못 찾지 않도록,
            // 그리고 로더를 붙잡아 재배포 때 새지 않도록(JDK ResourceBundle 캐시는 로더별·약한 참조)
            ClassLoader contextLoader = Thread.currentThread().getContextClassLoader();
            ClassLoader libraryLoader = S2Cache.class.getClassLoader();
            if (contextLoader != null && contextLoader != libraryLoader) {
                try {
                    return Optional.of(ResourceBundle.getBundle(basename, targetLocale, contextLoader));
                } catch (MissingResourceException e) {
                    return Optional.empty();
                }
            }

            return S2Cache.resolve(
                    RESOURCE_BUNDLE_CACHE_NAME,
                    new BundleKey(basename, targetLocale),
                    BundleKey.class,
                    ResourceBundle.class,
                    100,
                    key -> {
                        try {
                            return Optional.of(ResourceBundle.getBundle(key.basename(), key.locale()));
                        } catch (MissingResourceException e) {
                            if (logger.isDebugEnabled()) {
                                if (S2Util.isKorean()) {
                                    logger.debug("[S2Cache] ResourceBundle 을 찾을 수 없음: {} (locale: {}) - empty 결과 캐싱함",
                                            key.basename(), key.locale());
                                } else {
                                    logger.debug("[S2Cache] ResourceBundle not found: {} (locale: {}) - caching the empty result",
                                            key.basename(), key.locale());
                                }
                            }
                            return Optional.empty();
                        }
                    });
        }
    }

}
