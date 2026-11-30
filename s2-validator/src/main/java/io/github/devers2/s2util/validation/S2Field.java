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
package io.github.devers2.s2util.validation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

import io.github.devers2.s2util.core.S2StringUtil;
import io.github.devers2.s2util.core.S2Util;
import io.github.devers2.s2util.log.S2LogManager;
import io.github.devers2.s2util.log.S2Logger;

/**
 * Metadata and rule container for an individual field.
 * <p>
 * This class stores the identity (name) and descriptive label of a field, along with
 * a collection of validation rules ({@link S2Rule}) and conditional logic
 * ({@link S2Condition}) that determines when the validation should be executed.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 개별 필드에 대한 검증 메타데이터 및 규칙 컨테이너입니다.
 * <p>
 * 필드의 식별자(이름)와 사용자에게 보여줄 논리적 명칭(라벨)을 관리하며, 해당 필드에 적용될
 * 여러 검증 규칙({@link S2Rule}) 및 특정 상황에서만 검증을 수행하도록 제어하는 조건부 로직
 * ({@link S2Condition})을 포함합니다.
 * </p>
 *
 * <h3>Conditional Validation Logic (조건부 검증 엔진)</h3>
 * Rules are evaluated only if {@link #shouldValidate(Object)} returns {@code true}.
 * The conditions are organized into groups:
 * <ul>
 * <li><b>Internal Groups (AND):</b> All conditions within a group must be satisfied.</li>
 * <li><b>External Groups (OR):</b> Validation proceeds if at least one group is satisfied.</li>
 * </ul>
 *
 * @param <T> The type of the root target object
 * @author devers2
 * @version 1.5
 * @since 1.0
 */
public class S2Field<T> {

    private static final S2Logger logger = S2LogManager.getLogger(S2Field.class);

    /** The parent validator instance this field belongs to */
    private final S2Validator<T> validator;
    /** Unique identifier for data extraction (field name, map key, etc.) */
    private Object name;
    /** Descriptive label shown in error messages (defaults to name) */
    private String label;
    /** List of standard validation rules assigned to this field */
    private List<S2Rule> rules = new ArrayList<>();
    /** List of custom lambda-based validation rules */
    private final List<S2CustomRule<?, T>> customRules = new ArrayList<>();
    /**
     * Grouped conditional statements.
     * <p>
     * - Inner list (List&lt;S2Condition&gt;) represents <b>AND</b> relationships.
     * - Outer list represents <b>OR</b> relationships between these groups.
     * </p>
     */
    /** List of grouped conditions that determine whether this field should be validated */
    private final List<List<S2Condition>> conditionGroups = new ArrayList<>();
    /** Pointer to the most recently added rule for subsequent message configuration */
    private S2RuleMessageStep currentRule;

    /**
     * Internal constructor for field initialization.
     * <p>
     * Defaults to {@link S2RuleType#REQUIRED} if no other rules are added (not explicitly
     * coded here, but managed via builders).
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 필드 초기화를 위한 내부 생성자입니다.
     *
     * @param validator Parent validator instance | 부모 검증기 인스턴스
     * @param name      Data identifier (field name, Map key, etc.) | 데이터 식별자 (필드명, 맵 키 등)
     * @param label     Logical display name (label) | 논리적 명칭 (라벨)
     */
    protected S2Field(S2Validator<T> validator, Object name, String label) {
        if (S2Util.isEmpty(name)) {
            throw new IllegalArgumentException("[S2Field] name cannot be null or empty.");
        }
        this.validator = validator;
        this.name = name;
        this.label = label != null && !label.isBlank() ? label : String.valueOf(name);
    }

    /**
     * Adds a standard rule with optional criterion and custom message key.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 표준 검증 규칙(S2RuleType)을 추가합니다. 기준값과 메시지 키를 선택적으로 지정할 수 있습니다.
     *
     * @param type            The rule type | 검증 규칙 타입
     * @param value           Criterion value (optional) | 검증 기준값 (선택 사항)
     * @param errorMessageKey Custom property key (optional) | 커스텀 메시지 키 (선택 사항)
     * @return Current field instance | 현재 필드 인스턴스
     */
    public S2Field<T> rule(S2RuleType type, Object value, String errorMessageKey) {
        ensureEditable();
        S2Rule rule = new S2Rule(type, value, errorMessageKey);
        this.rules.add(rule);
        this.currentRule = rule; // Update tracking pointer
        return this;
    }

    public S2Field<T> rule(S2RuleType type) {
        return rule(type, null, null);
    }

    public S2Field<T> rule(S2RuleType type, Object value) {
        return rule(type, value, null);
    }

