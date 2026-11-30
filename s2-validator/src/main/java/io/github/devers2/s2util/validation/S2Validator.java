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
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Predicate;

import io.github.devers2.s2util.core.S2Util;
import io.github.devers2.s2util.json.S2JsonUtil;
import io.github.devers2.s2util.exception.S2RuntimeException;
import io.github.devers2.s2util.message.S2ResourceBundle;
import io.github.devers2.s2util.validation.S2Field.S2CustomRule;
import com.google.errorprone.annotations.CheckReturnValue;

/**
 * Fluent Validation Engine for the S2Util library.
 * <p>
 * This class provides a type-safe, declarative way to perform data validation without
 * dependency on heavy frameworks like Bean Validation (JSR-303/380). It supports
 * complex object graphs, collection iteration, and conditional validation rules.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * S2Util 라이브러리의 유연한 선언적 유효성 검증 엔진입니다.
 * <p>
 * Bean Validation(JSR-303/380)과 같은 무거운 프레임워크에 의존하지 않고, 순수 자바의 타입 안정성을
 * 활용하여 데이터를 검증할 수 있는 인터페이스를 제공합니다. 복잡한 객체 그래프 탐색, 컬렉션 반복 검증,
 * 조건부 검증 등 엔터프라이즈 환경에서 필요한 다양한 시나리오를 지원합니다.
 * </p>
 *
 * <ul>
 * <li><b>플러그인 적용 (build.gradle):</b>
 *
 * <pre>{@code
 *  plugins {
 *      id 'io.github.devers2.validator' version '2.1.0' // 버전은 상황에 맞게 설정
 *  }
 *     }</pre>
 *
 * </li>
 * <li><b>기본 동작:</b> 플러그인이 적용된 프로젝트에서는 {@code ./gradlew build}, {@code compileJava} 등 Gradle 태스크 실행 시 자동으로 검증이 수행된다.</li>
 * <li><b>IDE 환경 설정 (필요시):</b> IDE의 'Run' 버튼으로 직접 실행 시 Gradle 빌드 사이클을 우회하는 경우가 있으며, 이 경우 검증이 누락될 수 있다. 이를 방지하기 위해 다음 설정을 권장한다.
 * <ul>
 * <li><b>VS Code:</b> {@code .vscode/launch.json}에 {@code "preLaunchTask": "classes"}를 추가하고,
 * {@code .vscode/tasks.json}에 에러 자동 노출 작업을 정의한다.
 *
 * <pre>{@code
 *  // 1. launch.json 예시
 *  {
 *    "configurations": [{
 *      "name": "www",
 *      "mainClass": "com.example.Application",
 *      "preLaunchTask": "classes" // 핵심 설정
 *    }]
 *  }
 *
 *  // 2. tasks.json 예시
 *  {
 *    "version": "2.0.0",
 *    "tasks": [{
 *      "label": "classes",
 *      "type": "shell",
 *      "command": "./gradlew",
 *      "args": ["classes"],
 *      "problemMatcher": ["$gradle"],
 *      "presentation": { "reveal": "always", "focus": true, "clear": true }
 *    }]
 *  }
 *       }</pre>
 *
 * </li>
 * <li><b>IntelliJ IDEA:</b> {@code Settings > Build, Execution, Deployment > Build Tools > Gradle} 메뉴에서 <b>Build and run using</b>을 <b>Gradle</b>로 변경한다.</li>
 * </ul>
 * </li>
 * </ul>
 *
 * <h3>Key Features (주요 기능)</h3>
 * <ul>
 * <li><b>Fluent API:</b> Construct validation rules using a readable, chainable syntax
 * ({@code .field().rule().ko()}).</li>
 * <li><b>Static Analysis Support:</b> Integrates with {@code s2-validator-plugin} to verify
 * field names at compile-time, preventing runtime {@code NoSuchFieldException}.</li>
 * <li><b>Thread Safety:</b> Completed {@link S2Validator} instances are thread-safe and can
 * be cached and reused across multiple threads.</li>
 * <li><b>Multi-language Messages:</b> Deep integration with {@link java.util.ResourceBundle}
 * for automated error message translation and localization.</li>
 * </ul>
 *
 * <h3>Usage Modes (사용 모드)</h3>
 * <ul>
 * <li><b>Immediate ({@link #of(Object)}):</b> Quick validation of a specific object instance.</li>
 * <li><b>Blueprint ({@link #builder()}):</b> Define reusable validation logic; the same instance validates on the
 * server and exports its rules to the browser via {@link #getRulesJson()}.</li>
 * <li><b>Single ({@link #check(Object)}):</b> Ad-hoc validation for individual variables.</li>
 * </ul>
 *
 * @param <T> The type of the object to be validated
 * @author devers2
 * @version 1.5
 * @since 1.0
 */
public class S2Validator<T> {

    /**
     * Default base name for the resource bundle used globally for validation messages.
     * <p>
     * When configured, this bundle is prioritized over {@link S2RuleType}'s internal messages
     * and individual messages defined in {@code S2CustomRule}.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 시스템 전역에서 공통으로 참조할 메시지 번들(ResourceBundle)의 기본 이름입니다.
     * <p>
     * 설정 시 {@link S2RuleType}의 내장 메시지는 물론, {@code S2CustomRule}에 설정된
     * 개별 메시지보다도 우선하여 참조됩니다.
     * </p>
     */
    private static volatile String validationBundle;
    /** Default system-wide locale (defaults to {@link Locale#getDefault()}) */
    private static volatile Locale defaultLocale = Locale.getDefault();

    /** List of field validation configurations (immutable once built) */
    private volatile List<S2Field<T>> fields = new ArrayList<>();
    /** Whether {@code build()} has been called; the validator can no longer be changed */
    private volatile boolean built;
    /** Whether to throw {@link S2RuntimeException} immediately on first failure */
    private boolean failFastWithException = true;

    private S2Validator() {
        this(true);
    }

    /**
     * Private constructor for internal builder use.
     *
     * @param failFastWithException Whether validation should throw exceptions on failure
     */
    private S2Validator(boolean failFastWithException) {
        this.failFastWithException = failFastWithException;
    }

    /**
     * Starts an immediate validation chain for the given target object.
     * <p>
     * Use this mode when you want to execute validation once for a specific instance
     * without creating a reusable validator.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 지정된 대상 객체에 대해 즉각적인 검증 체인을 시작합니다.
     * <p>
     * 재사용 가능한 검증기 생성 없이, 특정 인스턴스에 대해 1회성 검증을 수행할 때 사용합니다.
     * </p>
     *
     * @param <T>    The type of the target object | 대상 객체의 타입
     * @param target The object to validate | 검증 대상 객체
     * @return A fluent step to define fields and rules | 필드와 규칙을 정의할 수 있는 Fluent API 단계
     * @apiNote
     *
     *          <pre>{@code
     * // Example 1: Basic validation with error handler
     * Map<String, Object> userData = new HashMap<>();
     * userData.put("userId", "admin");
     * userData.put("age", 20);
     * userData.put("email", "test@s2.kr");
     *
     * List<S2ValidationError> errors = new ArrayList<>();
     *
     * S2Validator.of(userData)
     *     .field("userId", "아이디").rule(S2RuleType.REQUIRED)
     *     .field("age", "나이").rule(S2RuleType.MIN_VALUE, 19)
     *     .field("email", "이메일").rule(S2RuleType.EMAIL)
     *     .validate(errors::add, Locale.KOREAN);
     *
     * if (!errors.isEmpty()) {
     *     errors.forEach(err -> System.out.println(err.defaultMessage()));
     * }
     *
     * // Example 2: Throw exception on failure
     * try {
     *     S2Validator.of(userData)
     *         .field("userId", "아이디").rule(S2RuleType.REQUIRED)
     *         .field("email", "이메일").rule(S2RuleType.EMAIL)
     *         .validate();  // Throws S2RuntimeException if validation fails
     * } catch (S2RuntimeException e) {
     *     System.err.println("검증 실패: " + e.getMessage());
     * }
     *
     * // Example 3: Cross-field validation
     * Map<String, Object> passwordData = new HashMap<>();
     * passwordData.put("password", "secret123");
     * passwordData.put("confirmPw", "secret123");
     *
     * S2Validator.of(passwordData)
     *     .field("confirmPw", "비밀번호 확인")
     *         .rule(S2RuleType.REQUIRED)
     *         .rule((value, target) -> {
     *             String password = S2Util.getValue(target, "password", "");
     *             return password.equals(value);
     *         })
     *         .ko("{0|은} 원본 비밀번호와 일치해야 합니다.")
     *     .validate();
     * }</pre>
     */
    @CheckReturnValue
    public static <T> S2FieldStep.ValidateStartStep<T> of(T target) {
        return new S2ValidateChain<>(new S2Validator<>(), target);
    }

    /**
     * Starts an immediate validation chain for the given target object with custom fail-fast behavior.
     * <p>
     * <b>Sequence:</b> {@code field() -> rule() -> ko()/en()}
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * [즉시 검증 모드] 검증 대상 객체(target)를 지정하여 검증 체인을 시작합니다.
     * <br>
     * <b>순서:</b> {@code field() -> rule() -> ko()/en()}
     *
     * @param <T>                   The type of the target object
     * @param target                The object to validate
     * @param failFastWithException If true, failure throws an exception; if false, returns boolean
     * @return A fluent step to define fields and rules
     */
    @CheckReturnValue
    public static <T> S2FieldStep.ValidateStartStep<T> of(T target, boolean failFastWithException) {
        return new S2ValidateChain<>(new S2Validator<>(failFastWithException), target);
    }

