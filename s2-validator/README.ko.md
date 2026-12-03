# s2-validator — 서버·클라이언트 통합 유효성 검증 라이브러리 (s2-util)

🌐 [English](./README.md) | **한국어**

[![Maven Central](https://img.shields.io/maven-central/v/io.github.devers2/s2-validator?color=brightgreen&label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.devers2/s2-validator)
[![Java 17+](https://img.shields.io/badge/Java-17%2B-blue?logo=openjdk)](https://openjdk.org/)
[![License](https://img.shields.io/badge/License-Apache%202.0-orange.svg)](../LICENSE)

> 📦 **[s2-util 제품군](../README.ko.md)**의 통합 동적 검증 모듈입니다.
> 📖 전체 아키텍처 및 엔드투엔드 통합 구현 가이드는 **[개발자 매뉴얼 (MANUAL.ko.md)](../MANUAL.ko.md)**를 참고하세요.
> 페이징, 파일 처리, Spring 보조 기능이 포함된 동반 라이브러리 **[`s2-kit`](https://github.com/devershq/s2-kit)**와 함께 사용하면 더욱 편리합니다.

---

## 📖 개요 (Overview)

**s2-validator** 모듈은 서버와 클라이언트를 아우르는 통합 검증 프레임워크로, 단일 설정으로 양쪽 환경에 동일한 검증 규칙을 적용할 수 있습니다. 유연한 체이닝 API를 제공하며 30가지 이상의 포괄적인 검증 규칙, 조건부 검증, 복잡한 커스텀 규칙, 완전한 국제화 지원(i18n)을 포함합니다. 특히 점 표기법(`user.address.street`)과 컬렉션 항목(`items[0]`)으로 중첩 객체를 검증하는 데 탁월하여, 복잡한 DTO/VO 계층 구조에 이상적입니다.

---

## 🥊 왜 s2-validator인가? (표준 Bean Validation과의 비교)

표준 Bean Validation(Jakarta Validation / Hibernate Validator)은 단순 제약과 표준 연동에 강합니다. s2-validator 는 그것이 다루지 않는 **화면 검증, 짧은 조건부 규칙, 한국 업무 규칙, 데이터로 관리하는 규칙**을 채우며, 함께 쓸 수 있습니다.

| 항목 | 표준 Bean Validation (Jakarta Validation) | s2-validator |
| :--- | :--- | :--- |
| **조건부 검증**<br>_(A 이면 B 필수)_ | 그룹, `@GroupSequenceProvider`, 클래스 단위 제약으로 구현 (코드가 길어짐) | `.when("type", "VIP").rule(REQUIRED)` |
| **교차 필드**<br>_(비밀번호 확인, 기간)_ | 클래스 단위 제약을 만들고 `addPropertyNode`로 대상 필드에 연결 (직접 구현) | 내장 규칙 `EQUALS_FIELD`, `DATE_AFTER`, `DATE_BEFORE`. 메시지에 대상 필드의 라벨 |
| **브라우저 검증** | 서버 전용. 화면은 JS/TS(Zod 등)로 따로 구현 | 같은 규칙을 JSON 으로 내보내 `s2.validator.js`가 검증. **기존 Bean Validation 어노테이션에서도 생성**(`S2BeanValidation`) |
| **한국 업무 규칙·조사** 🇰🇷 | 직접 구현 (규칙, 받침 판별 `MessageInterpolator`) | 주민·사업자·외국인등록번호, 전화·우편번호, 바이트 길이 등 내장. `{0\|은}` 조사 자동 완성 |
| **규칙을 데이터로** | 클래스 어노테이션에 고정 | JSON 으로 읽고 쓰기(DB·설정), DTO 없이 `Map` 검증, 한 DTO 에 화면·역할별 규칙 여러 벌 |
| **규칙 위치·필드 이름** | 필드 위 어노테이션이라 **필드 이름 오타가 생길 수 없음** | 필드 이름을 문자열로 씀. 동반 플러그인이 빌드할 때 경로·기준값을 검사해 보완 |
| **생태계** | **표준.** 스프링 `@Valid`, 메서드 검증, JPA, OpenAPI 문서 등과 바로 연결 | 스프링 `BindingResult`·`@Valid`(`SmartValidator`) 연동. Bean Validation 과 함께 동작 |

### 🧭 언제 쓰나 (When to use)

**s2-validator 가 맞는 경우**
- 서버가 화면을 만드는 웹(Thymeleaf, JSP)에서 화면 검증과 서버 검증을 같은 규칙으로 맞추고 싶을 때
- "A 이면 B 필수", 목록 항목별 조건처럼 조건부 규칙이 많은 업무 화면
- 주민·사업자번호, 전화·우편번호, 바이트 길이 같은 한국 업무 규칙과 자연스러운 한국어 메시지가 필요할 때
- 규칙을 DB·설정으로 관리하거나, 같은 DTO 에 화면·역할별로 다른 규칙을 둘 때, DTO 없이 `Map`을 검증할 때

**Bean Validation 으로 충분한 경우**
- REST API 만 있고 화면 검증은 프런트엔드가 따로 관리할 때
- 필수·길이·형식 같은 단순 제약 위주일 때
- 메서드 파라미터·JPA 엔티티 검증, OpenAPI 문서 자동 생성처럼 표준 연동이 중요할 때

**함께 쓰기**
- 같은 프로젝트에서 함께 써도 됩니다. 예: API·엔티티의 기본 제약은 Bean Validation, 사용자 입력 화면의 규칙(브라우저와 공유)은 s2-validator.
- **이미 Bean Validation 을 쓰는 폼**: 어노테이션은 그대로 두고 `S2BeanValidation`으로 브라우저 규칙을 만들고, Bean Validation 에 없는 규칙만 `S2SpringValidator`로 `@Valid` 흐름에 더합니다([2.9절](#29-bean-validation-과-함께-쓰기-s2beanvalidation-s2springvalidator)).
- 한 폼의 같은 필드를 양쪽에서 모두 검증하면 오류가 두 번 나올 수 있으므로, 같은 규칙은 한쪽에서만 검증하십시오.

---

## ✨ 주요 기능 (Key Features)

1. **유연한 검증 체인 API (Fluent Validation Chain API)**
   - 자연스러운 읽기 쉬운 검증 규칙: `.field("fieldName").rule(S2RuleType.REQUIRED).ko("필수입력").en("Required")`
   - 순차적 규칙 적용을 위한 체이닝 메서드
   - 여러 규칙 체이닝: 여러 필드 또는 같은 필드의 여러 규칙을 동시에 검증 (예: REQUIRED와 LENGTH)
   - `when()` 조건부 검증: 조건 충족 시에만 규칙 적용

2. **성능 최적화 (Performance Optimization)**
   - **MethodHandle을 활용한 고성능 리플렉션**: 필드 접근에 쓰는 MethodHandle 을 캐시해 반복 호출 때 일반 리플렉션 조회 비용을 줄임 (JIT 인라이닝 대상)
   - **Caffeine을 활용한 지능형 캐싱**: W-TinyLFU 알고리즘으로 최적의 적중률 달성; 트래픽 급증 시에도 중요 데이터 축출 방지; 자동 캐시 최적화
   - **자바 버전별 적응형 스레드 팩토리**: Java 21 이상 환경에서 가상 스레드 지원; 이전 버전에서는 최적화된 플랫폼 스레드 풀 사용
   - **패턴 캐싱**: 정규식 패턴을 캐싱하여 반복 검증 시 컴파일 오버헤드 감소

3. **30가지 이상의 내장 규칙 타입 (S2RuleType)**
   - **기본**: REQUIRED, ASSERT_TRUE, ASSERT_FALSE, EQUALS_FIELD
   - **문자열**: LENGTH, MIN_LENGTH, MAX_LENGTH, REGEX
   - **숫자**: MIN_VALUE, MAX_VALUE, NUMBER, MIN_BYTE, MAX_BYTE
   - **개수**: MIN_SIZE, MAX_SIZE (컬렉션·체크박스 그룹·다중 선택)
   - **형식**: EMAIL, INTERNATIONAL_TEL_NO, LOGIN_ID, PASSWORD
   - **한국 전용 형식** 🇰🇷: MPHONE_NO, TEL_NO, ZIP, BIZRNO, NWINO, JUMIN, PASSWORD_ANSWR
   - **날짜**: DATE, DATE_AFTER, DATE_BEFORE
   - **구조**: NESTED, EACH
   - **텍스트**: TEXT_INTACT, TEXT_COMBINE
   - **커스텀**: 애플리케이션 특화 검증 로직을 위한 CustomRule

4. **크로스 플랫폼 검증 (Cross-Platform Validation)**
   - 서버 측 검증(Java)을 위한 단일 설정
   - 클라이언트 측 검증 규칙 생성(JavaScript, TypeScript 등)
   - 플랫폼 전반에 걸친 일관된 검증 동작
   - 통일된 에러 메시징을 위한 메시지 템플릿 지원

5. **고급 중첩 객체 지원 (Advanced Nested Object Support)**
   - 점 표기법: `user.address.street`, `employee.department.manager.name`
   - 대괄호 표기법: `items[0].name`, `matrix[1][2]`, `users[0].roles[1]`
   - 혼합 표기법: `company.departments[0].employees[1].salary`
   - Optional, List, Array 자동 순회 지원
   - 즉시 검증과 지연 검증 모두 지원

6. **포괄적인 국제화(i18n) 및 한국어 조사 지원**
   - 모든 내장 규칙에 한국어/영어 기본 메시지 탑재
   - 커스텀 메시지가 필요한 경우에만 `.ko()`, `.en()`으로 재정의
   - `.message(String, Locale)` 메서드로 제3의 언어(일본어, 중국어 등) 확장 지원
   - `S2ResourceBundle` 통합으로 중앙 집중식 메시지 관리
   - 메시지 매개변수 치환: `{0}`(필드 라벨), `{1}`(규칙 기준값)
   - 라벨을 메시지 키로: `.field("email", "#{term.email}")` 처럼 쓰면 요청 언어의 문구(Spring `MessageSource` → 검증 번들)로 바뀌고 조사도 그 문구에 맞춰 붙음 (매뉴얼 4-1)
   - 한국어 조사 자동 완성 지원: `{0|은}`, `{0|이}`, `{0|을}`, `{0|과}`, `{0|로}` 등 하나의 조사만 지정하더라도 앞 단어의 받침 유무에 따라 알맞은 조사를 자동 완성 (오기 방지를 위해 슬래시 쌍 표기는 제외)

7. **커스텀 및 조건부 검증 (Custom & Conditional Validation)**
   - 사용자 정의 검증 로직을 위한 람다(`Predicate`, `BiPredicate`) 지원
   - 독립 객체로의 재사용 가능한 검증 규칙
   - `when()`과 `and()`를 연결하여 복잡한 AND 조건 구현
   - 다중 `when()` 체인으로 OR 조건 구현

8. **에러 처리 및 보고 (Error Handling & Reporting)**
   - 포괄적인 에러 정보: 필드명, 에러 코드, 에러 메시지, 기본 메시지
   - 유연한 에러 처리를 위한 Consumer 기반 에러 핸들러
   - Fail-fast 모드 vs 모든 에러 수집 모드
   - 중첩 객체 검증 시 안전한 순환 참조 검출

9. **Spring Framework 통합 (선택사항)**
   - `S2BindValidator`로 Spring Data Binding과 `BindingResult` 연동
   - `S2SpringValidator`(Spring `SmartValidator`)를 `@InitBinder`로 등록하면 `@Valid` 때 Bean Validation 과 함께 실행
   - REST 응답용 `validateAll(...).toMap()` — 브라우저와 같은 `{필드: [메시지]}` 형식
   - Supplier 패턴을 통한 지연 평가(Lazy Evaluation)와 편리한 규칙 관리
   - 통합 검증 규칙: 서버와 클라이언트 동일 룰셋 적용
   - Spring 표준 에러 처리로 자동 에러 필드 바인딩

10. **Bean Validation 연결 (선택사항)**
    - `S2BeanValidation`: `@NotBlank`·`@Size`·`@Pattern`·`@Valid` 등 기존 어노테이션을 브라우저 규칙으로 변환
    - Bean Validation 보다 엄격하지 않은 제약만 변환, 나머지는 서버 전용 목록으로 보고
    - `jakarta.validation-api`가 있을 때만 필요(선택 의존성)

---

## 🚀 빠른 시작 가이드 (Quick Start)

### 1. 설치 (Installation)

`build.gradle` 또는 `pom.xml`에 다음 의존성을 추가합니다.

**[Gradle]**

```groovy
dependencies {
    implementation 'io.github.devers2:s2-validator:2.2.1'

    // (선택사항) Spring 연동 기능(S2BindValidator) 사용 시에만 필요
    implementation 'org.springframework:spring-context:6.2.19'
}
```

**[Maven]**

```xml
<dependency>
    <groupId>io.github.devers2</groupId>
    <artifactId>s2-validator</artifactId>
    <version>2.2.1</version>
</dependency>
```

#### 선택 사항: `s2-validator-plugin` (빌드 시점 정적 분석 & 죽은 코드 방지)

**`s2-validator-plugin`** Gradle 플러그인을 선택적으로 추가하면 AST 기반 정적 분석을 통해 **빌드(컴파일) 시점에** 다음 오류를 사전에 감지하고 차단할 수 있습니다:
- **필드명 검증**: `.field("name")`에 선언된 필드가 대상 DTO 클래스에 실제로 존재하는지 확인하여 오타를 차단합니다.
- **체이닝 완결성 검사 (죽은 코드 방지)**: 종단 메서드가 누락된 불완전한 체인(`of()` 뒤 `.validate()` 누락, `builder()` 뒤 `.build()` 누락, `check()` 뒤 `.validate()` 누락)을 감지하여 즉시 빌드를 실패시킵니다.

**[`settings.gradle`]**

```groovy
pluginManagement {
    repositories {
        mavenCentral()
    }
}
```

**[`build.gradle`]**

```groovy
plugins {
    id 'io.github.devers2.validator' version '2.2.0'
}
```

> [!NOTE]
> 이 플러그인은 라이브러리 의존성이 아닌 **Gradle 플러그인**입니다. `dependencies {}` 블록이 아닌 `plugins {}` 블록에 추가해야 합니다. Maven은 지원하지 않습니다.

---

### 2. 사용법 (Usage)

S2Validator는 목적에 따라 두 가지 주요 실행 방식을 지원합니다:
1. **백엔드 단독 즉시 검증 (클라이언트 연동 불필요 시)**: `S2Validator.of(...)`를 통한 인라인 즉시 검증 — REST API, 배치 작업, 서비스 레이어에 최적.
2. **풀스택 폼 동기화 (서버 + 클라이언트 연동)**: 검증 규칙을 한 번만 정의하여 Spring `BindingResult` 및 브라우저 네이티브 툴팁으로 자동 동기화 ([2.7절 참조](#27-spring-framework-연동-s2bindvalidator)).
3. **Bean Validation 위에 얹기**: 기존 어노테이션에서 브라우저 규칙을 만들고, 없는 규칙만 `@Valid` 흐름에 더함 ([2.9절 참조](#29-bean-validation-과-함께-쓰기-s2beanvalidation-s2springvalidator)).

#### 2.1. 기본 검증 (즉시 검증 vs 재사용 설계도)

- **즉시 검증 모드 (`S2Validator.of`)**: 클라이언트 연동 설정 없이 검증 대상 객체(DTO/VO 또는 Map)에 대해 1회성 검증을 즉시 수행합니다. `.rule(...)`을 생략하면 기본값으로 `S2RuleType.REQUIRED`가 자동 적용됩니다.
  - `.validate()`를 바로 호출하면 첫 번째 에러 발생 시 `S2ValidationException`을 즉시 던집니다 (Fail-Fast 모드).
  - 에러 핸들러(`Consumer<S2ValidationError>`)를 넘기면 예외를 던지지 않고 전체 에러 목록을 수집할 수 있습니다.
- **설계도 / 빌더 모드 (`S2Validator.builder`)**: 검증 로직을 재사용 가능한 '설계도(Blueprint)'로 정의합니다. 빌드된 `S2Validator` 인스턴스는 스레드 안전(Thread-safe)하여 고동시성 환경에서 캐싱 및 반복 재사용에 최적화되어 있습니다.

##### 즉시 검증 모드 (`S2Validator.of`)

```java
Map<String, Object> data = new HashMap<>();
data.put("userId", "admin");
data.put("email", "test@s2.kr");
data.put("birthDate", "20250101");

// 1) Fail-fast 모드: 실패 시 즉시 S2ValidationException 발생
// 클라이언트 연동이 필요 없는 REST API, 서비스 레이어 등에서 가장 간결하게 사용:
S2Validator.of(data)
    .field("userId", "아이디") // 규칙 생략 시 기본 REQUIRED 자동 적용
    .field("email", "이메일").rule(S2RuleType.EMAIL) // 규칙 지정 시 기본 REQUIRED 미적용(선택 입력), 필수 체크 필요 시 명시적 추가 필요
    .field("birthDate", "생년월일").rule(S2RuleType.REQUIRED).rule(S2RuleType.DATE)
    .validate();

// 2) 에러 수집 모드: 예외를 던지지 않고 핸들러로 모든 에러 수집
List<S2ValidationError> errors = new ArrayList<>();
boolean isValid = S2Validator.of(data)
    .field("userId", "아이디")
    .field("age", "나이").rule(S2RuleType.MIN_VALUE, 19)
    .field("email", "이메일").rule(S2RuleType.EMAIL)
    .validate(errors::add, Locale.KOREAN);

if (!isValid) {
    errors.forEach(err -> System.out.println(err.fieldName() + ": " + err.defaultMessage()));
}
```

##### 설계도 / 빌더 모드 (`S2Validator.builder`)

```java
// 재사용 가능한 검증기 설계도 정의
S2Validator<UserVO> userValidator = S2Validator.<UserVO>builder()
    .field("userId", "아이디").rule(S2RuleType.REQUIRED)
    .field("userPw", "비밀번호").rule(S2RuleType.MIN_LENGTH, 8)
    .field("email", "이메일").rule(S2RuleType.EMAIL)
    .build();

// 요청 및 스레드 간 안전하게 반복 재사용
UserVO user = new UserVO();
user.setUserId("user01");
user.setUserPw("pass1234");
user.setEmail("user01@s2.kr");

List<S2ValidationError> errors = new ArrayList<>();
boolean isValid = userValidator.validate(user, errors::add, Locale.KOREAN);
```

---

#### 2.2. 단일 값 검증 (`S2Validator.check`)

DTO나 Map 객체를 생성하지 않고 개별 변수나 값 하나만을 신속하게 검증할 때 사용합니다:
- **Boolean 모드 (`check(value)`)**: 예외 발생 없이 `true`/`false` 불린 결과를 반환합니다.
- **라벨 지정 예외 모드 (`check(value, label)`)**: 검증 실패 시 라벨이 반영된 다국어 메시지와 함께 `S2ValidationException` 예외를 던집니다.
- **커스텀 Predicate 검증 (서버 전용)**: 람다 표현식을 통해 원하는 비즈니스 검증 로직을 즉시 적용할 수 있습니다 (서버 측 단독 실행).

```java
// 1) Boolean 모드: 예외 없이 true/false 반환
boolean isValidEmail = S2Validator.check("test@s2.kr")
    .rule(S2RuleType.REQUIRED)
    .rule(S2RuleType.EMAIL)
    .validate();

// 2) 라벨 지정 예외 모드: 실패 시 S2ValidationException 발생
S2Validator.check(userInput, "이름")
    .rule(S2RuleType.REQUIRED) // 기본 메시지 사용 또는 .ko()로 커스텀 가능
    .validate();

// 3) 커스텀 Predicate 검증 (서버 전용: 서버에서 단독 실행되며 JS로 직렬화되지 않음)
boolean isAdult = S2Validator.check(25)
    .rule((Integer age) -> age >= 19)
    .validate();
```

---

#### 2.3. 교차 필드 검증 (Cross-Field Validation)

두 개 이상의 필드 간 상관관계(날짜 선후 관계, 비밀번호 일치 여부 등)를 검증합니다:
- **타입 기반 규칙**: 내장된 `DATE_AFTER`, `DATE_BEFORE`, `EQUALS_FIELD` 등을 사용합니다 (서버 및 클라이언트 양쪽 모두 지원).
- **BiPredicate 커스텀 규칙 (서버 전용)**: 필드 값과 대상 객체 전체를 전달받아 `(value, target) -> boolean` 형태로 자유롭게 교차 검증합니다.

```java
Map<String, Object> form = new HashMap<>();
form.put("startDate", "2025-01-01");
form.put("endDate", "2025-01-10");
form.put("password", "s2secret123");
form.put("confirmPassword", "s2secret123");

// 1) 내장 타입 기반 교차 검증 (서버 및 클라이언트 양쪽 모두 검증 지원)
S2Validator.of(form)
    .field("startDate", "시작일").rule(S2RuleType.DATE_BEFORE, "endDate")
    .field("endDate", "종료일").rule(S2RuleType.DATE_AFTER, "startDate")
    .field("confirmPassword", "비밀번호 확인").rule(S2RuleType.EQUALS_FIELD, "password")
    .validate(errors::add, Locale.KOREAN);

// 2) BiPredicate 람다 기반 커스텀 교차 검증 (서버 전용: 클라이언트 JS로 직렬화되지 않음)
S2Validator.of(form)
    .field("confirmPassword", "비밀번호 확인")
        .rule(S2RuleType.REQUIRED)
        .rule((value, target) -> {
            String password = S2Util.getValue(target, "password", "");
            return password.equals(value);
        }).ko("{0|은} 원본 비밀번호와 일치해야 합니다.")
    .validate(errors::add, Locale.KOREAN);
```

> ⚠️ **서버 전용(Server-Only) 검증 주의사항**: 자바 람다식(`Predicate`, `BiPredicate`)을 이용한 커스텀 규칙은 JVM 메모리 객체이므로 클라이언트 JSON 규칙으로 직렬화되지 않으며 오직 서버 사이드 검증 시에만 동작합니다. 클라이언트와 서버 양쪽에서 동일하게 교차 검증되어야 하는 규칙은 내장 규칙 또는 `S2RuleType.REGEX`를 사용하십시오.

---

#### 2.4. 조건부 검증 (`when`, `and`)

지정한 조건이 충족될 때만 해당 필드의 유효성 검증을 실행합니다 (`String`, `Boolean`, `Number` 등 다양한 타입 지원):
- **단일 조건**: `.when("fieldName", value)`
- **AND 조건 (모두 만족)**: `.when(...).and(...)`
- **OR 조건 (하나라도 만족)**: 다중 `.when(...)` 체이닝

```java
S2Validator<Map<String, Object>> validator = S2Validator.<Map<String, Object>>builder()
    // 단일 조건: isPremium == true 일 때만 필수
    .field("premiumEmail", "프리미엄 이메일")
        .when("isPremium", true)
        .rule(S2RuleType.REQUIRED)

    // AND 조건: useAdvanced == 'Y' AND advancedMode == 'FULL'
    .field("advancedOption", "고급 옵션")
        .when("useAdvanced", "Y").and("advancedMode", "FULL")
        .rule(S2RuleType.REQUIRED)

    // OR 조건: useAdvanced == 'Y' OR isTest == 'true'
    .field("otherOption", "기타 옵션")
        .when("useAdvanced", "Y").when("isTest", "true")
        .rule(S2RuleType.REQUIRED)
    .build();
```

---

#### 2.5. 중첩 객체 및 컬렉션 검증 (Nested Objects & Collections)

복잡한 계층 구조의 객체 그래프와 컬렉션을 손쉽게 검증합니다:
- **점 표기법 (`user.address.street`) 및 대괄호 인덱스 (`items[0].name`)**
- **와일드카드 문법 (`products[].name`)**: 컬렉션/배열의 모든 요소를 자동 순회하며 검증합니다. 아이템별 조건부 검증(`.when("products[].type", "NORMAL")`)도 완벽히 지원합니다.
- **하위 검증기 재귀 검증 (`NESTED` & `EACH`)**: 독립된 하위 검증기 블루프린트를 중첩 단일 객체(`NESTED`) 또는 컬렉션 항목(`EACH`) 검증에 재사용합니다.

```java
// 1) 점 표기법 및 대괄호 표기법
S2Validator<Map<String, Object>> dotValidator = S2Validator.<Map<String, Object>>builder()
    .field("user.address.street", "도로명 주소").rule(S2RuleType.REQUIRED)
    .field("users[0].name", "첫 번째 사용자명").rule(S2RuleType.REQUIRED)
    .build();

// 2) 와일드카드 문법: 컬렉션/배열 전체 자동 순회 검증
S2Validator<Map<String, Object>> wildcardValidator = S2Validator.<Map<String, Object>>builder()
    .field("products[].name", "상품명").rule(S2RuleType.REQUIRED)
    .field("products[].price", "가격").rule(S2RuleType.MIN_VALUE, 0)
    .when("products[].type", "NORMAL") // 와일드카드 필드별 개별 조건부 검증 지원
    .build();

// 3) 하위 검증기를 활용한 재귀 검증 (NESTED & EACH)
S2Validator<AddressVO> addressValidator = S2Validator.<AddressVO>builder()
    .field("zipCode", "우편번호").rule(S2RuleType.REQUIRED)
    .field("street", "도로명 주소").rule(S2RuleType.REQUIRED)
    .build();

S2Validator<ItemVO> itemValidator = S2Validator.<ItemVO>builder()
    .field("itemId", "상품 ID").rule(S2RuleType.REQUIRED)
    .field("quantity", "수량").rule(S2RuleType.MIN_VALUE, 1)
    .build();

S2Validator<OrderVO> orderValidator = S2Validator.<OrderVO>builder()
    .field("orderId", "주문번호").rule(S2RuleType.REQUIRED)
    .field("shippingAddress", "배송지").rule(S2RuleType.NESTED, addressValidator) // 단일 중첩 객체
    .field("items", "주문 항목 목록").rule(S2RuleType.EACH, itemValidator)          // 컬렉션/배열 각 요소
    .build();
```

---

#### 2.6. 기본 내장 메시지 및 다국어 커스터마이징 (Built-in Messages & Localization)

- **기본 내장 메시지 완비**: `S2RuleType`의 모든 내장 규칙은 한국어와 영어 기본 메시지를 이미 기본 탑재하고 있습니다 (예: `REQUIRED`는 한국어 로케일에서 `"{0|은} 필수 입력 항목입니다."`, 영어 로케일에서 `"{0} is required."` 자동 생성). **따라서 일반적인 상황에서는 `.ko()`나 `.en()`을 호출할 필요가 없습니다.**
- **커스텀 메시지 재정의 (`.ko()`, `.en()`)**: 기본 메시지 대신 특정 문구를 사용하고 싶을 때만 `.ko("...")` 또는 `.en("...")`을 체이닝하여 메시지를 재정의합니다.
- **기타 언어 지원 (`.message(String, Locale)`)**: 한국어/영어 외의 다국어(일본어, 중국어, 프랑스어 등) 메시지가 필요할 때는 `.message(String template, Locale locale)` 메서드를 사용하여 원하는 로케일의 메시지를 자유롭게 등록할 수 있습니다 (예: `.message("{0}は必須入力項目です。", Locale.JAPANESE)`).
- **메시지 플레이스홀더**:
  - `{0}`: 필드 라벨 (예: "사용자명", "아이디").
  - `{1}`: 규칙 기준값 (예: 최소 자릿수, 최소 금액 등).
- **한국어 조사 자동 완성 지원**: `{0|은}`, `{0|이}`, `{0|을}`, `{0|과}`, `{0|로}` 등 하나의 조사만 지정하더라도 라벨의 받침 유무에 따라 알맞은 조사("이/가", "은/는", "을/를" 등)를 자동으로 완성하여 붙여줍니다 (오기 방지를 위해 슬래시 쌍 표기는 제외).
- **전역 리소스 번들 연동**: `S2Validator.setValidationBundle("messages/validation")`을 설정하면 프로퍼티 파일(`messages/validation_ko.properties` 등)을 통한 중앙 집중식 메시지 관리가 가능합니다.

```java
S2Validator<UserVO> validator = S2Validator.<UserVO>builder()
    // 1) 기본 메시지 사용: 별도 .ko()/.en() 호출 불필요!
    //    KO -> "아이디는 필수 입력 항목입니다." | EN -> "아이디 is required."
    .field("userId", "아이디").rule(S2RuleType.REQUIRED)

    // 2) 커스텀 메시지 오버라이딩 (.ko, .en)
    .field("userPw", "비밀번호")
        .rule(S2RuleType.MIN_LENGTH, 8)
            .ko("{0|은} 보안을 위해 최소 {1}자 이상이어야 합니다.")
            .en("{0} must be at least {1} characters for security.")

    // 기타 다국어 지원 (.message)
    .field("email", "이메일")
        .rule(S2RuleType.EMAIL)
            .message("{0}の形式が正しくありません。", Locale.JAPANESE)
            .message("{0}格式不正确。", Locale.SIMPLIFIED_CHINESE)
    .build();

// 전역 리소스 번들 연동 (예: messages/validation_ko.properties)
S2Validator.setValidationBundle("messages/validation");
```

---

#### 2.7. Spring Framework 연동 (`S2BindValidator`)

`s2-validator` 검증 로직을 Spring MVC의 `BindingResult`와 자연스럽게 연결하고, `getRulesJson()`을 통해 클라이언트 JavaScript(`s2.validator.js`)와 같은 검증 규칙을 공유합니다.

```java
@Controller
@RequestMapping("/member")
public class MemberController {

    // 검증 규칙 정의 (GET 과 POST 가 공유하는 하나의 정의)
    private S2Validator<MemberDTO> memberRules() {
        return S2Validator.<MemberDTO>builder()
            .field("userId", "아이디").rule(S2RuleType.REQUIRED)
            .field("userPw", "비밀번호").rule(S2RuleType.MIN_LENGTH, 8)
            .field("confirmPw", "비밀번호 확인")
                .rule(S2RuleType.REQUIRED)
                .rule(S2RuleType.EQUALS_FIELD, "userPw") // 내장 규칙: 서버와 클라이언트 모두에서 검증
                .ko("비밀번호가 일치하지 않습니다.")
            .field("email", "이메일").rule(S2RuleType.EMAIL)
            .build();
    }

    // 한 번 바인딩해 GET 과 POST 에서 함께 사용 (요청 로케일은 호출할 때마다 적용)
    private final S2BindValidator.BoundContext<MemberDTO> joinValidator = S2BindValidator.bind(memberRules());

    // GET: 클라이언트 검증 규칙 JSON을 뷰로 전달
    @GetMapping("/join")
    public String joinForm(Model model) {
        model.addAttribute("member", new MemberDTO());
        // s2.validator.js 연동용 JSON 메타데이터 생성
        String rulesJson = joinValidator.getRulesJson();
        model.addAttribute("validationRules", rulesJson);
        return "member/join";
    }

    // POST: 서버 측 검증 수행 및 BindingResult 자동 바인딩
    @PostMapping("/join")
    public String joinSubmit(@ModelAttribute MemberDTO member, BindingResult result, Model model) {
        // 서버 검증 실행: 오류 발생 시 BindingResult에 필드 에러 자동 등록
        joinValidator.validate(member, result);

        if (result.hasErrors()) {
            model.addAttribute("validationRules", joinValidator.getRulesJson());
            return "member/join";
        }

        memberService.join(member);
        return "redirect:/member/welcome";
    }
}
```

---

##### 클라이언트 뷰 연동 (Thymeleaf & HTML 가이드)

###### 1) HTML 폼 작성 (member/join.html)

서버 Controller에서 `model.addAttribute("validationRules", ...)`로 전달한 검증 규칙 JSON을 `<form>` 태그의 `th:data-s2-rules` 속성에 바인딩합니다.

```html
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head>
    <meta charset="UTF-8">
    <title>회원가입</title>
</head>
<body>
    <h2>회원가입</h2>

    <!-- 폼에 th:data-s2-rules 속성으로 서버에서 생성한 규칙 JSON을 전달합니다 -->
    <form id="joinForm" th:action="@{/member/join}" method="post"
          th:object="${member}" th:data-s2-rules="${validationRules}">

        <div>
            <label for="userId">아이디:</label>
            <input type="text" id="userId" th:field="*{userId}" />
            <span th:errors="*{userId}" style="color: red;"></span>
        </div>

        <div>
            <label for="userPw">비밀번호:</label>
            <input type="password" id="userPw" th:field="*{userPw}" />
            <span th:errors="*{userPw}" style="color: red;"></span>
        </div>

        <div>
            <label for="confirmPw">비밀번호 확인:</label>
            <input type="password" id="confirmPw" th:field="*{confirmPw}" />
            <span th:errors="*{confirmPw}" style="color: red;"></span>
        </div>

        <button type="submit">가입하기</button>
    </form>

    <!-- s2.validator.js 임포트 -->
    <script type="module" th:src="@{/s2-util/js/s2.validator.js}"></script>
</body>
</html>
```

###### 2) JavaScript 파일 임포트 방법 및 동작 원리

> [!NOTE]
> **JavaScript 파일을 별도로 다운로드하거나 프로젝트에 복사하지 않아도 동작하는 이유**
>
> Servlet 3.0+ 표준 사양 및 Spring Boot의 기본 정적 리소스(Static Resource) 처리 메커니즘에 따라, 의존성 라이브러리(JAR) 내부의 `META-INF/resources/` 경로에 위치한 파일들은 웹 애플리케이션의 루트(`/`) 정적 자원으로 자동 서빙됩니다.
>
> `s2-validator` 라이브러리 JAR 내부에 `META-INF/resources/s2-util/js/s2.validator.js`가 패키징되어 있으므로, 개발자가 JS 파일을 따로 프로젝트의 `src/main/resources/static` 등으로 복사할 필요 없이 브라우저에서 `/s2-util/js/s2.validator.js` URL로 바로 접근할 수 있습니다.

**권장 임포트 방식:**

- **방식 A (가장 권장 - Thymeleaf `th:src`)**:
  배포 환경의 Context Path(예: `/`, `/my-app`)를 Thymeleaf의 `@{...}` 문법이 자동으로 보정해 주므로 가장 안전하고 권장되는 방식입니다.
  ```html
  <script type="module" th:src="@{/s2-util/js/s2.validator.js}"></script>
  ```

- **방식 B (인라인 스크립트 동적 import)**:
  인라인 `<script>` 태그 안에서 모듈을 동적으로 임포트할 때 유용합니다.
  ```html
  <script type="module" th:inline="javascript">
      const contextPath = /*[[@{/}]]*/ '';
      import(`${contextPath.endsWith('/') ? contextPath : contextPath + '/'}s2-util/js/s2.validator.js`);
  </script>
  ```

- **방식 C (importmap 활용 - AJAX 수동 검증 시 유용)**:
  ES 모듈의 깔끔한 임포트를 지원하며, AJAX 수동 검증 등에서 모듈 객체를 직접 참조할 때 유용합니다.
  ```html
  <script type="importmap" th:inline="javascript">
  {
      "imports": {
          "s2-validator": [[@{/s2-util/js/s2.validator.js}]]
      }
  }
  </script>
  <script type="module">
      import { S2Validator } from 's2-validator';
      // 필요한 곳에서 S2Validator 사용
  </script>
  ```

###### 3) 클라이언트 자동 검증 동작 방식 (자바스크립트 코드 한 줄 없이 폼 검증)

`s2.validator.js`는 파일이 로드되는 순간 내부의 `initS2Validator()`가 자체 실행되어 필요한 이벤트 리스너를 자동 등록합니다. 따라서 개발자가 **추가적인 자바스크립트 코드를 전혀 작성하지 않아도** 다음과 같은 과정이 100% 자동으로 처리됩니다:

1. **브라우저 기본 네이티브 제약 검증 비활성화 (`noValidate`)**: `data-s2-rules` 속성이 선언된 모든 `<form>`에 `form.noValidate = true`를 자동 적용하여 브라우저 고유의 투박한 기본 영문 검증 팝업을 차단하고 S2Validator가 전담하도록 설정합니다 (`MutationObserver`로 동적 폼까지 실시간 감지).
2. **폼 전송(submit) 이벤트 자동 가로채기**: 사용자가 제출 버튼을 누르거나 Enter 키로 폼 제출을 시도할 때 `document` 레벨에서 이벤트를 가로채고, `data-s2-rules`의 JSON 규칙을 파싱하여 현재 입력값을 즉시 검사합니다. 누른 버튼에 `formnovalidate` 가 있으면 HTML 표준처럼 검증하지 않고 제출합니다(단계 이동·행 더하기 버튼 등).
3. **에러 발생 시 전송 차단 & 네이티브 말풍선(툴팁) 안내**: 검증 규칙 위반이 1건이라도 발생하면 즉시 `e.preventDefault()`로 **서버 전송을 차단**합니다. 이후 오류가 발생한 첫 번째 필드로 **자동 포커스(Focus)**를 이동시키고, 한국어/다국어 안내 메시지를 **브라우저 네이티브 말풍선(툴팁)**으로 띄워줍니다.
4. **실시간 에러 해제 (`input` / `change`)**: 사용자가 잘못 입력된 필드에 다시 키보드로 입력을 시작(`input`)하거나 라디오/체크박스를 선택(`change`)하는 순간, 해당 필드의 에러 상태를 즉시 해제합니다.

###### 4) 초보자를 위한 실무 팁

- **Tip 1: 비동기 통신(AJAX / Fetch) 시 수동 검증**:
  페이지 새로고침 없는 비동기 API 통신(`fetch` / `axios`)을 수행할 때는 `S2Validator.validate()`를 직접 호출하여 수동으로 검증합니다:
  ```html
  <script type="module" th:inline="javascript">
      const contextPath = /*[[@{/}]]*/ '';
      const { S2Validator } = await import(`${contextPath.endsWith('/') ? contextPath : contextPath + '/'}s2-util/js/s2.validator.js`);

      document.getElementById('ajaxSubmitBtn').addEventListener('click', async () => {
          // 폼 검증 실행 (오류 발견 시 자동으로 첫 번째 입력창에 포커스 및 툴팁 표시)
          const errors = S2Validator.validate('#joinForm');

          // 에러가 존재하면 비동기 전송 중단
          if (Object.keys(errors).length > 0) {
              console.warn('검증 실패 목록:', errors);
              return;
          }

          // 검증 통과 시 AJAX 요청 진행
          const formData = new FormData(document.getElementById('joinForm'));
          const response = await fetch('/api/member/join', {
              method: 'POST',
              body: formData
          });
      });
  </script>
  ```

- **Tip 2: 숨겨진 필드를 위한 프록시 에러 요소 (`{fieldName}_error`)**:
  `<input type="hidden">`이나 커스텀 파일 업로드 컴포넌트처럼 화면에 보이지 않아 브라우저 툴팁을 띄울 수 없는 숨김 요소의 경우, `{fieldName}_error`라는 `name`을 가진 프록시 엘리먼트를 폼 안에 두면 해당 요소에 에러 메시지가 텍스트로 자동 출력됩니다:
  ```html
  <!-- 숨겨진 필드 -->
  <input type="hidden" name="profileImage" />

  <!-- 에러 메시지가 표시될 프록시 요소 (span, div 등) -->
  <span name="profileImage_error" style="color: red; font-size: 12px;"></span>
  ```

---

#### 2.8. 빌드 시점 필드명 및 체이닝 완결성 검증 (`s2-validator-plugin`)

선택 사항으로 **`s2-validator-plugin`**을 추가하면 (설치 방법은 [설치 섹션](#1-설치-installation) 참고), 플러그인이 **`compileJava` 실행 전** 프로젝트 소스 코드 전체를 **정적 분석(AST 기반)**합니다. 코드 내에 있는 모든 `.field("fieldName")` 호출을 탐색하여 해당 필드가 대상 클래스에 실제로 존재하는지 검사하며, 동시에 `validate()` 또는 `build()` 호출이 누락된 불완전한 체이닝(죽은 코드)을 감지합니다.

**잡아낼 수 있는 오류:**

- **필드명 오타**: 실제 필드는 `userName`인데 `.field("userNaem")`으로 잘못 입력한 경우
- **미존재 필드 참조**: DTO/VO 클래스에 존재하지 않는 필드명을 지정한 경우
- **리팩토링 누락**: DTO 필드명 변경 후 검증 코드에 이전 필드명이 남아있는 경우
- **체이닝 누락 (죽은 코드, Dead Code)**:
  - `S2Validator.of(...)` 체인 끝에 `.validate()`를 호출하지 않아 검증이 실행되지 않는 경우
  - `S2Validator.builder()` 체인 끝에 `.build()`를 호출하지 않아 검증기가 생성되지 않는 경우
  - `S2Validator.check(...)` 체인 끝에 `.validate()`를 호출하지 않아 단일 값 검사가 실행되지 않는 경우

**예시 — 빌드가 즉시 실패하며 명확한 에러를 표시:**

```
> Task :compileJava FAILED

[S2Validator Field Check Error]
❌ 1개 파일에서 잘못된 필드명이 발견되었습니다.
  📄 src/main/java/com/example/UserController.java
    ⚠️  Line 42: 'address' (메서드: field) 필드가 UserDTO에 없습니다

[S2Validator Chaining Error]
🚫 1개 파일에서 종단 메서드 누락으로 인한 '죽은 코드(Dead Code)'가 1건 발견되었습니다.
   체이닝이 완결되지 않으면 검증 로직이 실제로 실행되지 않습니다!
  📄 src/main/java/com/example/UserService.java
    🚫 Line 28: S2Validator.of() 체인이 .validate()로 끝나지 않았습니다 (죽은 코드)
```

**주요 특징:**

- 별도 설정 없음 — `compileJava`, `check`, `bootRun` 태스크 실행 시 자동으로 동작
- 클래스 상속 지원: 부모 클래스에 선언된 필드도 함께 검사
- 체이닝 완결성 자동 검사: 누락된 검증 코드가 배포되는 것을 원천 차단
- 멀티 프로젝트 빌드 환경에서도 동작
- s2-validator 2.2.0 기준으로 만든 플러그인(2.0.0 이상에서 모든 검사, 1.1.0 이상에서 필드 이름 검사, 이후 추가된 규칙은 건너뜀), Java 17+, Gradle 8.0+ 필요

플러그인 전체 문서는 [`s2-validator-plugin` README](../s2-validator-plugin/README.ko.md)를 참조하세요.

#### 2.9. Bean Validation 과 함께 쓰기 (`S2BeanValidation`, `S2SpringValidator`)

이미 Bean Validation 으로 검증하는 폼에 s2-validator 를 **얹는** 방법입니다. 어노테이션과 `@Valid`는 그대로 둡니다.

1. **브라우저 검증** — `S2BeanValidation`이 DTO 의 어노테이션을 S2 규칙으로 바꿉니다. 이 규칙 JSON 을 폼에 붙이면 `s2.validator.js`가 같은 제약으로 검사합니다.
2. **Bean Validation 에 없는 규칙** — 조건부(`when`)·교차 필드·한국 업무 규칙만 S2 로 정의해 `S2SpringValidator`로 `@Valid` 흐름에 더합니다. 두 검증의 오류가 한 `BindingResult`에 모입니다.

```java
public class JoinForm {
    @NotBlank @Size(max = 20)   private String name;
    @NotNull @Min(19)           private Integer age;
    @Pattern(regexp = "01[016789]-\\d{3,4}-\\d{4}") private String phone;
    @Size(min = 1, max = 3)     private List<String> interests;
    private String type;        // "VIP" 이면 vipCode 필수 — Bean Validation 으로는 클래스 단위 제약이 필요
    private String vipCode;
    private String bizNo;       // 사업자번호 검증번호 — Bean Validation 내장 규칙 없음
}

@Controller
class JoinController {
    // Bean Validation 에 없는 규칙만 S2 로 (조건부·한국 업무 규칙)
    private static final S2Validator<JoinForm> EXTRA = S2Validator.<JoinForm>builder()
            .field("vipCode", "VIP 코드").when("type", "VIP").rule(S2RuleType.REQUIRED)
            .field("bizNo", "사업자번호").rule(S2RuleType.BIZRNO, true)
            .build();

    // 브라우저 규칙: 어노테이션에서 변환 + 같은 S2 규칙
    private static final S2Validator<JoinForm> BROWSER = S2BeanValidation.of(JoinForm.class)
            .labels(Map.of("name", "이름", "age", "나이", "phone", "휴대폰", "interests", "관심사"))
            .toBuilder()
            .field("vipCode", "VIP 코드").when("type", "VIP").rule(S2RuleType.REQUIRED)
            .field("bizNo", "사업자번호").rule(S2RuleType.BIZRNO, true)
            .build();

    @InitBinder("joinForm")
    void initBinder(WebDataBinder binder) {
        binder.addValidators(S2SpringValidator.of(JoinForm.class, EXTRA)); // @Valid 때 Bean Validation 과 함께 실행
    }

    @GetMapping("/join")
    String form(Model model, Locale locale) {
        model.addAttribute("rules", BROWSER.getRulesJson(locale)); // <form th:data-s2-rules="${rules}">
        return "join";
    }

    @PostMapping("/join")
    String join(@Valid @ModelAttribute JoinForm joinForm, BindingResult result) {
        if (result.hasErrors()) {
            return "join"; // Bean Validation 오류와 S2 오류가 한 BindingResult 에
        }
        return "redirect:/done";
    }
}
```

- 변환한 규칙은 **Bean Validation 보다 엄격하지 않습니다**(서버가 받을 값을 브라우저가 막지 않음). `@Past`·`@Digits`·기본 `@Email`처럼 그렇게 바꿀 수 없는 제약은 서버 전용으로 남고 `serverOnly()`와 로그로 확인할 수 있습니다.
- `.practical()`을 켜면 `@NotEmpty`, 문자열의 `@NotNull`, 기본 `@Email`도 변환합니다(공백만 입력한 값 같은 특이한 입력에서만 더 엄격).
- 라벨은 `.labels(Map)`·`.labelResolver(...)`로 지정하십시오. 없으면 필드명이 쓰입니다.
- REST API 라면 `S2Validator.validateAll(target, locale).toMap()`으로 브라우저와 같은 `{필드: [메시지]}` 형식의 오류를 돌려줄 수 있습니다.
- 전체 대응표와 메시지 규칙은 [MANUAL 5-5](../MANUAL.ko.md#5-5-bean-validation-어노테이션으로-규칙-만들기-s2beanvalidation)를 참조하세요.

---

## ⚙️ 요구사항 (Requirements)

본 프로젝트는 **JDK 21** 환경에서 빌드되었으나, **Java 17 이상**의 모든 환경에서 안정적으로 사용할 수 있습니다.

---

## 📜 라이선스 및 저작권 (License & Copyright)

본 라이브러리는 **Apache License 2.0** 하에 제공됩니다. 사용자는 라이선스의 의무 사항(저작권 고지, 소스 코드 공개 범위 등)을 준수하는 조건 하에 자유롭게 사용, 수정 및 재배포가 가능합니다. 상세한 조건은 **[LICENSE](./LICENSE)** 파일을 반드시 확인해 주세요.

- **저작권 2020 - 2026 devers2 (이승수, 대한민국 대전)**
- 문의: [eseungsu.dev@gmail.com](mailto:eseungsu.dev@gmail.com)

**제3자 라이브러리 고지:** 본 프로젝트는 외부 라이브러리를 사용합니다. 상세한 제3자 라이브러리 고지사항은 **[licenses/NOTICE](./licenses/NOTICE)** 파일을 참조해 주세요.

---

s2-validator Version: 2.2.1 (2026-12-02)

[//]: # 'S2_DEPS_INFO_START'

---

**특정 기능(예: S2BindValidator)을 사용하려면 런타임에 다음 의존성을 엔드유저 프로젝트에 명시적으로 추가해야 합니다.** 이 의존성이 누락되면 런타임에 `java.lang.NoClassDefFoundError`가 발생합니다.

**[Gradle 사용자]**

```groovy
dependencies {
    // 선택적 기능을 위한 필수 런타임 의존성
    implementation 'org.springframework:spring-context:6.2.19'
    implementation 'org.springframework.boot:spring-boot-autoconfigure:3.5.16'
    implementation 'jakarta.validation:jakarta.validation-api:3.1.1'
}
```

[//]: # 'S2_DEPS_INFO_END'