    /**
     * Adds a custom Predicate-based validation rule (Server-Only).
     * <p>
     * <b>Notice:</b> This custom lambda rule executes exclusively on the server side (Java JVM) and is
     * NOT serialized to client-side JavaScript (s2.validator.js). For rules that need parity across client and server,
     * use {@link S2RuleType#REGEX} or built-in rules.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 람다식(Predicate)을 이용한 커스텀 검증 규칙을 추가합니다 (서버 전용).
     * <p>
     * <b>⚠️ 클라이언트-서버 교차 검증 주의사항:</b><br>
     * Java 람다식은 런타임 메모리 객체이므로 클라이언트(s2.validator.js)로 JSON 직렬화되어 전송되지 않습니다.
     * 따라서 이 검증 규칙은 <b>오직 서버 사이드 검증 시에만 동작</b>합니다.
     * 클라이언트와 동일하게 검증되어야 하는 규칙은 {@link S2RuleType#REGEX} 또는 내장 규칙을 사용하십시오.
     * </p>
     *
     * @param <V>   The field value type | 필드 값의 타입
     * @param logic Validation logic | 검증 로직 (Predicate)
     * @return Current field instance | 현재 필드 인스턴스
     */
    public <V> S2Field<T> rule(Predicate<V> logic) {
        return rule(logic, null);
    }

    /**
     * Adds a custom Predicate-based validation rule with a message key (Server-Only).
     * <p>
     * <b>Notice:</b> This custom lambda rule executes exclusively on the server side (Java JVM) and is
     * NOT serialized to client-side JavaScript (s2.validator.js).
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 에러 메시지 프로퍼티 키와 함께 람다식(Predicate) 커스텀 검증 규칙을 추가합니다 (서버 전용).
     * <p>
     * <b>⚠️ 클라이언트-서버 교차 검증 주의사항:</b><br>
     * Java 람다식은 클라이언트로 전송되지 않으며, <b>오직 서버 사이드 검증 시에만 동작</b>합니다.
     * </p>
     *
     * @param <V>             The field value type | 필드 값의 타입
     * @param logic           Validation logic | 검증 로직 (Predicate)
     * @param errorMessageKey Custom property key | 커스텀 메시지 키
     * @return Current field instance | 현재 필드 인스턴스
     */
    public <V> S2Field<T> rule(Predicate<V> logic, String errorMessageKey) {
        rule((v, t) -> {
            @SuppressWarnings("unchecked")
            V castValue = (V) v;
            return logic.test(castValue);
        }, errorMessageKey);
        // Record the user's lambda, not the internal wrapper, as the rule's origin | 내부 감싸기 람다가 아닌 사용자 람다를 규칙의 정의 위치로 기록
        ((S2CustomRule<?, ?>) this.currentRule).origin = logic.getClass();
        return this;
    }

    /**
     * Adds a custom cross-field BiPredicate validation rule (Server-Only).
     * <p>
     * <b>Notice:</b> This custom lambda rule executes exclusively on the server side (Java JVM) and is
     * NOT serialized to client-side JavaScript (s2.validator.js).
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 필드 값과 루트 객체를 인자로 받는 람다식(BiPredicate) 커스텀 검증 규칙을 추가합니다 (서버 전용).
     * <p>
     * <b>⚠️ 클라이언트-서버 교차 검증 주의사항:</b><br>
     * Java 람다식은 클라이언트로 전송되지 않으며, <b>오직 서버 사이드 검증 시에만 동작</b>합니다.
     * </p>
     *
     * @param <V>   The field value type | 필드 값의 타입
     * @param logic Validation logic (accepts value and root object) | 검증 로직 (필드 값과 루트 객체)
     * @return Current field instance | 현재 필드 인스턴스
     */
    public <V> S2Field<T> rule(BiPredicate<V, T> logic) {
        return rule(logic, null);
    }

    /**
     * Adds a custom cross-field BiPredicate validation rule with a message key (Server-Only).
     * <p>
     * <b>Notice:</b> This custom lambda rule executes exclusively on the server side (Java JVM) and is
     * NOT serialized to client-side JavaScript (s2.validator.js). For rules that need parity across client and server,
     * use {@link S2RuleType#REGEX} or built-in rules.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 에러 메시지 프로퍼티 키와 함께 람다식(BiPredicate) 커스텀 검증 규칙을 추가합니다 (서버 전용).
     * <p>
     * <b>⚠️ 클라이언트-서버 교차 검증 주의사항:</b><br>
     * Java 람다식은 런타임 메모리 객체이므로 클라이언트(s2.validator.js)로 JSON 직렬화되어 전송되지 않습니다.
     * 따라서 이 검증 규칙은 <b>오직 서버 사이드 검증 시에만 동작</b>합니다.
     * 클라이언트와 동일하게 검증되어야 하는 규칙은 {@link S2RuleType#REGEX} 또는 내장 규칙을 사용하십시오.
     * </p>
     *
     * @param <V>             The type of the field value | 필드 값의 타입
     * @param logic           The validation logic (accepts value and root object) | 검증 로직 (필드 값과 루트 객체를 인자로 받음)
     * @param errorMessageKey Custom property key (optional) | 커스텀 메시지 키 (선택 사항)
     * @return Current field instance | 현재 필드 인스턴스
     */
    public <V> S2Field<T> rule(BiPredicate<V, T> logic, String errorMessageKey) {
        ensureEditable();
        String fieldNameStr = this.name != null ? String.valueOf(this.name) : null;
        S2CustomRule<V, T> custom = new S2CustomRule<>(logic, errorMessageKey, fieldNameStr);
        this.customRules.add(custom);
        this.currentRule = custom; // Update tracking pointer
        return this;
    }