    /**
     * Starts a builder chain to define a reusable {@link S2Validator}.
     * <p>
     * Use this mode to define a "Blueprint" of validation logic. The resulting validator can be reused (keep it in a
     * field or Spring bean) and exports its rules to the browser via {@link #getRulesJson()}.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 재사용 가능한 {@link S2Validator}를 정의하기 위한 빌더 체인을 시작합니다.
     * <p>
     * 검증 로직의 '설계도(Blueprint)'를 정의할 때 사용하며, 생성된 인스턴스는 필드나 Spring 빈에 두고 재사용할 수 있고
     * {@link #getRulesJson()}으로 브라우저용 규칙을 내보냅니다.
     * </p>
     *
     * @param <T> The type of the object this validator will handle | 이 검증기가 처리할 객체의 타입
     * @return A fluent step to construct the validator blueprint | 검증기 설계도를 구성할 Fluent API 단계
     * @apiNote
     *
     *          <pre>{@code
     * // Example 1: Define a reusable validator blueprint
     * S2Validator<UserDTO> userValidator = S2Validator.<UserDTO>builder()
     *     .field("userId", "아이디").rule(S2RuleType.REQUIRED)
     *         .rule(S2RuleType.MIN_LENGTH, 4).ko("{0|은} 최소 {1}자 이상이어야 합니다.")
     *     .field("userPw", "비밀번호").rule(S2RuleType.MIN_LENGTH, 8)
     *     .field("email", "이메일").rule(S2RuleType.EMAIL)
     *     .build();
     *
     * // Later: Reuse the validator for multiple instances
     * UserDTO user1 = new UserDTO();
     * user1.setUserId("admin");
     * user1.setUserPw("password123");
     * user1.setEmail("admin@s2.kr");
     *
     * userValidator.validate(user1);  // Validates user1
     *
     * UserDTO user2 = new UserDTO();
     * user2.setUserId("test");
     * userValidator.validate(user2);  // Reuses the same validator for user2
     *
     * // Example 2: Complex rules with conditional validation
     * S2Validator<Map<String, Object>> complexValidator = S2Validator.builder()
     *     .field("userType", "사용자 타입").rule(S2RuleType.REQUIRED)
     *     .field("adminId", "관리자 ID")
     *         .when("userType", "ADMIN")  // Only validate when userType is ADMIN
     *         .rule(S2RuleType.REQUIRED)
     *         .rule((String v) -> v.startsWith("ADM-"))
     *         .ko("{0|은} 'ADM-'로 시작해야 합니다.")
     *     .build();
     *
     * // Example 3: Keep a validator for reuse (field or Spring bean) and bind it in a controller
     * private final S2Validator<UserDTO> joinValidator = S2Validator.<UserDTO>builder()
     *     .field("userId", "아이디").rule(S2RuleType.REQUIRED)
     *     .field("email", "이메일").rule(S2RuleType.EMAIL)
     *     .build();
     * S2BindValidator.bind(joinValidator).validate(user, bindingResult);
     * }</pre>
     */
    @CheckReturnValue
    public static <T> S2FieldStep.BuilderStartStep<T> builder() {
        return new S2BuilderChain<>(new S2Validator<>());
    }

    /**
     * Validates a single value without throwing an exception.
     * <p>
     * Primarily used for simple boolean checks where a simple {@code true/false}
     * result is sufficient.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 개별 변수나 값을 예외 발생 없이 검증하며, 결과를 {@code boolean}으로 반환합니다.
     * <p>
     * 단순 논리 체크 등 결과의 참/거짓 여부만 필요할 때 유용합니다.
     * </p>
     *
     * @param <T>   The type of the value | 값의 타입
     * @param value The value to check | 검증할 값
     * @return A rule definition step | 규칙 정의 단계
     * @apiNote
     *
     *          <pre>{@code
     * // Example 1: Basic value check (returns boolean)
     * String email = "test@s2.kr";
     * boolean isValidEmail = S2Validator.check(email)
     *     .rule(S2RuleType.EMAIL)
     *     .validate();
     *
     * if (isValidEmail) {
     *     System.out.println("유효한 이메일");
     * } else {
     *     System.out.println("유효하지 않은 이메일");
     * }
     *
     * // Example 2: Chaining multiple rules
     * String password = "pass123";
     * boolean isValidPassword = S2Validator.check(password)
     *     .rule(S2RuleType.MIN_LENGTH, 8)
     *     .rule(S2RuleType.REGEX, "^[a-zA-Z0-9]+$")
     *     .validate();
     *
     * // Example 3: Custom predicate rule
     * Integer age = 25;
     * boolean isAdult = S2Validator.check(age)
     *     .rule((Integer value) -> value >= 19)
     *     .validate();
     *
     * // Example 4: Quick inline validation
     * if (S2Validator.check(userId).rule(S2RuleType.REQUIRED).validate()) {
     *     // Process with valid userId
     * }
     * }</pre>
     */
    @CheckReturnValue
    public static <T> S2RuleStep.SimpleCheckRuleStep<T> check(T value) {
        // failFastWithException = false (Boolean Mode)
        S2Validator<java.util.Map<String, Object>> validator = new S2Validator<>(false);
        java.util.Map<String, Object> wrapper = new java.util.HashMap<>();
        wrapper.put("value", value);

        // 라벨 없이 "value" 키로 초기화
        return new S2ValueChain<>(validator, wrapper, "value", null);
    }

    /**
     * [단일 값 검증 모드 - 예외 발생]
     * <p>
     * 객체나 Map이 아닌 단일 값을 검증하며, 실패 시 지정된 라벨을 사용하여 S2RuntimeException을 던진다.
     * 라벨이 있으므로 에러 메시지 커스터마이징(ko/en)이 가능하다.
     * </p>
     * <br>
     * <b>순서:</b> check(value, label) -> rule() -> ko()/en() -> validate() (throws Exception)
     *
     * @param value 검증 대상 값
     * @param label 에러 메시지에 사용할 라벨
     * @return LabeledCheckRuleStep (메시지 설정 가능)
     */
    @CheckReturnValue
    public static <T> S2RuleStep.LabeledCheckRuleStep<T> check(T value, String label) {
        // failFastWithException = true (Exception Mode)
        S2Validator<java.util.Map<String, Object>> validator = new S2Validator<>(true);
        java.util.Map<String, Object> wrapper = new java.util.HashMap<>();
        wrapper.put("value", value);

        // 라벨 지정하여 초기화
        return new S2ValueChain<>(validator, wrapper, "value", label);
    }

    /**
     * Implementation of {@link S2RuleStep.LabeledCheckRuleStep} for <b>Labeled Check Mode</b>.
     * <p>
     * Wraps a single value into a temporary Map to leverage the field-based validation logic.
     * This allow developers to use the same fluent API for individual variables or
     * map entries without creating a full domain model.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * [단일 값 검증 모드 - 라벨 포함]에 대한 구현체입니다.
     * <p>
     * 단일 값을 임시 Map 객체로 감싸 필드 기반 검증 엔진을 동일하게 활용할 수 있도록 설계되었습니다.
     * 이를 통해 전체 도메인 모델 생성 없이 개별 변수나 맵 엔트리에 대해 동일한 Fluent API를 사용할 수 있습니다.
     * </p>
     *
     * @param <T> The value type | 검증 대상 값의 타입
     */
    public static class S2ValueChain<T> extends AbstractChain<java.util.Map<String, Object>>
            implements S2RuleStep.LabeledCheckRuleStep<T> {

        private final java.util.Map<String, Object> targetWithWrapper;
        private final String label;

        private S2ValueChain(S2Validator<java.util.Map<String, Object>> validator,
                java.util.Map<String, Object> targetWithWrapper, String valueKey, String label) {
            super(validator);
            this.targetWithWrapper = targetWithWrapper;
            this.label = label;
            // 생성 즉시 필드(값 자체)를 선택한 상태로 만듦
            doField(valueKey, label);
        }

        // --- Rule Step ---
        @Override
        public S2ValueChain<T> rule(S2RuleType type) {
            return (S2ValueChain<T>) rule(type, null, null);
        }

        @Override
        public S2ValueChain<T> rule(S2RuleType type, Object value) {
            return (S2ValueChain<T>) rule(type, value, null);
        }

        @Override
        public S2ValueChain<T> rule(S2RuleType type, Object value, String errorMessageKey) {
            doRule(type, value, errorMessageKey);
            return this;
        }

        @Override
        public <V> S2ValueChain<T> rule(Predicate<V> logic) {
            return (S2ValueChain<T>) rule(logic, null);
        }

        @Override
        public <V> S2ValueChain<T> rule(Predicate<V> logic, String errorMessageKey) {
            doCustomRule(logic, errorMessageKey);
            return this;
        }

        // --- Message Step ---
        @Override
        public S2ValueChain<T> storeMessage(String lang, String template) {
            ensureField();
            currentField.storeMessage(lang, template);
            return this;
        }

        @Override
        public S2ValueChain<T> ko(String msg) {
            doMessage(msg, Locale.KOREAN);
            return this;
        }

        @Override
        public S2ValueChain<T> en(String msg) {
            doMessage(msg, Locale.ENGLISH);
            return this;
        }

        @Override
        public S2ValueChain<T> message(String msg, Locale loc) {
            doMessage(msg, loc);
            return this;
        }

        @Override
        public S2ValueChain<T> message(String msg) {
            doMessage(msg, null);
            return this;
        }

        // --- includeEmpty ---
        @Override
        public S2ValueChain<T> includeEmpty() {
            ensureField();
            currentField.includeEmpty();
            return this;
        }

        // --- Terminal ---
        @Override
        public boolean validate() {
            return validate(null);
        }

        @Override
        public boolean validate(Locale locale) {
            if (label == null || label.isBlank()) {
                return new Runner<>(validator).run(targetWithWrapper, null, locale);
            }
            // Report the label instead of the internal wrapper key "value" | 내부 감싸기 키 "value" 대신 라벨로 보고
            try {
                return new Runner<>(validator).run(targetWithWrapper, null, locale);
            } catch (S2ValidationException e) {
                throw new S2ValidationException(label, e.getErrorCode(), e.getMessage());
            } catch (S2RuleExecutionException e) {
                throw new S2RuleExecutionException(label, e.getCause());
            }
        }
    }

