# s2-util: Unified Dynamic Validator 🚀

🌐 [English](./README.md) | **한국어**

[![Java CI](https://github.com/devershq/s2-util/actions/workflows/ci.yml/badge.svg)](https://github.com/devershq/s2-util/actions/workflows/ci.yml)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.devers2/s2-validator?color=brightgreen&label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.devers2/s2-validator)
[![Java 17+](https://img.shields.io/badge/Java-17%2B-blue?logo=openjdk)](https://openjdk.org/)
[![License](https://img.shields.io/badge/License-Apache%202.0-orange.svg)](./LICENSE)

> **"Write Once, Validate Anywhere."**
> **(Java & JavaScript) 한 번의 작성**으로 **서버와 클라이언트 모두를 검증**하는 가장 스마트한 방법.
> ▶️ **[라이브 데모](https://devershq.github.io/s2-util/?lang=ko)** — 브라우저에서 바로 검증해 보기 · **[예제 앱](./examples/spring-boot-thymeleaf/README.ko.md)** — Spring Boot + Thymeleaf, `bootRun` 한 번으로 실행
>
> 📖 상세 아키텍처 및 종합 개발자 가이드: **[개발자 매뉴얼 (MANUAL.ko.md)](./MANUAL.ko.md)**
>
> 📝 릴리스 노트와 업그레이드 안내: **[변경 이력 (CHANGELOG.ko.md)](./CHANGELOG.ko.md)**

---

## 📖 개요 (Overview)

**s2-util**은 서버(Java)와 브라우저(JavaScript)가 같은 규칙으로 검증하는 `s2-validator`를 중심으로, 객체 복사·JSON·동적 JPQL 등을 담은 유틸리티 제품군입니다. Java 17 이상에서 동작하며, 반복 호출되는 경로는 MethodHandle 과 캐시로 최적화했습니다.

---

## ✨ s2-util을 사용해야 하는 이유

`s2-util`은 표준 Bean Validation(Hibernate Validator)이 다루지 않는 **화면 검증, 짧은 조건부 규칙, 한국 업무 규칙**을 채웁니다. 대체가 아니라 함께 쓸 수 있는 보완재입니다:

- **🌐 Write Once, Validate Anywhere** — Java 로 정의한 규칙을 `getRulesJson()`으로 내보내고 `s2.validator.js`를 불러오면 브라우저가 같은 규칙으로 검증합니다. 화면용 검증 코드를 따로 작성하지 않아도 됩니다.
- **🤝 Bean Validation 위에 얹기** — 이미 쓰는 `@NotBlank`·`@Size`·`@Pattern` 을 그대로 브라우저 규칙으로 만들고(`S2BeanValidation`), `@Valid` 흐름에 조건부·한국 업무 규칙만 더합니다(`S2SpringValidator`). 서버 검증은 Bean Validation 그대로이고, 기존 코드를 바꾸지 않습니다.
- **⚡ 짧은 조건부 검증** — "A 가 X 일 때 B 필수" 같은 규칙을 `.when(...).and(...)`로 한두 줄에 씁니다.
- **🏎️ 성능** — 필드 접근은 MethodHandle 캐시, 메타데이터는 Caffeine(W-TinyLFU) 캐시를 씁니다. Java 21 이상이면 가상 스레드를 지원합니다(실행 환경 자동 감지).
- **🇰🇷 33종 내장 규칙과 한국어 메시지** — 주민·사업자·외국인등록번호, 휴대폰·전화·우편번호, 바이트 길이 등 한국 업무 규칙과, 받침에 따른 조사 자동 완성(`{0|은}`, `{0|이}`, `{0|을}`, `{0|로}`).
- **🛡️ 빌드 시점 검사** — 필드 이름을 문자열로 쓰는 방식이라 생길 수 있는 오타를, 동반 플러그인 `s2-validator-plugin`이 빌드할 때(`compileJava` 전) 경로·기준값·종단 메서드 누락까지 검사해 막습니다.
- **🍃 Spring MVC 연동** — `S2BindValidator`·`S2SpringValidator`(`@InitBinder`)가 검증 오류를 스프링 표준 `BindingResult`에 넣습니다. REST 는 `validateAll(...).toMap()`이 브라우저와 같은 `{필드: [메시지]}` 형식으로 돌려줍니다.

### 🥊 한눈에 비교: 표준 Bean Validation vs s2-validator

| 항목 | 표준 Bean Validation (Jakarta Validation) | s2-validator |
| :--- | :--- | :--- |
| **조건부 검증**<br>_(A 이면 B 필수)_ | 그룹, `@GroupSequenceProvider`, 클래스 단위 제약으로 구현 (코드가 길어짐) | `.when("type", "VIP").rule(REQUIRED)` |
| **교차 필드**<br>_(비밀번호 확인, 기간)_ | 클래스 단위 제약을 만들고 `addPropertyNode`로 대상 필드에 연결 (직접 구현) | 내장 규칙 `EQUALS_FIELD`, `DATE_AFTER`, `DATE_BEFORE`. 메시지에 대상 필드의 라벨 |
| **브라우저 검증** | 서버 전용. 화면은 JS/TS(Zod 등)로 따로 구현 | 같은 규칙을 JSON 으로 내보내 `s2.validator.js`가 검증. **기존 Bean Validation 어노테이션에서도 생성**(`S2BeanValidation`) |
| **한국 업무 규칙·조사** 🇰🇷 | 직접 구현 (규칙, 받침 판별 `MessageInterpolator`) | 주민·사업자·외국인등록번호, 전화·우편번호, 바이트 길이 등 내장. `{0\|은}` 조사 자동 완성 |
| **규칙을 데이터로** | 클래스 어노테이션에 고정 | JSON 으로 읽고 쓰기(DB·설정), DTO 없이 `Map` 검증, 한 DTO 에 화면·역할별 규칙 여러 벌 |
| **규칙 위치·필드 이름** | 필드 위 어노테이션이라 **필드 이름 오타가 생길 수 없음** | 필드 이름을 문자열로 씀. 동반 플러그인이 빌드할 때 경로·기준값을 검사해 보완 |
| **생태계** | **표준.** 스프링 `@Valid`, 메서드 검증, JPA, OpenAPI 문서 등과 바로 연결 | 스프링 `BindingResult`·`@Valid`(`SmartValidator`) 연동. Bean Validation 과 함께 동작 |

> 둘 중 무엇이 맞는지, 함께 쓰는 방법은 [`s2-validator` README 의 "언제 쓰나"](./s2-validator/README.ko.md)를 참고하십시오.

---

## 📦 모듈 구성

| 모듈                                                            | 설명                                                                                     |
| :-------------------------------------------------------------- | :--------------------------------------------------------------------------------------- |
| **[`s2-core`](./s2-core/README.ko.md)**                         | 고성능 Java 유틸리티 툴킷 (리플렉션, 날짜/시간, 문자열, 시스템)                          |
| **[`s2-validator`](./s2-validator/README.ko.md)**               | ⭐ 서버·클라이언트 통합 유효성 검증 엔진 & Spring 바인딩 통합                            |
| **[`s2-validator-plugin`](./s2-validator-plugin/README.ko.md)** | Gradle 정적 분석 플러그인 — DTO 필드 오타 및 체이닝 누락(죽은 코드)을 컴파일 타임에 감지 |
| **[`s2-jpa`](./s2-jpa/README.ko.md)**                           | JPA 쿼리 헬퍼 및 동적 엔티티 스펙                                                        |

> [!TIP]
> **실무 애플리케이션 레벨의 유틸리티가 필요하신가요?**
> `s2-core` 위에 문서 변환·병합(PDF, 오피스·한글), 페이징(`S2PaginationInfo`), 파일 관리(`FileManager`), Spring·서블릿 헬퍼, 프런트 JS/CSS 를 모은 팀 공통 모듈 **[`s2-kit`](https://github.com/devershq/s2-kit)**(이전 이름 `s2-support`)도 있습니다.

---

## 🚀 빠른 시작 가이드 (Quick Start)

### 1. 설치 (Installation)

`build.gradle`에 다음 의존성을 추가합니다 (Maven Central 사용).

**[Gradle]**

```groovy
dependencies {
    implementation 'io.github.devers2:s2-util:2.2.1'
}
```

**[Maven]**

```xml
<dependency>
    <groupId>io.github.devers2</groupId>
    <artifactId>s2-util</artifactId>
    <version>2.2.1</version>
</dependency>
```

> [!NOTE]
> `s2-util`은 `s2-core`·`s2-validator`·`s2-jpa`를 JAR 하나에 담은 번들입니다. 개별 모듈이나 `s2-core`를 가져오는 라이브러리(예: [`s2-kit`](https://github.com/devershq/s2-kit))와 함께 넣으면 같은 클래스가 두 번 올라가므로, 그때는 번들 대신 필요한 개별 모듈(`s2-core`, `s2-validator`, `s2-jpa`)만 추가하십시오.

**[선택 사항] S2Validator 정적 분석 플러그인**

오타나 필드명 불일치로 인한 런타임 오류를 방지합니다. 제네릭을 사용하는 경우(예: `S2Validator.<UserCommand>builder()`), 이 플러그인은 빌드 시점에 정적 분석을 수행하여 지정된 모든 필드명이 DTO 클래스에 실제로 존재하는지 확인합니다. 존재하지 않는 필드가 감지되면 즉시 빌드 에러가 발생합니다.

```groovy
// settings.gradle
pluginManagement {
    repositories {
        mavenCentral()
    }
}

// build.gradle
plugins {
    id 'io.github.devers2.validator' version '2.2.0'
}
```

### 2. 사용법 (Usage)

S2Validator는 클라이언트(화면) 연동 필요 여부에 따라 두 가지 방식을 유연하게 지원합니다:

- **방식 A: 백엔드 단독 즉시 검증** — UI 연동 없이 서비스 계층, 배치, 또는 REST API에서 즉시 수행하는 간결한 검증.
- **방식 B: 풀스택 통합 검증 (서버 + 클라이언트)** — Spring `BindingResult` 연동과, 검증 코드를 따로 쓰지 않는 브라우저 검증(같은 규칙).
- **방식 C: 이미 Bean Validation 을 쓰는 프로젝트** — 어노테이션과 `@Valid`는 그대로 두고, 브라우저 검증과 Bean Validation 에 없는 규칙만 더합니다.

---

#### 방식 A. 백엔드 단독 즉시 검증 (클라이언트 연동 불필요 시)

서비스 레이어나 REST API에서 DTO, VO, Map을 즉시 검증합니다. `.field()`에 별도 규칙을 지정하지 않으면 기본값으로 필수값(`REQUIRED`)이 자동 적용됩니다.

```java
// 1) 즉시 예외 발생 모드 (Fail-Fast) — 실패 시 S2ValidationException 발생
S2Validator.of(command)
    .field("name", "이름") // 규칙 생략 시 기본 REQUIRED 자동 적용
    .field("email", "이메일").rule(S2RuleType.EMAIL) // 규칙 지정 시 기본 REQUIRED 미적용(선택 입력), 필수 체크 필요 시 명시적 추가 필요
    .field("birthDate", "생년월일").rule(S2RuleType.REQUIRED).rule(S2RuleType.DATE)
    // 커스텀 람다 규칙 (서버 전용: 백엔드 단독 실행, JS 직렬화 제외)
    .field("age", "나이").rule((Integer age) -> age != null && age >= 19).ko("만 19세 이상만 가입 가능합니다.")
    .validate();

// 2) 에러 수집 모드 — 에러 핸들러로 전체 오류 목록을 받아 처리 (논리값 반환)
List<S2ValidationError> errors = new ArrayList<>();
boolean isValid = S2Validator.of(command)
    .field("name", "이름")
    .field("email", "이메일").rule(S2RuleType.EMAIL)
    .validate(errors::add, Locale.KOREAN);

if (!isValid) {
    errors.forEach(err -> log.warn("{}: {}", err.fieldName(), err.defaultMessage()));
}
```

---

#### 방식 B. 풀스택 통합 검증 (서버 + 클라이언트 연동 필요 시)

서버에서 정의한 단 하나의 검증 규칙으로 백엔드 Spring `BindingResult`와 프론트엔드 브라우저 폼을 같은 규칙으로 검증합니다. 화면에는 검증 코드를 따로 쓰지 않습니다.

##### [Controller]

> **참고:** 이 예제는 Spring Framework 통합을 가정합니다. Spring 이 없는 환경에서는 검증기를 직접 사용합니다: 서버는 `validator.validate(target, errorHandler)`, 브라우저용 규칙은 `validator.getRulesJson(locale)`. `BindingResult` 연동만 불가능합니다.

```java
private S2Validator<UserCommand> profileValidator() {
    return S2Validator.<UserCommand>builder()
            // Rule이 없으면 기본적으로 REQUIRED 적용
            // "이름"은 에러 메시지에 사용될 라벨
            .field("name", "이름")
            .field("password", "비밀번호")
            // 직접 Rule 지정 시 필수 체크가 필요하면 REQUIRED 별도 지정
            .field("passwordCheck", "비밀번호 확인")
                .rule(S2RuleType.REQUIRED)
                // password 필드와 동일한 값인지 검증
                .rule(S2RuleType.EQUALS_FIELD, "password")
                    // 영문 에러 메시지 설정
                    .en("Password check does not match.")
                    .message("Password check does not match.", Locale.ENGLISH)
                    // 한글 에러 메시지 설정
                    .ko("비밀번호가 일치하지 않습니다.")
                    // 힌디어 에러 메시지 설정
                    .message("पासवर्ड मेल नहीं खाते.", Locale.forLanguageTag("hi"))
            .field("userType", "회원 유형")
            .field("paymentMethod", "결제 방법")
            .field("cardNumber", "카드 번호")
                // ✨ 조건부 검증: 일반회원의 카드결제 건 또는 판매자일 경우 카드번호 검증
                .when("userType", "USER").and("paymentMethod", "CREDIT_CARD")
                .when("userType", "SELLER")
            .build();
}

// 한 번 바인딩해 GET 폼과 POST 처리에서 함께 사용 (요청 로케일은 호출할 때마다 적용)
private final S2BindValidator.BoundContext<UserCommand> profile = S2BindValidator.bind(profileValidator());

@GetMapping("/sign-up")
public String signUpPage(@ModelAttribute("command") UserCommand command, Model model) {
    // 클라이언트 유효성 검증을 위해 JSON으로 변환하여 전달
    model.addAttribute("rules", profile.getRulesJson());
    return "sign-up";
}

@PostMapping("/sign-up")
public String signUp(@ModelAttribute("command") UserCommand command, BindingResult result, Model model) {
    // 설정된 검증기로 서버 측에서도 동일하게 검증 수행
    profile.validate(command, result);

    if (result.hasErrors()) {
        return signUpPage(command, model);
    }
    userService.createUser(command);
    return "redirect:/sign-in";
}
```

#### [HTML / Client]

> **`s2.validator.js`를 별도로 복사하지 않아도 되는 이유?**
> Servlet 3.0+ 스펙에 따라, JAR 내부의 `META-INF/resources/` 경로에 있는 파일은 정적 웹 리소스로 자동 제공됩니다. 따라서 `s2.validator.js`는 별도 설정 없이 `/s2-util/js/s2.validator.js`로 즉시 접근할 수 있습니다.

**권장 임포트 방식:**

- **Option A (권장 — Thymeleaf `th:src`)**:

  ```html
  <!-- 서버에서 생성한 JSON 규칙을 폼에 바인딩 -->
  <form
    id="joinForm"
    th:action="@{/member/join}"
    method="post"
    th:object="${member}"
    th:data-s2-rules="${validationRules}"
  >
    ...
    <button type="submit">회원가입</button>
  </form>

  <!-- Thymeleaf @{...}를 통해 컨텍스트 경로 안전하게 임포트 -->
  <script type="module" th:src="@{/s2-util/js/s2.validator.js}"></script>
  ```

- **Option B (인라인 스크립트 동적 임포트)**:
  ```html
  <script type="module">
    // 컨텍스트 경로에 안전한 동적 임포트 (e.g. /app 배포 환경에서도 동작)
    // 단순한 '/s2-util/js/s2.validator.js'는 서버 루트(/) 배포 시에만 동작합니다.
    const contextPath = /*[[@{/}]]*/ '';
    import(`${contextPath.endsWith('/') ? contextPath : contextPath + '/'}s2-util/js/s2.validator.js`);
  </script>
  ```

**Zero-Code 클라이언트 자동 검증:**

`s2.validator.js`가 로드되면 `initS2Validator()`가 자동으로 실행됩니다 — **별도 JavaScript 코드 불필요**:

1. `data-s2-rules` 속성을 가진 모든 폼의 네이티브 검증을 비활성화(`noValidate`); `MutationObserver`로 동적으로 추가된 폼(SPA, 모달 등)도 자동 감지
2. 폼 전송 이벤트를 가로채고 JSON 규칙을 파싱
3. 검증 실패 시: `e.preventDefault()` 호출, 첫 번째 오류 필드로 포커스, `form.reportValidity()`로 로컬라이징된 오류 툴팁 표시
4. 실시간 오류 초기화: 사용자가 입력(`input`) 또는 선택 변경(`change`) 시 즉시 오류 상태 해제

**실용 팁:**

- **AJAX / Fetch 검증**: `fetch`나 `axios`로 제출하는 경우, `S2Validator.validate()`를 직접 호출하세요:

  ```html
  <script type="module" th:inline="javascript">
    const contextPath = /*[[@{/}]]*/ '';
    const { S2Validator } = await import(
      `${contextPath.endsWith('/') ? contextPath : contextPath + '/'}s2-util/js/s2.validator.js`
    );

    document.getElementById('ajaxBtn').addEventListener('click', async () => {
      const errors = S2Validator.validate('#joinForm');
      if (Object.keys(errors).length > 0) return; // 오류 있으면 중단

      const formData = new FormData(document.getElementById('joinForm'));
      await fetch('/api/member/join', { method: 'POST', body: formData });
    });
  </script>
  ```

- **히든 입력 오류 표시 (`{fieldName}_error`)**: 히든 입력이나 커스텀 UI 위젯은 네이티브 툴팁을 표시할 수 없습니다. `{fieldName}_error`라는 이름의 프록시 요소를 추가하면 S2Validator가 자동으로 오류 메시지를 채웁니다:
  ```html
  <input type="hidden" name="profileImage" />
  <span name="profileImage_error" style="color: red; font-size: 12px;"></span>
  ```

> 전체 클라이언트 통합 가이드(import maps, 필드별 커스터마이징 등)는 [`s2-validator` README](./s2-validator/README.ko.md#client-side-view-integration-thymeleaf--html-guide)를 참고하세요.

---

#### 방식 C. 이미 Bean Validation 을 쓰는 프로젝트 (얹기)

DTO 의 `@NotBlank`·`@Size` 등을 다시 쓰지 않습니다. `S2BeanValidation`이 어노테이션을 브라우저 규칙으로 바꾸고, Bean Validation 에 없는 규칙(조건부·한국 업무 규칙)만 S2 로 더해 `@Valid` 흐름에 얹습니다.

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

- **엄격함 원칙**: 변환한 규칙은 Bean Validation 보다 엄격하지 않습니다. 서버가 받을 값을 브라우저가 막지 않도록, 그렇게 바꿀 수 없는 제약(`@Past`, `@Digits`, 기본 `@Email` 등)은 서버 전용으로 남기고 `serverOnly()`와 로그로 알려 줍니다. 무작위 입력으로 실제 Hibernate Validator 와 비교하는 시험이 이 원칙을 확인합니다.
- **라벨**: Bean Validation 에는 화면 이름이 없으므로 `.labels(Map)` 또는 `.labelResolver(path -> messageSource...)`로 주십시오. 없으면 필드명이 쓰이고, 영문 필드명 뒤 조사는 `name은(는)`처럼 병기됩니다.
- **의존성**: `jakarta.validation-api`(Spring Boot 는 `spring-boot-starter-validation`)가 필요하며, 이 기능에만 필요합니다. 없으면 `S2BeanValidation.of()`가 추가할 의존성을 알려 주는 예외를 던지고, 나머지 기능은 그대로 동작합니다.
- 전체 대응표와 옵션(실용 모드 등)은 [MANUAL 5-5](./MANUAL.ko.md#5-5-bean-validation-어노테이션으로-규칙-만들기-s2beanvalidation)를 참고하세요.

---

## 📦 핵심 모듈 (Core Modules)

### 1. **`s2-core`** — 기반 라이브러리

[s2-core/README.ko.md](./s2-core/README.ko.md)

고성능 핵심 유틸리티 클래스를 제공하는 기반 라이브러리입니다. 주요 기능:

- **고성능 리플렉션**: Method Handle 기반 리플렉션 (JIT 최적화)
- **지능형 캐싱**: 외부 의존성 없는 자체 고성능 동시성 경량 캐시 제공 (대규모 트래픽 환경을 위한 선택적 Caffeine 지원)
- **자바 버전 적응형 스레드 팩토리**: 가상 스레드 지원 (Java 21+) 및 플랫폼 스레드 폴백
- **최적화된 데이터 접근**: 점 표기법 및 대괄호 인덱싱 지원
- **종합 유틸리티**: 문자열 조작, 날짜/시간 처리, 타입 변환 등

---

### 2. **`s2-validator`** — 통합 검증 라이브러리 ⭐

[s2-validator/README.ko.md](./s2-validator/README.ko.md)

단일 설정으로 서버와 클라이언트 모두를 지원하는 통합 검증 라이브러리입니다. 주요 기능:

- **유연한 API**: 자연스러운 체이닝 검증 규칙
- **30가지 이상 내장 규칙**: REQUIRED, LENGTH, REGEX, EMAIL, MPHONE_NO, DATE 등
- **한국 전용 규칙**: MPHONE_NO, TEL_NO, ZIP, BIZRNO, NWINO, JUMIN, PASSWORD_ANSWR
- **고급 중첩 객체 지원**: 점 표기법 및 대괄호 인덱싱
- **포괄적 i18n**: 로컬라이제이션 및 S2ResourceBundle 통합
- **커스텀 및 조건부 검증**: CustomRule 인터페이스와 when()/and() 조건 로직
- **Bean Validation 연결**: 어노테이션 → 브라우저 규칙(`S2BeanValidation`), `@Valid` 흐름에 S2 규칙 얹기(`S2SpringValidator`)
- **Spring 통합** (선택사항): BindingResult를 통한 표준 Spring 에러 처리, REST 용 `validateAll().toMap()`

---

### 3. **`s2-validator-plugin`** — Gradle 빌드 플러그인

[s2-validator-plugin/README.ko.md](./s2-validator-plugin/README.ko.md)

`s2-validator` 필드명과 체이닝 완결성을 컴파일 타임에 정적 분석으로 검증하는 Gradle 빌드 플러그인입니다. 주요 기능:

- **정적 분석**: JavaParser AST 파싱으로 정확한 코드 분석
- **컴파일 타임 필드 검증**: 런타임 이전에 오타와 존재하지 않는 필드 감지
- **체이닝 완결성 검사 (죽은 코드 방지)**: 종단 메서드(`.validate()` / `.build()`) 누락으로 인한 미실행 코드 자동 감지 및 빌드 차단
- **다중 프로젝트 지원**: 모든 서브프로젝트 및 모듈 스캔
- **설정 불필요**: 표준 Gradle 빌드 태스크 자동 통합
- **스마트 검증**: 제네릭 와일드카드 및 불완전한 타입 정보는 검증 스킵
- **상세 에러 보고**: 색상 코딩된 메시지와 파일 경로/줄 번호

---

## ⚙️ 요구사항 (Requirements)

본 프로젝트는 **JDK 21** 환경에서 빌드되었으나, **Java 17 이상**의 모든 환경에서 안정적으로 사용할 수 있습니다.

---

## 🔢 버전·호환 정책 (Versioning & Compatibility)

s2-util 은 `주.부.수` 버전을 씁니다.

- **수 버전** (`2.2.x`): 버그 수정만 합니다. API 를 없애거나, 사용자가 대응해야 하는 동작 변경은 하지 않습니다.
- **부 버전** (`2.x`): 새 기능을 더합니다. 깨지는 변경은 주 버전에서 하는 것이 원칙이지만, **2.x 동안은 잘못되거나 안전하지 않은 동작을 바로잡기 위해 부 버전에도 깨지는 변경이 들어갈 수 있습니다.**
  그런 변경은 모두 [CHANGELOG](./CHANGELOG.ko.md)의 **⚠️ 호환성**·**⚠️ 동작 변경** 절에 대처 방법과 함께 적으므로, 부 버전을 올리기 전에 이 절을 확인하십시오.
- **2.2.0 이 그런 배포입니다**: 검증기 클래스가 더 이상 `Serializable` 이 아니고, 여러 동작이 바뀝니다(예: `2024-02-30` 같은 없는 날짜를 이제 거부). [CHANGELOG](./CHANGELOG.ko.md)를 참고하십시오.
- `s2.validator.js` 는 서버 라이브러리와 같은 배포판의 것을 쓰십시오. 규칙 JSON 이 스크립트가 지원하는 것보다 새 버전이면 콘솔에 경고합니다.

---

## 📜 라이선스 및 저작권 (License & Copyright)

본 라이브러리는 **Apache License 2.0** 하에 제공됩니다. 사용자는 라이선스의 의무 사항(저작권 고지, 소스 코드 공개 범위 등)을 준수하는 조건 하에 자유롭게 사용, 수정 및 재배포가 가능합니다. 상세한 조건은 **[LICENSE](./LICENSE)** 파일을 반드시 확인해 주세요.

- **저작권 2020 - 2026 devers2 (이승수, 대한민국 대전)**
- 문의: [eseungsu.dev@gmail.com](mailto:eseungsu.dev@gmail.com)

**제3자 라이브러리 고지:** 본 프로젝트는 외부 라이브러리를 사용합니다. 상세한 제3자 라이브러리 고지사항은 **[licenses/NOTICE](./licenses/NOTICE)** 파일을 참조해 주세요.

---

[//]: # 'S2_DEPS_INFO_START'

---

**특정 기능(예: S2BindValidator)을 사용하려면 런타임에 다음 의존성을 엔드유저 프로젝트에 명시적으로 추가해야 합니다.** 이 의존성이 누락되면 런타임에 `java.lang.NoClassDefFoundError`가 발생합니다.

**[Gradle 사용자]**

```groovy
dependencies {
    // 선택적 기능을 위한 필수 런타임 의존성
    implementation 'com.github.ben-manes.caffeine:caffeine:3.3.1'
    implementation 'org.springframework:spring-context:6.2.19'
    implementation 'org.springframework.boot:spring-boot-autoconfigure:3.5.16'
    implementation 'jakarta.validation:jakarta.validation-api:3.1.1'
    implementation 'jakarta.persistence:jakarta.persistence-api:3.2.0'
}
```

[//]: # 'S2_DEPS_INFO_END'