    /**
     * Sets a message template for the specific language; {@code null} locale sets the default template.
     *
     * @param message Message template | 에러 메시지 템플릿
     * @param locale  Target locale | 대상 로케일
     * @return Current field instance | 현재 필드 인스턴스
     */
    public S2Field<T> message(String message, Locale locale) {
        if (locale == null) {
            return message(message);
        }
        return storeMessage(locale.getLanguage(), message);
    }

    /**
     * Sets the default message template for every language without a language-specific template.
     *
     * @param message Message template | 에러 메시지 템플릿
     * @return Current field instance | 현재 필드 인스턴스
     */
    public S2Field<T> message(String message) {
        return storeMessage(S2Rule.ANY_LANGUAGE, message);
    }

    /**
     * Manually stores an error message template for a specific language.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 특정 언어에 대한 에러 메시지 템플릿을 수동으로 저장합니다.
     *
     * @param lang     Language code ("ko", "en") | 언어 코드 ("ko", "en")
     * @param template Message template | 에러 메시지 템플릿
     * @return Current field instance | 현재 필드 인스턴스
     */
    public S2Field<T> storeMessage(String lang, String template) {
        ensureEditable();
        if (this.currentRule == null) {
            throw new IllegalStateException("Missing rule definition. Call rule() before setting a message.");
        }
        this.currentRule.storeMessage(lang, template);
        return this;
    }

    /**
     * Configures the current custom lambda rule to evaluate even when the field value is empty.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 직전 커스텀 람다 규칙이 빈 값(null, 빈 문자열, 빈 컬렉션 등)에 대해서도 생략되지 않고 실행되도록 설정합니다.
     *
     * @return Current field instance | 현재 필드 인스턴스
     */
    public S2Field<T> includeEmpty() {
        ensureEditable();
        if (this.currentRule instanceof S2CustomRule<?, ?> customRule) {
            customRule.setIncludeEmpty(true);
        } else {
            throw new IllegalStateException("includeEmpty() can only follow a custom lambda rule. "
                    + "(includeEmpty() 수식어는 커스텀 람다 규칙 뒤에만 사용할 수 있습니다.)");
        }
        return this;
    }

    /**
     * Starts a new conditional group (OR branch).
     * <p>
     * Validation for this field will only occur if the specified field in the target
     * matches the given value. Calling this method creates a new group.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 새로운 검증 조건 그룹(OR 분기)을 시작합니다.
     * <p>
     * 대상 객체의 특정 필드 값이 지정된 값과 일치할 때만 이 필드의 검증을 수행합니다.
     * 이 메서드를 호출할 때마다 새로운 독립적인 조건 그룹이 생성됩니다.
     * </p>
     *
     * @param fieldName The name of the field to check in the target object | 대상 객체 내의 확인 대상 필드 이름
     * @param value     The value required to trigger validation | 검증을 실행하기 위한 기준 값
     * @return Current S2Field instance for chaining | 체이닝을 위한 현재 S2Field 인스턴스
     */
    public S2Field<T> when(Object fieldName, Object value) {
        ensureEditable();
        List<S2Condition> group = new ArrayList<>();
        group.add(new S2Condition(fieldName, value));
        this.conditionGroups.add(group);
        return this;
    }

    /**
     * Appends an additional condition to the current group (AND relationship).
     *
     * @param fieldName The name of the field to check | 확인 대상 필드 이름
     * @param value     The expected value | 기대되는 기준 값
     * @return Current field instance | 현재 필드 인스턴스
     */
    public S2Field<T> and(Object fieldName, Object value) {
        return and(new S2Condition(fieldName, value));
    }

    /**
     * Starts a new conditional group (OR branch) with a comparison operator.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 비교 연산자로 새로운 조건 그룹(OR 분기)을 시작합니다.
     *
     * @param fieldName The field to check | 확인 대상 필드 이름
     * @param operator  The comparison operator | 비교 연산자
     * @param value     The value to compare with | 비교 값
     * @return Current field instance | 현재 필드 인스턴스
     * @see S2Operator
     */
    public S2Field<T> when(Object fieldName, S2Operator operator, Object value) {
        ensureEditable();
        List<S2Condition> group = new ArrayList<>();
        group.add(new S2Condition(fieldName, operator, value));
        this.conditionGroups.add(group);
        return this;
    }

    /**
     * Appends a condition with a comparison operator to the current group (AND relationship).
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 비교 연산자 조건을 현재 그룹에 추가합니다 (AND 관계).
     *
     * @param fieldName The field to check | 확인 대상 필드 이름
     * @param operator  The comparison operator | 비교 연산자
     * @param value     The value to compare with | 비교 값
     * @return Current field instance | 현재 필드 인스턴스
     * @see S2Operator
     */
    public S2Field<T> and(Object fieldName, S2Operator operator, Object value) {
        return and(new S2Condition(fieldName, operator, value));
    }

    private S2Field<T> and(S2Condition condition) {
        ensureEditable();
        if (this.conditionGroups.isEmpty())
            throw new IllegalStateException("and() must be called after when().");
        this.conditionGroups.get(this.conditionGroups.size() - 1).add(condition);
        return this;
    }

    /**
     * Returns the data identifier (field name, map key, etc.).
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 데이터의 식별자(필드명, Map의 Key 등)를 반환합니다.
     *
     * @return The data identifier | 데이터의 식별자
     */
    public Object getName() {
        return name;
    }