    /**
     * Common chain logic using the Adapter Pattern.
     * <p>
     * Connects {@link S2Validator} and {@link S2Field} operations while managing the
     * currently selected field state for fluent chaining.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 어댑터 패턴(Adapter Pattern)을 활용한 공용 체인 로직입니다.
     * <p>
     * S2Validator와 S2Field의 유기적인 기능 연결을 담당하며, 현재 선택된 필드(currentField) 상태를
     * 관리하여 Fluent API 체이닝을 지원합니다.
     * </p>
     *
     * @param <T> The target object type
     */
    abstract static class AbstractChain<T> {
        protected final S2Validator<T> validator;
        protected S2Field<T> currentField;

        protected AbstractChain(S2Validator<T> validator) {
            this.validator = validator;
        }

        /**
         * Selects or initializes a field to be validated.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 검증 대상을 선택하거나 필드를 초기화합니다.
         *
         * @param name  Field name or logical key | 필드명 또는 논리적 키
         * @param label Human-readable label for error messages | 에러 메시지에 사용될 필드 라벨
         */
        protected void doField(Object name, String label) {
            validator.ensureNotBuilt();
            this.currentField = new S2Field<>(validator, name, label);
            validator.fields.add(this.currentField);
        }

        protected void doRule(S2RuleType type, Object value, String errorMessageKey) {
            ensureField();
            currentField.rule(type, value, errorMessageKey);
        }

        protected void doCustomRule(Predicate<?> logic, String errorMessageKey) {
            ensureField();
            currentField.rule(logic, errorMessageKey);
        }

        protected void doCustomCrossRule(BiPredicate<?, T> logic, String errorMessageKey) {
            ensureField();
            currentField.rule(logic, errorMessageKey);
        }

        protected void doMessage(String template, Locale locale) {
            ensureField();
            currentField.message(template, locale);
        }

        protected void doWhen(Object fieldName, Object value) {
            ensureField();
            currentField.when(fieldName, value);
        }

        protected void doAnd(Object fieldName, Object value) {
            ensureField();
            currentField.and(fieldName, value);
        }

        // A null operator keeps when(field, null) meaning "empty": Java resolves the null literal to the operator overload. | null 연산자는 when(field, null)의 "빈 값" 의미를 유지: Java 는 null 리터럴을 연산자 오버로드로 해석함
        protected void doWhen(Object fieldName, S2Operator operator, Object value) {
            ensureField();
            if (operator == null) {
                currentField.when(fieldName, (Object) null);
            } else {
                currentField.when(fieldName, operator, value);
            }
        }

        protected void doAnd(Object fieldName, S2Operator operator, Object value) {
            ensureField();
            if (operator == null) {
                currentField.and(fieldName, (Object) null);
            } else {
                currentField.and(fieldName, operator, value);
            }
        }

        /**
         * Ensures that a field context is active before defining rules.
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * 규칙을 정의하기 전에 필드 컨텍스트가 활성화되어 있는지 확인합니다.
         *
         * @throws IllegalStateException If called without a prior {@code field()} call | field() 호출 없이 실행된 경우 발생
         */
        protected void ensureField() {
            validator.ensureNotBuilt();
            if (currentField == null)
                throw new IllegalStateException("field() must be called first. (field()를 먼저 호출해야 합니다.)");
        }
    }

    /**
     * Implementation of start, field, and rule steps for <b>Validation Mode</b>.
     * <p>
     * Coordinates the immediate execution of validation logic for a specific object instance.
     * It manages the target object throughout the fluent chain until a terminal {@code validate()}
     * method is invoked.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * [즉시 검증 모드]에 대한 통합 구현체입니다.
     * <p>
     * 특정 객체 인스턴스에 대한 검증 로직의 즉각적인 실행을 조율합니다.
     * Fluent 체인 전체에서 대상 객체를 관리하며, 최종 단계인 {@code validate()} 메서드가 호출될 때
     * 실제 검증을 수행합니다.
     * </p>
     *
     * @param <T> The target object type | 검증 대상 객체의 타입
     */
    public static class S2ValidateChain<T> extends AbstractChain<T> implements S2FieldStep.ValidateStartStep<T>,
            S2RuleStep.ValidateRuleStep<T>, S2ConditionStep.ValidateConditionStep<T> {

        private final T target;

        private S2ValidateChain(S2Validator<T> validator, T target) {
            super(validator);
            this.target = target;
        }

        // --- Field Step ---
        @Override
        public S2RuleStep.ValidateRuleStep<T> field(Object name, String label) {
            doField(name, label);
            return this;
        }

        // --- Rule Step ---
        @Override
        public S2RuleStep.ValidateRuleStep<T> rule(S2RuleType type) {
            return rule(type, null, null);
        }

        @Override
        public S2RuleStep.ValidateRuleStep<T> rule(S2RuleType type, Object value) {
            return rule(type, value, null);
        }

        @Override
        public S2RuleStep.ValidateRuleStep<T> rule(S2RuleType type, Object value, String errorMessageKey) {
            doRule(type, value, errorMessageKey);
            return this;
        }

        @Override
        public <V> S2RuleStep.ValidateRuleStep<T> rule(Predicate<V> logic) {
            return rule(logic, null);
        }

        @Override
        public <V> S2RuleStep.ValidateRuleStep<T> rule(Predicate<V> logic, String errorMessageKey) {
            doCustomRule(logic, errorMessageKey);
            return this;
        }

        @Override
        public <V> S2RuleStep.ValidateRuleStep<T> rule(BiPredicate<V, T> logic) {
            return rule(logic, null);
        }

        @Override
        public <V> S2RuleStep.ValidateRuleStep<T> rule(BiPredicate<V, T> logic, String errorMessageKey) {
            doCustomCrossRule(logic, errorMessageKey);
            return this;
        }

        @Override
        public S2ConditionStep.ValidateConditionStep<T> when(Object fieldName, Object value) {
            doWhen(fieldName, value);
            return this;
        }

        @Override
        public S2ConditionStep.ValidateConditionStep<T> and(Object fieldName, Object value) {
            doAnd(fieldName, value);
            return this;
        }

        @Override
        public S2ConditionStep.ValidateConditionStep<T> when(Object fieldName, S2Operator operator, Object value) {
            doWhen(fieldName, operator, value);
            return this;
        }

        @Override
        public S2ConditionStep.ValidateConditionStep<T> when(Object fieldName, S2Operator operator) {
            doWhen(fieldName, operator, null);
            return this;
        }

        @Override
        public S2ConditionStep.ValidateConditionStep<T> and(Object fieldName, S2Operator operator, Object value) {
            doAnd(fieldName, operator, value);
            return this;
        }

        @Override
        public S2ConditionStep.ValidateConditionStep<T> and(Object fieldName, S2Operator operator) {
            doAnd(fieldName, operator, null);
            return this;
        }

        @Override
        public S2RuleStep.ValidateRuleStep<T> storeMessage(String lang, String template) {
            ensureField();
            currentField.storeMessage(lang, template);
            return this;
        }

        // --- Message Step ---
        @Override
        public S2RuleStep.ValidateRuleStep<T> ko(String msg) {
            doMessage(msg, Locale.KOREAN);
            return this;
        }

        @Override
        public S2RuleStep.ValidateRuleStep<T> en(String msg) {
            doMessage(msg, Locale.ENGLISH);
            return this;
        }

        @Override
        public S2RuleStep.ValidateRuleStep<T> message(String msg, Locale loc) {
            doMessage(msg, loc);
            return this;
        }

        @Override
        public S2RuleStep.ValidateRuleStep<T> message(String msg) {
            doMessage(msg, null);
            return this;
        }

        // --- includeEmpty ---
        @Override
        public S2RuleStep.ValidateRuleStep<T> includeEmpty() {
            ensureField();
            currentField.includeEmpty();
            return this;
        }

        @Override
        public S2FieldStep.ValidateFieldStep<T> field(Object name) {
            return field(name, null);
        }

        // --- Terminal ---
        @Override
        public boolean validate() {
            return validate(null, null);
        }

        @Override
        public boolean validate(Consumer<S2ValidationError> handler) {
            return new Runner<>(validator).run(target, handler, null);
        }

        @Override
        public boolean validate(Locale locale) {
            return new Runner<>(validator).run(target, null, locale);
        }

        @Override
        public boolean validate(Consumer<S2ValidationError> handler, Locale locale) {
            return new Runner<>(validator).run(target, handler, locale);
        }
    }

    /**
     * Implementation of start, field, and rule steps for <b>Builder Mode</b>.
     * <p>
     * Defines a reusable template (blueprint) for validation logic. The resulting
     * {@link S2Validator} instance can be applied to different object instances later,
     * providing high performance for high-concurrency environments.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * [빌더 모드]에 대한 통합 구현체입니다.
     * <p>
     * 유효성 검증 로직을 위한 재사용 가능한 템플릿(설계도)을 정의합니다. 결과물인
     * {@link S2Validator} 인스턴스는 이후 서로 다른 객체들에 반복 적용될 수 있으며,
     * 고동시성(High Concurrency) 환경에서 우수한 성능을 제공합니다.
     * </p>
     *
     * @param <T> The target object type | 검증 대상 객체의 타입
     */
    public static class S2BuilderChain<T> extends AbstractChain<T> implements S2FieldStep.BuilderStartStep<T>,
            S2RuleStep.BuilderRuleStep<T>, S2ConditionStep.BuilderConditionStep<T> {

        private S2BuilderChain(S2Validator<T> validator) {
            super(validator);
        }

        // --- Field Step ---
        @Override
        public S2RuleStep.BuilderRuleStep<T> field(Object name, String label) {
            doField(name, label);
            return this;
        }

        // --- Rule Step ---
        @Override
        public S2RuleStep.BuilderRuleStep<T> rule(S2RuleType type) {
            return rule(type, null, null);
        }

        @Override
        public S2RuleStep.BuilderRuleStep<T> rule(S2RuleType type, Object value) {
            return rule(type, value, null);
        }

        @Override
        public S2RuleStep.BuilderRuleStep<T> rule(S2RuleType type, Object value, String errorMessageKey) {
            doRule(type, value, errorMessageKey);
            return this;
        }

        @Override
        public <V> S2RuleStep.BuilderRuleStep<T> rule(Predicate<V> logic) {
            return rule(logic, null);
        }

        @Override
        public <V> S2RuleStep.BuilderRuleStep<T> rule(Predicate<V> logic, String errorMessageKey) {
            doCustomRule(logic, errorMessageKey);
            return this;
        }

        @Override
        public <V> S2RuleStep.BuilderRuleStep<T> rule(BiPredicate<V, T> logic) {
            return rule(logic, null);
        }

        @Override
        public <V> S2RuleStep.BuilderRuleStep<T> rule(BiPredicate<V, T> logic, String errorMessageKey) {
            doCustomCrossRule(logic, errorMessageKey);
            return this;
        }

        @Override
        public S2ConditionStep.BuilderConditionStep<T> when(Object fieldName, Object value) {
            doWhen(fieldName, value);
            return this;
        }

        @Override
        public S2ConditionStep.BuilderConditionStep<T> and(Object fieldName, Object value) {
            doAnd(fieldName, value);
            return this;
        }

        @Override
        public S2ConditionStep.BuilderConditionStep<T> when(Object fieldName, S2Operator operator, Object value) {
            doWhen(fieldName, operator, value);
            return this;
        }

        @Override
        public S2ConditionStep.BuilderConditionStep<T> when(Object fieldName, S2Operator operator) {
            doWhen(fieldName, operator, null);
            return this;
        }

        @Override
        public S2ConditionStep.BuilderConditionStep<T> and(Object fieldName, S2Operator operator, Object value) {
            doAnd(fieldName, operator, value);
            return this;
        }

        @Override
        public S2ConditionStep.BuilderConditionStep<T> and(Object fieldName, S2Operator operator) {
            doAnd(fieldName, operator, null);
            return this;
        }

        @Override
        public S2RuleStep.BuilderRuleStep<T> storeMessage(String lang, String template) {
            ensureField();
            currentField.storeMessage(lang, template);
            return this;
        }

        // --- Message Step ---
        @Override
        public S2RuleStep.BuilderRuleStep<T> ko(String msg) {
            doMessage(msg, Locale.KOREAN);
            return this;
        }

        @Override
        public S2RuleStep.BuilderRuleStep<T> en(String msg) {
            doMessage(msg, Locale.ENGLISH);
            return this;
        }

        @Override
        public S2RuleStep.BuilderRuleStep<T> message(String msg, Locale loc) {
            doMessage(msg, loc);
            return this;
        }

        @Override
        public S2RuleStep.BuilderRuleStep<T> message(String msg) {
            doMessage(msg, null);
            return this;
        }

        @Override
        public S2FieldStep.BuilderFieldStep<T> field(Object name) {
            return field(name, null);
        }

        // --- includeEmpty ---
        @Override
        public S2RuleStep.BuilderRuleStep<T> includeEmpty() {
            ensureField();
            currentField.includeEmpty();
            return this;
        }

        // --- Terminal ---
        @Override
        public S2Validator<T> build() {
            validator.seal();
            return validator;
        }
    }

    /**
     * Internal validation execution engine (supports recursive calls).
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 내부 검증 실행 엔진입니다 (재귀 호출 및 중첩 검증 지원).
     *
     * @param target       The object to validate
     * @param errorHandler Consumer to handle validation errors
     * @param locale       Target locale for error messages
     * @param visited      Set of already visited objects to prevent circular references
     * @param depth        Current recursion depth
     * @return True if validation passes, false otherwise
     */
    protected boolean run(T target, Consumer<S2ValidationError> errorHandler, Locale locale,
            java.util.Set<Object> visited, int depth) {
        return run(target, errorHandler, locale, visited, depth, List.of(), List.of());
    }

    /**
     * Runs this validator as a nested validator, with the outer objects used to resolve cross-field targets.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 필드 간 비교 대상을 찾을 바깥 객체들과 함께 이 검증기를 하위 검증기로 실행합니다.
     *
     * @param target       The object to validate | 검증 대상
     * @param errorHandler Error handler | 오류 처리기
     * @param locale       Locale | 로케일
     * @param visited      Visited objects (circular reference guard) | 방문한 객체 (순환 참조 방지)
     * @param depth        Current nesting depth | 현재 중첩 깊이
     * @param outerTargets    Outer objects, nearest first | 가까운 순서의 바깥 객체들
     * @param outerValidators Validators of the outer objects, same order | 바깥 객체들의 검증기, 같은 순서
     * @return {@code true} if valid | 유효하면 true
     */
    protected boolean run(T target, Consumer<S2ValidationError> errorHandler, Locale locale,
            java.util.Set<Object> visited, int depth, List<Object> outerTargets, List<S2Validator<?>> outerValidators) {
        return new Runner<>(this, outerTargets, outerValidators).run(target, errorHandler, locale, visited, depth);
    }

    // =========================================================================
    // Validation Runner (Logic Preserved)
    // =========================================================================

    /**
     * Encapsulates the runtime execution logic for validation rules.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 검증 규칙의 런타임 실행 로직을 캡슐화한 실행기 클래스입니다.
     *
     * @param <T> The target object type
     */
    public static class Runner<T> {
        private final S2Validator<T> config;

        /** Outer objects of the current target, nearest first (empty at the top level) | 현재 대상의 바깥 객체들, 가까운 순서 (최상위에서는 비어 있음) */
        private final List<Object> outerTargets;

        /** Validators of {@link #outerTargets}, same order (used for target labels) | {@link #outerTargets}의 검증기들, 같은 순서 (대상 라벨용) */
        private final List<S2Validator<?>> outerValidators;

        protected Runner(S2Validator<T> config) {
            this(config, List.of(), List.of());
        }

        protected Runner(S2Validator<T> config, List<Object> outerTargets, List<S2Validator<?>> outerValidators) {
            this.config = config;
            this.outerTargets = outerTargets != null ? outerTargets : List.of();
            this.outerValidators = outerValidators != null ? outerValidators : List.of();
        }
        /** 순환 참조 오류(NESTED·EACH 공통) */
        private S2ValidationError circularReferenceError(String fieldName, String fieldLabel, Locale locale) {
            return new S2ValidationError(fieldName, CIRCULAR_REFERENCE_KEY, new Object[] { fieldLabel },
                    systemMessage(CIRCULAR_REFERENCE_KEY, "{0}에서 순환 참조가 감지되었습니다.",
                            "Circular reference detected at {0}.", locale, fieldLabel));
        }

        /**
         * Returns {@link #config} followed by {@link #outerValidators} (the validator chain seen from one level deeper).
         *
         * @return The new chain | 새 체인
         */
        private List<S2Validator<?>> withOuterValidator() {
            List<S2Validator<?>> chain = new ArrayList<>(outerValidators.size() + 1);
            chain.add(config);
            chain.addAll(outerValidators);
            return chain;
        }

        /**
         * Returns {@code first} followed by {@link #outerTargets} (the context chain seen from one level deeper).
         *
         * @param first The nearer object | 더 가까운 객체
         * @return The new chain | 새 체인
         */
        private List<Object> withOuter(Object first) {
            List<Object> chain = new ArrayList<>(outerTargets.size() + 1);
            chain.add(first);
            chain.addAll(outerTargets);
            return chain;
        }

        public boolean run(T target, Consumer<S2ValidationError> errorHandler, Locale locale) {
            return run(target, errorHandler, locale,
                    java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>()), 0);
        }

        /** Message key for a circular reference between nested objects | 중첩 객체 간 순환 참조 메시지 키 */
        static final String CIRCULAR_REFERENCE_KEY = "valid.err.circular";

        /** Message key for exceeding {@link #MAX_NESTED_DEPTH} | 최대 중첩 깊이 초과 메시지 키 */
        static final String MAX_DEPTH_KEY = "valid.err.maxdepth";

        /** Maximum NESTED/EACH nesting depth | NESTED/EACH 최대 중첩 깊이 */
        static final int MAX_NESTED_DEPTH = 64;

        /**
         * Resolves a system message from the validation bundle, falling back to the built-in Korean/English template.
         *
         * @param key    The message key | 메시지 키
         * @param ko     The built-in Korean template | 기본 한국어 템플릿
         * @param en     The built-in English template | 기본 영어 템플릿
         * @param locale The locale | 로케일
         * @param args   Template arguments | 템플릿 인자
         * @return The formatted message | 완성된 메시지
         */
        private static String systemMessage(String key, String ko, String en, Locale locale, Object... args) {
            String template = S2Validator.findMessage(key, locale)
                    .orElse(S2Util.isKorean(locale) ? ko : en);
            return io.github.devers2.s2util.core.S2StringUtil.formatMessage(template, args);
        }