    /**
     * Returns the logical display name (label).
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 필드의 논리적 명칭(라벨)을 반환합니다.
     *
     * @return The logical label | 필드의 논리적 명칭
     */
    public String getLabel() {
        return label;
    }

    /**
     * Returns the label for the given locale. A label written as a message key reference ({@code "#{term.email}"}) is
     * looked up in the message resolver (Spring {@code MessageSource}), then in the validation bundle; if the key is not
     * found, the key itself is shown. Any other label is returned as is.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 로케일에 맞는 라벨을 반환합니다. 메시지 키 참조({@code "#{term.email}"})로 쓴 라벨은 메시지 조회기(Spring {@code MessageSource}),
     * 없으면 검증 번들에서 찾고, 키가 없으면 키 자체를 보여 줍니다. 그 밖의 라벨은 그대로 반환합니다.
     *
     * @param locale The locale (null: the default locale) | 로케일 (null 이면 기본 로케일)
     * @return The label for the locale | 로케일에 맞는 라벨
     */
    public String getLabel(Locale locale) {
        return resolveLabel(label, locale);
    }

    /** 메시지 키 참조 라벨: {@code #{키}} 전체가 하나의 참조일 때만 */
    private static final java.util.regex.Pattern LABEL_KEY = java.util.regex.Pattern.compile("^#\\{([^{}]+)}$");

    /**
     * Resolves a message key reference label ({@code "#{key}"}) for the locale; other labels are returned as is.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 메시지 키 참조 라벨({@code "#{키}"})을 로케일에 맞게 풀고, 그 밖의 라벨은 그대로 반환합니다.
     *
     * @param label  The declared label | 선언된 라벨
     * @param locale The locale (null: the default locale) | 로케일 (null 이면 기본 로케일)
     * @return The resolved label | 풀어 낸 라벨
     */
    static String resolveLabel(String label, Locale locale) {
        if (label == null) {
            return null;
        }
        java.util.regex.Matcher matcher = LABEL_KEY.matcher(label.trim());
        if (!matcher.matches()) {
            return label;
        }
        String key = matcher.group(1).trim();
        Locale target = locale != null ? locale : S2Validator.getDefaultLocale();
        return S2Validator.findMessage(key, target).filter(found -> !found.isBlank()).orElse(key);
    }

    /**
     * Returns the list of standard validation rules.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 설정된 표준 검증 규칙 목록을 반환합니다.
     *
     * @return List of validation rules | 검증 규칙 리스트
     */
    public List<S2Rule> getRules() {
        // 읽기 전용 — build() 한 검증기를 바깥에서 바꾸지 못하게(규칙 추가는 rule() 로)
        return java.util.Collections.unmodifiableList(rules);
    }

    /**
     * Returns the list of custom validation logic.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 설정된 커스텀 검증 로직 목록을 반환합니다.
     *
     * @return List of custom validation rules | 커스텀 검증 로직 리스트
     */
    public List<S2CustomRule<?, T>> getCustomRules() {
        return java.util.Collections.unmodifiableList(customRules);
    }

    /**
     * Returns the list of condition groups.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 설정된 조건 그룹 목록을 반환합니다.
     *
     * @return List of condition groups | 조건 그룹 리스트
     */
    public List<List<S2Condition>> getConditionGroups() {
        return conditionGroups.stream().map(java.util.Collections::unmodifiableList).toList();
    }

    /** build() 한 검증기의 필드는 바꿀 수 없다(필드 객체를 꺼내 rule()·when() 을 부르는 우회 차단) */
    private void ensureEditable() {
        if (validator != null) {
            validator.ensureNotBuilt();
        }
    }

    /**
     * Determines whether validation should be performed for the given target.
     * <p>
     * Evaluation Logic: If any condition group (OR) has all its internal
     * conditions (AND) satisfied, returns {@code true}.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 주어진 객체 상태가 설정된 조건을 충족하여 검증을 수행해야 하는지 여부를 판단합니다.
     * <p>
     * 평가 로직: 등록된 조건 그룹(OR) 중 하나라도 내부 조건(AND)을 모두 만족하면 {@code true}를 반환합니다.
     * </p>
     *
     * @param target The target object to evaluate against | 평가 대상이 되는 객체 인스턴스
     * @return {@code true} if validation should proceed | 검증을 수행해야 하는 경우 true
     */
    public boolean shouldValidate(Object target) {
        return shouldValidate(target, -1);
    }

    /**
     * Determines whether validation should be performed for a wildcard ({@code "collection[].field"})
     * group item, resolving {@code "[]"}-marked condition field names against the given item index.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 와일드카드({@code "collection[].field"}) 그룹의 개별 아이템에 대해 검증을 수행해야 하는지 판단합니다.
     * 조건의 필드명에 {@code "[]"} 표기가 있으면 주어진 아이템 인덱스로 치환하여 평가합니다.
     *
     * @param target        The root target object to inspect | 검사 대상 루트 객체 인스턴스
     * @param wildcardIndex The current wildcard item's index, or {@code -1} if not in a wildcard
     *                      context (conditions are evaluated as-is against {@code target}) | 현재
     *                      와일드카드 아이템의 인덱스, 와일드카드 문맥이 아니면 {@code -1}
     * @return {@code true} if satisfied | 조건이 만족된 경우 true
     */
    public boolean shouldValidate(Object target, int wildcardIndex) {
        return shouldValidate(target, wildcardIndex, List.of());
    }