        protected boolean run(T target, Consumer<S2ValidationError> errorHandler, Locale locale,
                java.util.Set<Object> visited, int depth) {
            if (target == null)
                return true;

            // [순환 참조 방지 - IdentityHashMap 기반 Set 추적]
            // 동일한 객체 인스턴스가 이미 검증 경로에 있는지 확인
            if (!visited.add(target)) {
                return true;
            }

            try {
                stopRequested = false;
                var isAllValid = true;
                var currentLocale = locale != null ? locale : getDefaultLocale();

                // 1단계: [] 와일드카드가 포함된 필드들을 prefix별로 그룹화
                Map<String, List<S2Field<?>>> wildcardGroups = new java.util.LinkedHashMap<>();

                for (var field : config.fields) {
                    if (field == null)
                        continue;
                    String fieldName = String.valueOf(field.getName());

                    // [] 패턴 감지
                    if (fieldName.contains("[]")) {
                        // prefix 추출 (예: "items[].name" -> "items")
                        int bracketIndex = fieldName.indexOf("[]");
                        String prefix = fieldName.substring(0, bracketIndex);

                        wildcardGroups.computeIfAbsent(prefix, k -> new java.util.ArrayList<>()).add(field);
                    }
                }

                // 2단계: 선언 순서대로 처리한다 — 와일드카드 그룹은 그 그룹의 첫 필드가 선언된 위치에서 행별로 처리
                // (이전에는 와일드카드 그룹을 일반 필드보다 먼저 처리해 오류 순서가 선언 순서와 달랐다)
                Set<String> processedGroups = new java.util.HashSet<>();
                for (var field : config.fields) {
                    if (field == null)
                        continue;
                    String declaredName = String.valueOf(field.getName());
                    if (declaredName.contains("[]")) {
                        String groupPrefix = declaredName.substring(0, declaredName.indexOf("[]"));
                        if (processedGroups.add(groupPrefix)) {
                            isAllValid &= processWildcardGroup(groupPrefix, wildcardGroups.get(groupPrefix), target,
                                    errorHandler, currentLocale, visited, depth);
                        }
                        continue;
                    }
                    if (!field.shouldValidate(target, -1, outerTargets))
                        continue;
                    if (!validateField(field, target, errorHandler, currentLocale, visited, depth)) {
                        isAllValid = false;
                        if (stopRequested)
                            return false;
                    }
                }
                return isAllValid;
            } finally {
                visited.remove(target);
            }
        }

        /** 다음 필드로 진행하지 말아야 할 때(불리언 모드에서 첫 오류) validateField 가 세운다 */
        private boolean stopRequested;

        /** 와일드카드 그룹 하나(같은 컬렉션의 items[].a, items[].b …)를 행별로 검증 */
        private boolean processWildcardGroup(String collectionPrefix, List<S2Field<?>> groupFields, T target,
                Consumer<S2ValidationError> errorHandler, Locale currentLocale, java.util.Set<Object> visited, int depth) {
            boolean isAllValid = true;
            // 컬렉션 값 가져오기
            Object collectionValue = S2Util.getValue(target, collectionPrefix);

            if (collectionValue instanceof Iterable<?> it) {
                int idx = 0;
                for (Object item : it) {
                    // A missing element (index gap) is not a row, like the client | 빈 요소(인덱스 빈칸)는 클라이언트와 같이 행으로 보지 않음
                    if (item != null) {
                        isAllValid &= processWildcardItem(item, collectionPrefix, idx, groupFields, target,
                                errorHandler, currentLocale, visited, depth);
                    }
                    idx++;
                }
            } else if (collectionValue != null && collectionValue.getClass().isArray()) {
                int len = java.lang.reflect.Array.getLength(collectionValue);
                for (int i = 0; i < len; i++) {
                    Object item = java.lang.reflect.Array.get(collectionValue, i);
                    if (item == null) {
                        continue;
                    }
                    isAllValid &= processWildcardItem(item, collectionPrefix, i, groupFields, target,
                            errorHandler, currentLocale, visited, depth);
                }
            }
            return isAllValid;
        }

        /**
         * 일반 필드(와일드카드가 아닌 필드) 하나를 검증한다. 불리언 모드(처리기 없음·예외 없음)에서 첫 오류가 나면
         * {@link #stopRequested} 를 세워 run 이 더 진행하지 않게 한다.
         */
        private boolean validateField(S2Field<T> field, T target, Consumer<S2ValidationError> errorHandler,
                Locale currentLocale, java.util.Set<Object> visited, int depth) {
            boolean isAllValid = true;
            String fieldName = String.valueOf(field.getName());

            // 규칙은 저장될 원래 값으로 판정(공백만인 값의 길이 상한), 그 밖의 처리는 이전처럼 빈 값을 null 로 본다
            Object rawFieldValue = S2Util.getValue(target, fieldName);
            Object fieldValue = S2Util.isEmpty(rawFieldValue) ? null : rawFieldValue;
            if (rawFieldValue == null) {
                // 대상 클래스에 없는 필드명(오타 등)은 항상 빈 값이 되므로 한 번 경고
                S2PropertyCheck.warnIfMissing(target, fieldName);
            }
            var fieldLabel = field.getLabel(currentLocale);
            var rules = field.getRules();
            var customRules = field.getCustomRules();

            if (rules.isEmpty() && customRules.isEmpty()) {
                var requiredCheck = S2Rule.required();
                if (requiredCheck.isInvalid(fieldValue, target)) {
                    isAllValid = false;
                    if (!reportError(
                            errorHandler, new S2ValidationError(
                                    fieldName,
                                    requiredCheck.getErrorMessageKey(),
                                    new Object[] { fieldLabel },
                                    field.getErrorMessage(requiredCheck, currentLocale)),
                            config.failFastWithException))
                        return stop();
                }
            }
            for (var rule : rules) {
                if (rule.getRuleType() == S2RuleType.NESTED || rule.getRuleType() == S2RuleType.EACH) {
                    if (rule.getCheckValue() instanceof S2Validator<?> sub) {
                        @SuppressWarnings("unchecked")
                        S2Validator<Object> subObj = (S2Validator<Object>) sub;
                        boolean[] stop = { false };
                        if (!runSubValidator(rule, subObj, fieldValue, fieldName, fieldLabel, withOuter(target),
                                errorHandler, currentLocale, visited, depth, stop)) {
                            isAllValid = false;
                            if (stop[0])
                                return stop();
                        }
                    }
                    continue;
                }

                if (!rule.isValidIn(rawFieldValue, target, outerTargets)) {
                    isAllValid = false;
                    Object criterion = field.resolveMessageCriterion(rule, outerValidators);
                    var args = S2Util.isNotEmpty(criterion)
                            ? new Object[] { fieldLabel, criterion }
                            : new Object[] { fieldLabel };
                    if (!reportError(
                            errorHandler, new S2ValidationError(
                                    fieldName,
                                    rule.getErrorMessageKey(),
                                    args,
                                    field.getErrorMessage(rule, currentLocale, outerValidators)),
                            config.failFastWithException))
                        return stop();
                }
            }
            for (var customCheck : customRules) {
                if (customCheck.isInvalid(fieldValue, target)) {
                    isAllValid = false;
                    if (!reportError(
                            errorHandler, new S2ValidationError(
                                    fieldName,
                                    customCheck.getErrorMessageKey(),
                                    null,
                                    field.getErrorMessage(customCheck, currentLocale)),
                            config.failFastWithException))
                        return stop();
                }
            }
            return isAllValid;
        }

        private boolean stop() {
            stopRequested = true;
            return false;
        }

        /**
         * NESTED·EACH 하위 검증기 실행(일반 필드와 와일드카드 행이 함께 쓴다). 반환은 유효 여부이며, 불리언 모드(처리기 없음·예외 없음)에서
         * 더 진행하지 않아야 하는 오류가 나면 stop[0] 을 true 로 한다.
         *
         * @param path     오류 경로(items[0].address 등) | error path
         * @param subOuter 하위 검증기가 볼 바깥 객체들(가까운 순서) | outer objects for the sub-validator
         */
        private boolean runSubValidator(S2Rule rule, S2Validator<Object> subObj, Object value, String path, String label,
                List<Object> subOuter, Consumer<S2ValidationError> errorHandler, Locale locale,
                java.util.Set<Object> visited, int depth, boolean[] stop) {
            boolean valid = true;

            // [순환 참조 체크 - Set 기반 객체 인스턴스 추적]
            // 동일한 객체가 이미 검증 경로에 있으면 순환 참조로 판단
            if (value != null && visited.contains(value)) {
                if (!reportError(errorHandler, circularReferenceError(path, label, locale),
                        config.failFastWithException))
                    stop[0] = true;
                return false;
            }

            // Guard against stack overflow on very deep (acyclic) object graphs. | 매우 깊은(순환이 아닌) 객체 그래프에서 스택 오버플로를 막음
            if (value != null && depth >= MAX_NESTED_DEPTH) {
                valid = false;
                if (!reportError(
                        errorHandler, new S2ValidationError(
                                path,
                                MAX_DEPTH_KEY,
                                new Object[] { label, MAX_NESTED_DEPTH },
                                systemMessage(MAX_DEPTH_KEY,
                                        "{0}의 중첩 깊이가 최대 {1}단계를 초과했습니다.",
                                        "{0} exceeds the maximum nesting depth of {1}.",
                                        locale, label, MAX_NESTED_DEPTH)),
                        config.failFastWithException))
                    stop[0] = true;
                return false;
            }

            if (rule.getRuleType() == S2RuleType.NESTED) {
                if (value != null) {
                    boolean subOk = subObj.run(value, (S2ValidationError err) -> {
                        reportError(
                                errorHandler, new S2ValidationError(
                                        path + (S2Util.isEmpty(err.fieldName()) ? ""
                                                : "." + err.fieldName()),
                                        err.errorCode(),
                                        err.errorArgs(),
                                        err.defaultMessage()),
                                config.failFastWithException);
                    }, locale, visited, depth + 1, subOuter, withOuterValidator());
                    if (!subOk)
                        valid = false;
                }
            } else { // EACH
                if (value instanceof Iterable<?> it) {
                    int idx = 0;
                    for (Object item : it) {
                        final int finalIdx = idx;
                        if (item == null) {
                            // A missing element (index gap) is not a row, like the client | 빈 요소(인덱스 빈칸)는 클라이언트와 같이 행으로 보지 않음
                            idx++;
                            continue;
                        }
                        // 요소가 검증 경로의 조상과 같은 객체면 순환 참조(하위 실행은 방문한 객체를 그냥 통과시키므로 여기서 보고)
                        if (visited.contains(item)) {
                            valid = false;
                            if (!reportError(errorHandler,
                                    circularReferenceError(path + "[" + finalIdx + "]", label, locale),
                                    config.failFastWithException)) {
                                stop[0] = true;
                                return false;
                            }
                            idx++;
                            continue;
                        }
                        boolean subOk = subObj.run(item, (S2ValidationError err) -> {
                            reportError(
                                    errorHandler, new S2ValidationError(
                                            path + "[" + finalIdx + "]"
                                                    + (S2Util.isEmpty(err.fieldName()) ? ""
                                                            : "." + err.fieldName()),
                                            err.errorCode(),
                                            err.errorArgs(),
                                            err.defaultMessage()),
                                    config.failFastWithException);
                        }, locale, visited, depth + 1, subOuter, withOuterValidator());
                        if (!subOk)
                            valid = false;
                        idx++;
                    }
                } else if (value != null && value.getClass().isArray()) {
                    int len = java.lang.reflect.Array.getLength(value);
                    for (int i = 0; i < len; i++) {
                        final int finalIdx = i;
                        Object item = java.lang.reflect.Array.get(value, i);
                        if (item == null) {
                            continue;
                        }
                        if (visited.contains(item)) {
                            valid = false;
                            if (!reportError(errorHandler,
                                    circularReferenceError(path + "[" + finalIdx + "]", label, locale),
                                    config.failFastWithException)) {
                                stop[0] = true;
                                return false;
                            }
                            continue;
                        }
                        boolean subOk = subObj.run(item, (S2ValidationError err) -> {
                            reportError(
                                    errorHandler, new S2ValidationError(
                                            path + "[" + finalIdx + "]"
                                                    + (S2Util.isEmpty(err.fieldName()) ? ""
                                                            : "." + err.fieldName()),
                                            err.errorCode(),
                                            err.errorArgs(),
                                            err.defaultMessage()),
                                    config.failFastWithException);
                        }, locale, visited, depth + 1, subOuter, withOuterValidator());
                        if (!subOk)
                            valid = false;
                    }
                }
            }
            return valid;
        }