    /**
     * Evaluates the conditions with the outer objects of {@code target} (nearest first) available for lookup.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * {@code target}의 바깥 객체들(가까운 순서)도 조회에 쓰면서 조건을 평가합니다.
     *
     * @param target        The object holding the condition fields | 조건 필드를 가진 객체
     * @param wildcardIndex Row index for wildcard conditions, or -1 | 와일드카드 조건의 행 인덱스 (없으면 -1)
     * @param outerTargets  Outer objects, nearest first | 가까운 순서의 바깥 객체들
     * @return {@code true} if the field should be validated | 검증해야 하면 true
     */
    boolean shouldValidate(Object target, int wildcardIndex, List<Object> outerTargets) {
        if (conditionGroups.isEmpty())
            return true;
        // OR: 하나라도 만족하는 그룹이 있으면 검증 진행함
        return conditionGroups.stream().anyMatch(group -> {
            // AND: 그룹 내 모든 조건이 만족되어야 함
            return group.stream().allMatch(cond -> {
                S2Condition effective = wildcardIndex >= 0 ? cond.resolveForWildcardIndex(wildcardIndex) : cond;
                return effective.isSatisfied(target, outerTargets);
            });
        });
    }

    /**
     * Returns the error message for the given rule.
     * <p>
     * If a message is defined for the {@code errorMessageKey} in an external property file,
     * it takes priority. This requires the base resource path to be pre-configured via
     * {@link io.github.devers2.s2util.validation.S2Validator#setValidationBundle(String)}.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 에러 메시지를 반환합니다.
     * <p>
     * 외부 메시지 설정 파일(Property)에 {@code errorMessageKey}에 해당하는 메시지가 정의되어 있다면
     * 이를 최우선으로 사용합니다. 단, 이 기능을 활성화하려면
     * {@link io.github.devers2.s2util.validation.S2Validator#setValidationBundle(String)}을
     * 통해 기본 리소스 경로가 사전에 설정되어 있어야 합니다.
     * </p>
     *
     * @param rule   Validation rule | 검증 규칙
     * @param locale Current user locale | 현재 사용자 로케일
     * @return Error message | 에러 메시지
     */
    public String getErrorMessage(S2Rule rule, Locale locale) {
        return getErrorMessage(rule, locale, List.of());
    }

    /**
     * Returns the error message, also resolving cross-field target labels in the outer validators (nearest first) when
     * this field belongs to a NESTED/EACH sub-validator.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 이 필드가 NESTED/EACH 하위 검증기에 속할 때, 필드 간 비교 대상 라벨을 바깥 검증기들(가까운 순서)에서도 찾아 오류 메시지를 반환합니다.
     *
     * @param rule            Validation rule | 검증 규칙
     * @param locale          Current user locale | 현재 사용자 로케일
     * @param outerValidators Outer validators, nearest first | 가까운 순서의 바깥 검증기들
     * @return Error message | 에러 메시지
     */
    String getErrorMessage(S2Rule rule, Locale locale, List<S2Validator<?>> outerValidators) {
        Object criterion = resolveMessageCriterion(rule, outerValidators);
        if (criterion instanceof String targetLabel && isCrossFieldRule(rule)) {
            // 비교 대상 필드의 라벨도 메시지 키 참조면 로케일에 맞게 푼다
            criterion = resolveLabel(targetLabel, locale);
        }
        return getErrorMessage(rule.getErrorMessageTemplate(locale), criterion, locale);
    }

    private static boolean isCrossFieldRule(S2Rule rule) {
        return rule.getRuleType() == S2RuleType.EQUALS_FIELD || rule.getRuleType() == S2RuleType.DATE_AFTER
                || rule.getRuleType() == S2RuleType.DATE_BEFORE;
    }

    /**
     * Returns the criterion to show in the error message: the target field's label for cross-field rules, otherwise the
     * criterion itself.
     * <p>
     * In wildcard rows a relative target ({@code "start"} on {@code "items[].end"}) is resolved against the row
     * ({@code "items[].start"}), the same way the server resolves the target value.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 오류 메시지에 보여 줄 기준값을 반환합니다. 필드 간 비교 규칙은 대상 필드의 라벨, 그 밖에는 기준값 그대로입니다.
     * <p>
     * 와일드카드 행에서 상대 표기({@code "items[].end"}의 {@code "start"})는 서버가 대상 값을 찾는 방식과 같이 행 기준({@code "items[].start"})으로
     * 해석합니다.
     * </p>
     *
     * @param rule The rule | 규칙
     * @return The criterion for the message | 메시지용 기준값
     */
    Object resolveMessageCriterion(S2Rule rule) {
        return resolveMessageCriterion(rule, List.of());
    }