        /**
         * 와일드카드 필드 그룹의 각 아이템을 검증한다.
         *
         * @param item             검증할 아이템 (컬렉션의 요소)
         * @param collectionPrefix 컬렉션 prefix (예: "items")
         * @param index            현재 인덱스
         * @param groupFields      같은 prefix를 공유하는 필드들
         * @param target           원본 검증 대상 객체
         * @param errorHandler     에러 핸들러
         * @param locale           로케일
         * @return 모든 필드가 유효하면 true
         */
        private boolean processWildcardItem(
                Object item,
                String collectionPrefix,
                int index,
                List<S2Field<?>> groupFields,
                T target,
                Consumer<S2ValidationError> errorHandler,
                Locale locale,
                java.util.Set<Object> visited,
                int depth) {
            boolean isValid = true;

            for (S2Field<?> field : groupFields) {
                if (!field.shouldValidate(target, index, outerTargets)) {
                    continue;
                }

                String fullFieldName = String.valueOf(field.getName());

                // "items[].name" -> "name" 추출
                int bracketIndex = fullFieldName.indexOf("[]");
                String suffix = fullFieldName.substring(bracketIndex + 2);
                if (suffix.startsWith(".")) {
                    suffix = suffix.substring(1);
                }

                // item에서 실제 값 추출
                Object rawFieldValue = S2Util.isEmpty(suffix) ? item : S2Util.getValue(item, suffix);
                Object fieldValue = S2Util.isEmpty(suffix) || !S2Util.isEmpty(rawFieldValue) ? rawFieldValue : null;
                String fieldLabel = field.getLabel(locale);
                List<S2Rule> rules = field.getRules();
                var customRules = field.getCustomRules(); // Use var for type inference

                // 에러 경로: items[0].name 형식
                String errorPath = collectionPrefix + "[" + index + "]" + (S2Util.isEmpty(suffix) ? "" : "." + suffix);

                // 기본 REQUIRED 검증
                if (rules.isEmpty() && customRules.isEmpty()) {
                    var requiredCheck = S2Rule.required();
                    if (requiredCheck.isInvalid(fieldValue, item)) {
                        isValid = false;
                        reportError(
                                errorHandler, new S2ValidationError(
                                        errorPath,
                                        requiredCheck.getErrorMessageKey(),
                                        new Object[] { fieldLabel },
                                        field.getErrorMessage(requiredCheck, locale)),
                                config.failFastWithException);
                    }
                }

                // 일반 규칙 검증
                for (S2Rule rule : rules) {
                    // 행의 하위 객체·목록(items[].address 등)도 하위 검증기로 검증한다 — 이전에는 조용히 건너뛰었다.
                    // 하위 검증기가 보는 바깥 객체는 행 → 루트 → 그 바깥 순서
                    if (rule.getRuleType() == S2RuleType.NESTED || rule.getRuleType() == S2RuleType.EACH) {
                        if (rule.getCheckValue() instanceof S2Validator<?> sub) {
                            @SuppressWarnings("unchecked")
                            S2Validator<Object> subObj = (S2Validator<Object>) sub;
                            List<Object> rowOuter = new ArrayList<>(outerTargets.size() + 2);
                            rowOuter.add(item);
                            rowOuter.add(target);
                            rowOuter.addAll(outerTargets);
                            if (!runSubValidator(rule, subObj, fieldValue, errorPath, fieldLabel, rowOuter, errorHandler,
                                    locale, visited, depth, new boolean[1])) {
                                isValid = false;
                            }
                        }
                        continue;
                    }

                    if (!rule.isValidIn(rawFieldValue, item, withOuter(target))) {
                        isValid = false;
                        Object criterion = field.resolveMessageCriterion(rule, outerValidators);
                        var args = S2Util.isNotEmpty(criterion)
                                ? new Object[] { fieldLabel, criterion }
                                : new Object[] { fieldLabel };
                        reportError(
                                errorHandler, new S2ValidationError(
                                        errorPath,
                                        rule.getErrorMessageKey(),
                                        args,
                                        field.getErrorMessage(rule, locale, outerValidators)),
                                config.failFastWithException);
                    }
                }

                // 커스텀 규칙 검증
                for (S2CustomRule<?, ?> customCheck : customRules) {
                    @SuppressWarnings("unchecked")
                    S2CustomRule<Object, Object> typedCheck = (S2CustomRule<Object, Object>) customCheck;
                    boolean invalid;
                    try {
                        // BiPredicate 의 두 번째 인자는 행이 아니라 루트 객체 (선언 타입 BiPredicate<V, T> 와 MANUAL 5-3)
                        invalid = typedCheck.isInvalid(fieldValue, target);
                    } catch (S2RuleExecutionException e) {
                        // Re-throw with the concrete row path (items[0].qty) instead of the declared name (items[].qty). | 선언 이름(items[].qty) 대신 실제 행 경로(items[0].qty)로 다시 던짐
                        throw new S2RuleExecutionException(errorPath, e.getCause());
                    }
                    if (invalid) {
                        isValid = false;
                        reportError(
                                errorHandler, new S2ValidationError(
                                        errorPath,
                                        customCheck.getErrorMessageKey(),
                                        null,
                                        field.getErrorMessage(customCheck, locale)),
                                config.failFastWithException);
                    }
                }
            }

            return isValid;
        }

    }

    /**
     * Executes validation on the target object using default settings.
     * <p>
     * This method uses the default locale and no custom error handler.
     * If validation fails and {@code failFastWithException} is true, throws {@link S2ValidationException}.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 기본 설정을 사용하여 대상 객체에 대한 검증을 실행합니다.
     *
     * @param target The object to validate | 검증 대상 객체
     * @return {@code true} if validation passes | 검증 성공 시 true
     * @throws S2ValidationException    If validation fails and exception mode is enabled | 검증 실패 및 예외 모드인 경우
     * @throws S2RuleExecutionException If a custom rule throws while being evaluated | 커스텀 규칙 실행 중 예외가 발생한 경우
     */
    public boolean validate(T target) {
        return validate(target, null, null);
    }

    /**
     * Executes validation with a custom error handler.
     * <p>
     * The handler will be invoked for each validation error found.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 커스텀 에러 핸들러를 사용하여 검증을 실행합니다.
     *
     * @param target  The object to validate | 검증 대상 객체
     * @param handler Consumer to handle validation errors | 검증 에러를 처리할 핸들러
     * @return {@code true} if validation passes | 검증 성공 시 true
     */
    public boolean validate(T target, Consumer<S2ValidationError> handler) {
        return validate(target, handler, null);
    }

    /**
     * Executes validation using a specific locale for error messages.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 특정 로케일을 사용하여 검증을 실행합니다.
     *
     * @param target The object to validate | 검증 대상 객체
     * @param locale The locale for error message resolution | 에러 메시지 해석에 사용할 로케일
     * @return {@code true} if validation passes | 검증 성공 시 true
     */
    public boolean validate(T target, Locale locale) {
        return validate(target, null, locale);
    }

    /**
     * Executes validation with full control over error handling and localization.
     * <p>
     * This is the most flexible validation method, allowing both custom error handling
     * and specific locale selection.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 에러 처리와 로케일을 완전히 제어하여 검증을 실행합니다.
     * 가장 유연한 검증 메서드로, 커스텀 에러 핸들링과 특정 로케일 선택을 모두 지원합니다.
     *
     * @param target  The object to validate | 검증 대상 객체
     * @param handler Consumer to handle validation errors | 검증 에러를 처리할 핸들러
     * @param locale  The locale for error message resolution | 에러 메시지 해석에 사용할 로케일
     * @return {@code true} if all validations pass | 모든 검증을 통과한 경우 true
     */
    public boolean validate(T target, Consumer<S2ValidationError> handler, Locale locale) {
        return new Runner<>(this).run(target, handler, locale);
    }

    /**
     * Validates and returns all errors instead of throwing, using the default locale.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 예외를 던지지 않고 모든 오류를 모아 반환합니다. 기본 로케일을 사용합니다.
     *
     * @param target The object to validate | 검증 대상
     * @return The result with all errors | 모든 오류를 담은 결과
     * @throws S2RuleExecutionException If a custom rule throws | 커스텀 규칙에서 예외가 발생한 경우
     * @since 2.2.0
     */
    public S2ValidationResult validateAll(T target) {
        return validateAll(target, null);
    }

    /**
     * Validates and returns all errors instead of throwing. {@link S2ValidationResult#toMap()} has the same shape as
     * {@code s2.validator.js}, so it can be returned as a JSON error response.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 예외를 던지지 않고 모든 오류를 모아 반환합니다. {@link S2ValidationResult#toMap()}은 {@code s2.validator.js}와 같은 형식이라 JSON 오류
     * 응답으로 그대로 보낼 수 있습니다.
     *
     * @param target The object to validate | 검증 대상
     * @param locale The locale for messages (null means the default locale) | 메시지 로케일 (null 이면 기본 로케일)
     * @return The result with all errors | 모든 오류를 담은 결과
     * @throws S2RuleExecutionException If a custom rule throws | 커스텀 규칙에서 예외가 발생한 경우
     * @since 2.2.0
     */
    public S2ValidationResult validateAll(T target, Locale locale) {
        List<S2ValidationError> errors = new ArrayList<>();
        validate(target, errors::add, locale);
        return new S2ValidationResult(errors);
    }

    /**
     * Builds a validator from rules JSON, so rules can be kept in a database or configuration and changed without a
     * redeploy. It reads the same shape {@link #getRulesJson()} writes, plus definition-only keys.
     *
     * <pre>{@code
     * {"schemaVersion": 1, "fields": [
     *   {"name": "memo", "label": "메모",
     *    "rules": [{"type": "MAX_LENGTH", "value": 500,
     *               "messages": {"ko": "{0|은} 500자 이하", "en": "{0} must be at most 500 characters"}}],
     *    "conditions": [[{"field": "type", "op": "IN", "value": ["A", "B"]}]]},
     *   {"name": "items", "rules": [{"type": "EACH", "nestedRules": [{"name": "qty", "rules": [{"type": "MIN_VALUE", "value": 1}]}]}]}
     * ]}
     * }</pre>
     * <ul>
     * <li><b>Field:</b> {@code name} (required), {@code label}, {@code rules}, {@code conditions}. A field without rules
     * is a required check, as with {@link S2FieldStep.BaseStep#field(Object, String)}.</li>
     * <li><b>Rule:</b> {@code type} ({@link S2RuleType} name, required), {@code value} (criterion; the pattern for
     * {@code REGEX}), {@code message} (template for any language), {@code messages} (language tag → template),
     * {@code key} (message bundle key), {@code nestedRules} (fields of a NESTED/EACH sub-validator). {@code regex} is
     * accepted and ignored, so exported JSON can be read back.</li>
     * <li><b>Condition:</b> {@code field}, {@code op} ({@link S2Operator} name, default {@code EQ}), {@code value}. The
     * outer array is OR, each inner array is AND.</li>
     * <li>Custom lambda rules cannot be defined in JSON (they are code).</li>
     * <li>For rules written by hand in a configuration file, pass {@link S2JsonUtil.Feature#JSON5} to accept JSON5
     * (single quotes, unquoted keys, comments, trailing commas).</li>
     * </ul>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 규칙 JSON 으로 검증기를 만듭니다. 규칙을 DB 나 설정에 두고 재배포 없이 바꿀 수 있습니다. {@link #getRulesJson()}이 쓰는 형식과 같은
     * 모양에 정의용 키를 더해 읽습니다.
     * <ul>
     * <li><b>필드:</b> {@code name}(필수), {@code label}, {@code rules}, {@code conditions}. 규칙 없는 필드는
     * {@link S2FieldStep.BaseStep#field(Object, String)}처럼 필수 검증입니다.</li>
     * <li><b>규칙:</b> {@code type}({@link S2RuleType} 이름, 필수), {@code value}(기준값, {@code REGEX}는 패턴), {@code message}(모든
     * 언어용 템플릿), {@code messages}(언어 태그 → 템플릿), {@code key}(메시지 번들 키), {@code nestedRules}(NESTED/EACH 하위 검증기의
     * 필드). 내보낸 JSON 을 다시 읽을 수 있도록 {@code regex}는 받되 무시합니다.</li>
     * <li><b>조건:</b> {@code field}, {@code op}({@link S2Operator} 이름, 기본 {@code EQ}), {@code value}. 바깥 배열은 OR, 안쪽 배열은
     * AND 입니다.</li>
     * <li>커스텀 람다 규칙은 코드이므로 JSON 으로 정의할 수 없습니다.</li>
     * <li>설정 파일에 사람이 직접 쓰는 규칙은 {@link S2JsonUtil.Feature#JSON5}를 넘겨 JSON5(작은따옴표, 따옴표 없는 키, 주석, 끝 쉼표)로
     * 받을 수 있습니다.</li>
     * </ul>
     *
     * @param <T>      The target type | 대상 타입
     * @param json     Rules JSON | 규칙 JSON
     * @param features JSON syntax options, e.g. {@link S2JsonUtil.Feature#JSON5}; none means standard JSON | JSON 문법 선택
     *                 기능 (예: JSON5). 없으면 표준 JSON
     * @return A new validator | 새 검증기
     * @throws io.github.devers2.s2util.json.S2JsonException If the text is not valid JSON | 올바른 JSON 이 아닌 경우
     * @throws IllegalArgumentException                      If the rules are invalid (unknown key, rule type or operator,
     *                                                       unsupported {@code schemaVersion}, bad criterion); the
     *                                                       message names the JSON path | 규칙이 잘못된 경우 (모르는 키·규칙
     *                                                       타입·연산자, 지원하지 않는 {@code schemaVersion}, 잘못된 기준값).
     *                                                       메시지에 JSON 경로 포함
     * @since 2.0.0
     */
    public static <T> S2Validator<T> fromJson(String json, S2JsonUtil.Feature... features) {
        return S2RulesJsonReader.read(json, features);
    }

    /**
     * Exports this validator's rules as JSON for the browser validator ({@code s2.validator.js}) using the default
     * locale ({@link #setDefaultLocale(Locale)}).
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 이 검증기의 규칙을 브라우저 검증기({@code s2.validator.js})용 JSON 으로 내보냅니다. 기본 로케일({@link #setDefaultLocale(Locale)})을
     * 사용합니다.
     *
     * @return The rules JSON | 규칙 JSON
     * @throws IllegalStateException If a REGEX rule uses Java-only syntax the browser cannot evaluate | REGEX 규칙이 브라우저에서
     *                               평가할 수 없는 Java 전용 문법을 쓰는 경우
     * @see #getRulesJson(Locale)
     */
    public String getRulesJson() {
        return getRulesJson(getDefaultLocale());
    }

    /**
     * Exports this validator's rules as JSON for the browser validator ({@code s2.validator.js}).
     * <p>
     * The JSON includes field names, labels, rule types, criteria, regex patterns, conditions, nested rules, and error
     * messages rendered for {@code locale}. Custom lambda rules are server-only and are not exported. Use the same
     * validator (or rule definition) for the form page and the submit handler so both apply identical rules.
     * </p>
     * <p>
     * Format: {@code {"schemaVersion":1,"fields":[...]}}. {@code s2.validator.js} warns when the version is newer than
     * it supports (a server and browser script from different releases) and also accepts the pre-2.0.0 bare array.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 이 검증기의 규칙을 브라우저 검증기({@code s2.validator.js})용 JSON 으로 내보냅니다.
     * <p>
     * JSON 에는 필드명, 라벨, 규칙 타입, 기준값, 정규식, 조건, 중첩 규칙, {@code locale}로 만든 오류 메시지가 들어갑니다. 커스텀 람다 규칙은
     * 서버 전용이라 내보내지 않습니다. 폼 화면과 제출 처리에 같은 검증기(또는 규칙 정의)를 쓰면 양쪽이 동일한 규칙을 적용합니다.
     * </p>
     * <p>
     * 형식: {@code {"schemaVersion":1,"fields":[...]}}. {@code s2.validator.js}는 지원하는 것보다 높은 버전(서버와 브라우저 스크립트의
     * 릴리스가 다름)이면 경고하며, 2.0.0 이전의 배열 형식도 받습니다.
     * </p>
     *
     * @param locale The locale for error messages (null means the default locale) | 오류 메시지 로케일 (null 이면 기본 로케일)
     * @return The rules JSON | 규칙 JSON
     * @throws IllegalStateException If a REGEX rule uses Java-only syntax the browser cannot evaluate | REGEX 규칙이 브라우저에서
     *                               평가할 수 없는 Java 전용 문법을 쓰는 경우
     * @apiNote
     *
     *          <pre>{@code
     * // Controller (Java) - Spring: S2BindValidator.bind(validator).getRulesJson() resolves the request locale
     * model.addAttribute("validationRules", validator.getRulesJson(locale));
     *
     * // View (Thymeleaf): forms with data-s2-rules are validated automatically on submit
     * <form id="saveForm" th:data-s2-rules="${validationRules}">
     *     <input type="text" name="userId" />
     * </form>
     *
     * // Manual call (JS): errors is an object { fieldName: [messages] }, empty when valid
     * const errors = S2Validator.validate('#saveForm');
     * }</pre>
     */
    public String getRulesJson(Locale locale) {
        return S2RulesJsonWriter.write(this, locale != null ? locale : getDefaultLocale());
    }

    /**
     * Reports a validation error either by invoking the handler or throwing an exception.
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 에러가 발생했을 때 설정에 따라 예외를 던지거나 핸들러에 전달합니다.
     *
     * @param errorHandler Consumer to handle the error | 에러 핸들러
     * @param error        The validation error information | 에러 정보
     * @param throwEx      Whether to throw an exception if no handler is present | 예외 발생 여부
     * @return {@code true} if processing should continue | 처리를 계속할 경우 true
     */
    private static boolean reportError(Consumer<S2ValidationError> errorHandler, S2ValidationError error,
            boolean throwEx) {
        if (errorHandler == null) {
            if (throwEx)
                throw new S2ValidationException(error);
            return false;
        }
        errorHandler.accept(error);
        return true;
    }

    /**
     * Sets the global message bundle base name for the validation system.
     * <p>
     * Internally delegates to {@link S2Validator#validationBundle}. This bundle takes
     * priority over {@link S2RuleType}'s built-in messages and individual
     * messages defined in custom rules.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 검증 시스템에서 공통으로 참조할 메시지 번들(ResourceBundle)의 기본 이름을 설정합니다.
     * <p>
     * 입력값은 클래스패스 상의 경로를 포함한 이름(예: {@code messages/validation})입니다.
     * 설정 시 해당 경로에서 로케일별 {@code .properties} 파일을 검색하여 다국어 메시지를 조회합니다.
     * </p>
     *
     * <p>
     * <b>우선순위 및 적용 조건:</b>
     * </p>
     * <ul>
     * <li>본 설정은 모든 내장/커스텀 메시지보다 최우선순위를 갖습니다.</li>
     * <li>단, {@code validationBundle}이 설정되어 있어야 하고, 검증 규칙에 에러 메시지 키가 정의되어 있어야 하며,
     * 실제 해당 번들 파일 내에 해당 키에 매핑된 메시지가 존재해야만 적용됩니다.</li>
     * <li>위 조건 중 하나라도 만족하지 않으면 내장된 기본 메시지나 커스텀 메시지를 사용합니다.</li>
     * </ul>
     *
     * @param bundleName Base name of the resource bundle (including path) | 리소스 번들의 BaseName (경로 포함)
     */
    public static void setValidationBundle(String bundleName) {
        S2Validator.validationBundle = bundleName;
    }

    /**
     * Gets the currently configured global validation message bundle name.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 현재 설정된 전역 검증 메시지 번들의 이름을 반환합니다.
     *
     * @return The validation bundle base name | 현재 설정된 전역 검증 메시지 번들의 이름
     */
    public static String getValidationBundle() {
        return S2Validator.validationBundle;
    }

    /** Message source consulted before the validation bundle, or null | 검증 번들보다 먼저 조회하는 메시지 출처 (없으면 null) */
    private static volatile S2MessageResolver messageResolver;

    /**
     * Sets a message source consulted before the validation bundle, such as Spring's {@code MessageSource} (the Spring
     * Boot auto-configuration does this) or a database. {@code null} removes it.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 검증 번들보다 먼저 조회할 메시지 출처를 설정합니다. 예: Spring 의 {@code MessageSource}(Spring Boot 자동 설정이 연결), DB.
     * {@code null}이면 해제합니다.
     *
     * @param resolver The message resolver, or null | 메시지 조회기 (해제 시 null)
     * @since 2.0.0
     */
    public static void setMessageResolver(S2MessageResolver resolver) {
        S2Validator.messageResolver = resolver;
    }

    /**
     * Removes the message resolver.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 메시지 조회기를 해제합니다.
     *
     * @since 2.0.0
     */
    /**
     * Returns the message resolver consulted before the validation bundle, or {@code null} if none is set.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 검증 번들보다 먼저 조회하는 메시지 조회기를 반환합니다. 설정하지 않았으면 {@code null}입니다.
     *
     * @return The current message resolver, or {@code null} | 현재 메시지 조회기 또는 {@code null}
     */
    public static S2MessageResolver getMessageResolver() {
        return S2Validator.messageResolver;
    }

    public static void resetMessageResolver() {
        S2Validator.messageResolver = null;
    }

    /**
     * Looks a message key up in the message resolver, then in the validation bundle.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 메시지 키를 메시지 조회기에서, 없으면 검증 번들에서 찾습니다.
     *
     * @param key    The message key | 메시지 키
     * @param locale The locale | 로케일
     * @return The template, or empty | 템플릿, 없으면 빈 값
     */
    static java.util.Optional<String> findMessage(String key, Locale locale) {
        S2MessageResolver resolver = S2Validator.messageResolver;
        if (resolver != null && key != null && !key.isBlank()) {
            java.util.Optional<String> found = resolver.resolve(key, locale);
            if (found != null && found.isPresent()) {
                return found;
            }
        }
        return S2ResourceBundle.getMessage(S2Validator.getValidationBundle(), key, locale);
    }

    /**
     * 검증 시스템의 기본 로케일을 설정한다.
     * <p>
     * 메시지 조회 시 요청된 로케일에 해당하는 메시지가 없을 경우
     * 이 설정값을 기준으로 메시지를 재조회한다.
     * </p>
     */
    public static void setDefaultLocale(Locale locale) {
        if (locale != null) {
            S2Validator.defaultLocale = locale;
        } else {
            S2Validator.defaultLocale = Locale.getDefault();
        }
    }

    /**
     * Returns the default locale of the validation system.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 검증 시스템의 기본 로케일을 반환한다.
     *
     * @return The current default locale | 현재 설정된 기본 로케일
     */
    public static Locale getDefaultLocale() {
        return S2Validator.defaultLocale;
    }

    /**
     * Resets the global validation message bundle name to {@code null}.
     * <p>
     * This method is particularly useful for test isolation or reloading configurations
     * without state leaking across test cases.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 전역 검증 메시지 번들의 이름을 초기화({@code null})합니다.
     * <p>
     * 단위 테스트 간 상태 격리(Test Isolation) 또는 애플리케이션 컨텍스트 리로드 시
     * 이전 설정이 다른 테스트나 비즈니스 로직에 오염(Leak)되는 것을 방지하기 위해 사용됩니다.
     * </p>
     *
     * @see #setValidationBundle(String)
     */
    public static void resetValidationBundle() {
        S2Validator.validationBundle = null;
    }

    /**
     * Resets the system default locale to {@link Locale#getDefault()}.
     * <p>
     * This method is particularly useful for test isolation or resetting configuration
     * between test cases.
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 검증 시스템의 기본 로케일을 JVM 기본값({@link Locale#getDefault()})으로 초기화합니다.
     * <p>
     * 단위 테스트 간 상태 격리(Test Isolation) 또는 애플리케이션 컨텍스트 재시작 시 유용합니다.
     * </p>
     *
     * @see #setDefaultLocale(Locale)
     */
    public static void resetDefaultLocale() {
        S2Validator.defaultLocale = Locale.getDefault();
    }

    /**
     * Resets all global validation configurations.
     * <p>
     * Clears the default locale, validation bundle, message resolver, and resource bundle basename.
     * Intended primarily for test teardown (e.g. {@code @AfterEach}).
     * </p>
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 모든 전역 검증 설정을 일괄 초기화합니다.
     * <p>
     * 기본 로케일, 검증 번들, 메시지 조회기, 리소스 번들 기본 이름을 한 번에 초기화합니다.
     * 주로 단위 테스트의 {@code @AfterEach} 정리 작업에 사용됩니다.
     * </p>
     */
    public static void resetAll() {
        resetDefaultLocale();
        resetValidationBundle();
        resetMessageResolver();
        S2ResourceBundle.resetDefaultBasename();
    }

    public List<S2Field<T>> getFields() {
        return Collections.unmodifiableList(fields);
    }

    // build() 뒤에는 필드 목록을 바꿀 수 없는 목록으로 고정한다(공유 검증기를 실수로 바꾸지 않고, 여러 스레드가 안전하게 읽도록)
    void seal() {
        if (!built) {
            fields = List.copyOf(fields);
            built = true;
        }
    }

    void ensureNotBuilt() {
        if (built) {
            throw new IllegalStateException(
                    "The validator has already been built; start a new builder() to define another validator. "
                            + "(이미 build() 된 검증기는 바꿀 수 없습니다. 새 builder() 로 만드십시오.)");
        }
    }

    protected void startField(Object name, String label) {
        ensureNotBuilt();
        S2Field<T> field = new S2Field<>(this, name, label);
        this.fields.add(field);
    }

    /**
     * Data record representing a single validation failure.
     *
     * <p>
     * <b>[한국어 설명]</b>
     * </p>
     * 유효성 검사 실패 정보를 담는 불변 레코드 객체입니다.
     *
     * @param fieldName      The logical path to the field (e.g., "items[0].name")
     * @param errorCode      Internal error code or translation key
     * @param errorArgs      Arguments for parameterized error messages
     * @param defaultMessage Human-readable error message in the requested locale
     */
    public record S2ValidationError(
            String fieldName,
            String errorCode,
            Object[] errorArgs,
            String defaultMessage) {

        /**
         * Compares {@code errorArgs} by content, not by array identity (the record default).
         *
         * <p>
         * <b>[한국어 설명]</b>
         * </p>
         * {@code errorArgs}를 배열 참조(레코드 기본 동작)가 아닌 내용으로 비교합니다.
         */
        @Override
        public boolean equals(Object o) {
            if (this == o)
                return true;
            if (!(o instanceof S2ValidationError other))
                return false;
            return Objects.equals(fieldName, other.fieldName)
                    && Objects.equals(errorCode, other.errorCode)
                    && Arrays.deepEquals(errorArgs, other.errorArgs)
                    && Objects.equals(defaultMessage, other.defaultMessage);
        }

        @Override
        public int hashCode() {
            return Objects.hash(fieldName, errorCode, Arrays.deepHashCode(errorArgs), defaultMessage);
        }

        @Override
        public String toString() {
            return "S2ValidationError[fieldName=" + fieldName + ", errorCode=" + errorCode
                    + ", errorArgs=" + Arrays.deepToString(errorArgs) + ", defaultMessage=" + defaultMessage + "]";
        }
    }

}