    /**
     * Same as {@link #resolveMessageCriterion(S2Rule)}, then falls back to the outer validators' declared fields
     * (nearest first), matching how the target value is looked up in outer objects.
     *
     * @param rule            The rule | 규칙
     * @param outerValidators Outer validators, nearest first | 가까운 순서의 바깥 검증기들
     * @return The criterion for the message | 메시지용 기준값
     */
    Object resolveMessageCriterion(S2Rule rule, List<S2Validator<?>> outerValidators) {
        Object criterion = rule.getCheckValue();
        if (criterion == null || validator == null) {
            return criterion;
        }
        if (rule.getRuleType() != S2RuleType.EQUALS_FIELD
                && rule.getRuleType() != S2RuleType.DATE_AFTER
                && rule.getRuleType() != S2RuleType.DATE_BEFORE) {
            return criterion;
        }
        String key = String.valueOf(criterion);
        String label = null;
        // Same order as the value lookup (S2Rule.lookupTargetValue): the row first, then the declared name. | 값 조회(S2Rule.lookupTargetValue)와 같은 순서: 행 먼저, 그다음 선언된 이름
        String ownName = String.valueOf(name);
        int wildcard = ownName.indexOf("[]");
        if (wildcard >= 0 && !key.contains("[]")) {
            label = findDeclaredLabel(validator, ownName.substring(0, wildcard + 2) + "." + key);
        }
        if (label == null) {
            label = findDeclaredLabel(validator, key);
        }
        for (int i = 0; label == null && i < outerValidators.size(); i++) {
            label = findDeclaredLabel(outerValidators.get(i), key);
        }
        return label != null ? label : criterion;
    }

    private static String findDeclaredLabel(S2Validator<?> owner, String fieldName) {
        if (owner == null) {
            return null;
        }
        for (S2Field<?> f : owner.getFields()) {
            if (f != null && fieldName.equals(String.valueOf(f.getName()))) {
                return f.getLabel();
            }
        }
        return null;
    }

    /**
     * Returns the error message for the given custom check.
     * <p>
     * If a message is defined for the {@code errorMessageKey} in an external property file,
     * it takes priority. This requires the base resource path to be pre-configured via
     * {@link io.github.devers2.s2util.validation.S2Validator#setValidationBundle(String)}.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 에러 메시지를 반환합니다.
     * <p>
     * 외부 메시지 설정 파일(Property)에 {@code errorMessageKey}에 해당하는 메시지가 정의되어 있다면
     * 이를 최우선으로 사용합니다. 단, 이 기능을 활성화하려면
     * {@link io.github.devers2.s2util.validation.S2Validator#setValidationBundle(String)}을
     * 통해 기본 리소스 경로가 사전에 설정되어 있어야 합니다.
     * </p>
     *
     * @param customCheck Custom validation logic | 커스텀 검증 로직
     * @param locale      Current user locale | 현재 사용자 로케일
     * @return Error message | 에러 메시지
     */
    public String getErrorMessage(S2CustomRule<?, ?> customCheck, Locale locale) {
        return getErrorMessage(customCheck.getErrorMessageTemplate(locale), null, locale);
    }

    /**
     * Substitutes field label and criterion value to return the complete error message.
     * <p>
     * If a message is defined for the {@code errorMessageKey} in an external property file,
     * it takes priority. This requires the base resource path to be pre-configured via
     * {@link io.github.devers2.s2util.validation.S2Validator#setValidationBundle(String)}.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 필드 설명과 기준값을 치환하여 완성된 에러 메시지를 반환합니다.
     * <p>
     * 외부 메시지 설정 파일(Property)에 {@code errorMessageKey}에 해당하는 메시지가 정의되어 있다면
     * 이를 최우선으로 사용합니다. 단, 이 기능을 활성화하려면
     * {@link io.github.devers2.s2util.validation.S2Validator#setValidationBundle(String)}을
     * 통해 기본 리소스 경로가 사전에 설정되어 있어야 합니다.
     * </p>
     *
     * @param errorMessageTemplate Error message template (e.g., "{0} is required") | 에러 메시지 템플릿 (예: "{0|은} 필수 입력 항목입니다.")
     * @param checkValue           Validation criterion value | 검증 기준값
     * @param locale               Current user locale | 현재 사용자 로케일
     * @return Substituted error message | 치환 완료된 에러 메시지 (예: "이름은 필수 입력 항목입니다.")
     */
    private String getErrorMessage(String errorMessageTemplate, Object checkValue, Locale locale) {
        var fieldLabel = label != null && !label.isBlank() ? resolveLabel(label, locale) : name;
        var template = (errorMessageTemplate == null || errorMessageTemplate.isBlank())
                ? (S2Util.isKorean(locale) ? "{0|은} 올바르지 않은 값입니다." : "Invalid value: {0}")
                : errorMessageTemplate;

        return S2StringUtil.formatMessage(template, fieldLabel, checkValue);
    }

    /**
     * Performs validation based on the current configuration.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 현재까지 구성된 내용을 바탕으로 검증을 수행합니다.
     *
     * @param target Target object to validate | 검증 대상 객체
     * @return True if all rules pass, false otherwise | 모든 규칙을 통과하면 true, 아니면 false
     */
    public boolean validate(T target) {
        return validator.validate(target);
    }

    /**
     * Performs validation and passes errors to a handler.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 현재까지 구성된 내용을 바탕으로 검증을 수행하고, 발생한 에러를 핸들러로 전달합니다.
     *
     * @param target Target object to validate | 검증 대상 객체
     * @param h      Error handler to be invoked | 에러 발생 시 호출될 핸들러
     * @return True if all rules pass, false otherwise | 모든 규칙을 통과하면 true, 아니면 false
     */
    public boolean validate(T target, java.util.function.Consumer<S2Validator.S2ValidationError> h) {
        return validator.validate(target, h);
    }

    /**
     * Completes field configuration and returns to the validator builder.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 필드 설정을 마치고 다시 검증기 빌더로 돌아갑니다.
     *
     * @return The parent S2Validator object | S2Validator 객체
     */
    public S2Validator<T> build() {
        // 체인의 build() 와 같이 봉인한다(이전에는 봉인하지 않은 검증기를 돌려줌)
        validator.seal();
        return validator;
    }

    /**
     * Wrapper for custom validation logic provided via lambdas (Server-Only).
     * <p>
     * Uses {@link BiPredicate} to allow inspection of both the individual field value
     * and the root object (for cross-field dependency checks).
     * </p>
     * <p>
     * <b>Notice:</b> Custom rules execute exclusively on the server side (Java JVM) and are
     * NOT serialized to client-side JavaScript (s2.validator.js).
     * </p>
     * <p>
     * <b>Why server-only (intended design):</b> custom rules typically need server state (e.g. duplicate-ID or
     * stock checks against a database). There is deliberately no remote/async client rule that calls the server from
     * the browser:
     * </p>
     * <ul>
     * <li>Correctness gains nothing: the server validates on submit anyway and is the final authority; its errors
     * return to the form through {@code BindingResult}.</li>
     * <li>The only gain is showing the error before submit, which an application can add with its own {@code fetch}
     * where it matters.</li>
     * <li>A built-in remote rule would have to own an endpoint contract, debouncing, out-of-order responses and
     * information exposure (e.g. revealing which accounts exist).</li>
     * </ul>
     * <p>
     * Rules that the browser can evaluate on its own belong in built-in rules or {@link S2RuleType#REGEX}, which run on
     * both sides.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 람다식으로 제공된 사용자 정의 검증 로직을 관리하는 래퍼 클래스입니다 (서버 전용).
     * <p>
     * {@link BiPredicate}를 사용하여 개별 필드 값뿐만 아니라 전체 루트 객체를 인자로 받아
     * 필드 간 상관관계 검증(Cross-field validation)을 수행할 수 있습니다.
     * </p>
     * <p>
     * <b>⚠️ 클라이언트 직렬화 제외 안내:</b><br>
     * 이 클래스로 정의된 람다 검증 규칙은 클라이언트(JavaScript)로 전송되지 않으며,
     * 오직 서버 사이드 검증 시에만 동작합니다.
     * </p>
     * <p>
     * <b>서버 전용인 이유 (의도된 설계):</b> 커스텀 규칙은 보통 서버 상태가 필요합니다(예: DB 로 아이디 중복·재고 확인). 브라우저에서
     * 서버를 호출하는 원격·비동기 클라이언트 규칙은 의도적으로 두지 않습니다.
     * </p>
     * <ul>
     * <li>정확성 면에서 얻는 것이 없습니다. 제출 시 서버가 어차피 검증하는 최종 판정자이며, 그 오류는 {@code BindingResult}로 폼에
     * 돌아옵니다.</li>
     * <li>얻는 것은 제출 전에 오류를 미리 보여 주는 것뿐이며, 필요한 곳에서 애플리케이션이 직접 {@code fetch}로 추가할 수 있습니다.</li>
     * <li>내장 원격 규칙은 엔드포인트 규약, 디바운스, 응답 순서 뒤바뀜, 정보 노출(어떤 계정이 있는지 드러남)까지 떠안아야 합니다.</li>
     * </ul>
     * <p>
     * 브라우저가 스스로 판정할 수 있는 규칙은 양쪽에서 실행되는 내장 규칙이나 {@link S2RuleType#REGEX}로 정의하십시오.
     * </p>
     */
    public static class S2CustomRule<V, T> implements S2RuleMessageStep {

        private final BiPredicate<V, T> logic;
        /** * 로케일 언어별 에러 메시지 템플릿 맵 */
        private final Map<String, String> messageTemplates = new HashMap<>();
        /** 에러 메시지 프로퍼티 키 */
        private String errorMessageKey;
        /** 검증 대상 필드 식별자 */
        private String fieldName;
        /** 빈 값(null/empty)인 경우에도 람다 검증을 실행할지 여부 */
        private boolean includeEmpty = false;

        public void setIncludeEmpty(boolean includeEmpty) {
            this.includeEmpty = includeEmpty;
        }

        public boolean isIncludeEmpty() {
            return includeEmpty;
        }

        public String getFieldName() {
            return fieldName;
        }

        public void setFieldName(String fieldName) {
            this.fieldName = fieldName;
        }

        @Override
        public S2RuleMessageStep includeEmpty() {
            this.includeEmpty = true;
            return this;
        }

        /**
         * Custom check constructor.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 커스텀 체크 생성자입니다.
         *
         * @param logic Validation logic | 검증 로직
         */
        public S2CustomRule(BiPredicate<V, T> logic) {
            this(logic, null, null);
        }

        /**
         * Custom check constructor with message key.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 커스텀 체크 생성자입니다.
         *
         * @param logic           Validation logic | 검증 로직
         * @param errorMessageKey Error message property key | 에러 메시지 프로퍼티 키
         */
        public S2CustomRule(BiPredicate<V, T> logic, String errorMessageKey) {
            this(logic, errorMessageKey, null);
        }

        /**
         * Custom check constructor with message key and field name.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 커스텀 체크 생성자입니다.
         *
         * @param logic           Validation logic | 검증 로직
         * @param errorMessageKey Error message property key | 에러 메시지 프로퍼티 키
         * @param fieldName       Target field name | 검증 대상 필드명
         */
        public S2CustomRule(BiPredicate<V, T> logic, String errorMessageKey, String fieldName) {
            this.logic = logic;
            this.errorMessageKey = errorMessageKey;
            this.fieldName = fieldName;
            this.origin = logic != null ? logic.getClass() : null;
        }

        /**
         * Class of the lambda that defined this rule; one class per definition site, stable across rebuilt validators.
         * Used to log the "server-only" notice once per definition site. | 이 규칙을 정의한 람다의 클래스. 정의 위치마다 하나이며
         * 검증기를 다시 만들어도 같음. "서버 전용" 안내를 정의 위치당 한 번만 기록하는 데 사용
         */
        Class<?> origin;

        /**
         * Implementation of {@link S2RuleMessageStep} to record templates.
         *
         * @param language Targeted language code
         * @param template Template string (e.g., "{0} is invalid")
         * @return This rule instance
         */
        @Override
        public S2RuleMessageStep storeMessage(String language, String template) {
            if (language != null && !language.isBlank() && template != null) {
                this.messageTemplates.put(language, template);
            }
            return this;
        }

        /**
         * Executes the custom validation logic.
         * <p>
         * If the value is {@code null} or empty (via {@link S2Util#isEmpty(Object)}),
         * custom validation is skipped and treated as valid ({@code true}). This aligns
         * with {@link S2Rule} conventions, preventing {@link NullPointerException}
         * when chained with {@link S2RuleType#REQUIRED}.
         * </p>
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 제공된 람다 로직을 사용하여 유효성 검증을 수행합니다.
         * <p>
         * 값이 {@code null}이거나 비어 있는 경우({@link S2Util#isEmpty(Object)}),
         * {@link S2Rule}과 동일한 단락(Short-circuit) 정책에 따라 사용자 람다를 호출하지 않고
         * 유효({@code true})한 것으로 처리합니다. 이를 통해 {@link S2RuleType#REQUIRED}와 함께
         * 체이닝되었을 때 {@link NullPointerException}이 발생하는 것을 방지합니다.
         * </p>
         *
         * @param value  The individual field value | 개별 필드 값
         * @param target The root target object | 루트 대상 객체
         * @return {@code true} if valid | 유효한 경우 true
         */
        @SuppressWarnings("unchecked")
        public boolean isValid(Object value, Object target) {
            if (!includeEmpty && S2Util.isEmpty(value)) {
                return true;
            }
            try {
                V castValue = (V) value;
                T castTarget = (T) target;
                return logic.test(castValue, castTarget);
            } catch (ClassCastException e) {
                if (S2Util.isKorean()) {
                    logger.warn(
                            "커스텀 검증 중 타입 캐스팅 실패. valueType: {}, targetType: {}",
                            value != null ? value.getClass().getName() : "null",
                            target != null ? target.getClass().getName() : "null");
                } else {
                    logger.warn(
                            "Type casting failure during custom validation. valueType: {}, targetType: {}",
                            value != null ? value.getClass().getName() : "null",
                            target != null ? target.getClass().getName() : "null");
                }
                return false;
            } catch (S2RuleExecutionException e) {
                throw e;
            } catch (RuntimeException e) {
                throw new S2RuleExecutionException(fieldName, e);
            }
        }

        /**
         * Checks if the value is invalid according to this custom rule.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 이 커스텀 규칙에 따라 값이 유효하지 않은지 확인합니다.
         *
         * @param value  The individual field value | 개별 필드 값
         * @param target The root target object | 루트 대상 객체
         * @return True if invalid | 유효하지 않으면 true
         */
        public boolean isInvalid(Object value, Object target) {
            return !isValid(value, target);
        }

        /**
         * Resolves the localized error message template for this custom rule.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 이 커스텀 규칙에 대한 현지화된 에러 메시지 템플릿을 해석합니다.
         *
         * @param locale Current user locale | 현재 사용자 로케일
         * @return Resolved message template | 해석된 메시지 템플릿
         */
        public String getErrorMessageTemplate(Locale locale) {
            Locale effective = locale != null ? locale : S2Validator.getDefaultLocale();
            return S2Validator.findMessage(errorMessageKey, effective)
                    .orElseGet(() -> {
                        String template = messageTemplates.get(effective.getLanguage());
                        if (template == null || template.isBlank()) {
                            template = messageTemplates.get(S2Rule.ANY_LANGUAGE);
                        }
                        if (template == null || template.isBlank()) {
                            template = messageTemplates.get(S2Validator.getDefaultLocale().getLanguage());
                        }
                        return template;
                    });
        }

        /**
         * Returns the error message property key.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 에러 메시지 프로퍼티 키를 반환합니다.
         *
         * @return Error message property key | 에러 메시지 프로퍼티 키
         */
        public String getErrorMessageKey() {
            return errorMessageKey;
        }

    }

}
