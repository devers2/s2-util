# s2-validator — Unified Dynamic Validation Library (s2-util)

🌐 **English** | [한국어](./README.ko.md)

[![Maven Central](https://img.shields.io/maven-central/v/io.github.devers2/s2-validator?color=brightgreen&label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.devers2/s2-validator)
[![Java 17+](https://img.shields.io/badge/Java-17%2B-blue?logo=openjdk)](https://openjdk.org/)
[![License](https://img.shields.io/badge/License-Apache%202.0-orange.svg)](../LICENSE)

> 📦 Part of the **[s2-util suite](../README.md)**.
> 📖 For the comprehensive architecture and end-to-end integration guide, see the **[Developer Manual (MANUAL.md)](../MANUAL.md)**.
> Works seamlessly with companion library **[`s2-kit`](https://github.com/devershq/s2-kit)** for extended pagination, file management, and Spring utilities.

---

## 📖 Overview

The **s2-validator** module is a unified cross-platform validation framework that enables single-configuration validation rules for both server and client environments. It provides a fluent, chainable API supporting comprehensive validation rules, conditional validation, complex custom rules, and full internationalization support (i18n). The module excels at validating nested objects with dot notation (e.g., `user.address.street`) and collection items (e.g., `items[0]`), making it ideal for complex DTO/VO hierarchies.

---

## 🥊 Why s2-validator? (vs Bean Validation)

Standard Bean Validation (Jakarta Validation / Hibernate Validator) is strong at simple constraints and standard integrations. s2-validator covers what it leaves out — **browser validation, short conditional rules, Korean business rules and rules kept as data** — and the two can be used together.

| Item | Standard Bean Validation (Jakarta Validation) | s2-validator |
| :--- | :--- | :--- |
| **Conditional rules**<br>_(B required if A)_ | Groups, `@GroupSequenceProvider` or a class-level constraint (verbose) | `.when("type", "VIP").rule(REQUIRED)` |
| **Cross-field rules**<br>_(password confirm, date ranges)_ | Write a class-level constraint and bind it to the field with `addPropertyNode` | Built-in `EQUALS_FIELD`, `DATE_AFTER`, `DATE_BEFORE`; messages use the other field's label |
| **Browser validation** | Server only; the UI re-implements the rules in JS/TS (Zod, ...) | The same rules exported as JSON and checked by `s2.validator.js`. **Also generated from existing Bean Validation annotations** (`S2BeanValidation`) |
| **Korean business rules & particles** 🇰🇷 | Write your own (rules, a consonant-aware `MessageInterpolator`) | Resident, business and alien registration numbers, phone and postal codes, byte length, ... built in; `{0\|은}` postposition auto-completion |
| **Rules as data** | Fixed in class annotations | Read and write JSON (database, configuration), validate a `Map` without a DTO, several rule sets per DTO (per screen or role) |
| **Where rules live, field names** | Annotations on the field, so **a field name cannot be misspelled** | Field names are strings; the companion plugin checks paths and criteria at build time |
| **Ecosystem** | **The standard.** Works with Spring `@Valid`, method validation, JPA, OpenAPI docs and more | Spring `BindingResult` and `@Valid` (`SmartValidator`) integration; works alongside Bean Validation |

### 🧭 When to use

**s2-validator fits when**
- A server-rendered web app (Thymeleaf, JSP) should validate the UI and the server with the same rules
- Screens have many conditional rules ("B required if A", per-row conditions in lists)
- You need Korean business rules (resident and business numbers, phone and postal codes, byte length) and natural Korean messages
- Rules live in a database or configuration, differ per screen or role for one DTO, or a `Map` is validated without a DTO

**Bean Validation is enough when**
- There is only a REST API and the frontend team owns UI validation
- Constraints are simple (required, length, format)
- Standard integrations matter most: method parameters, JPA entities, generated OpenAPI docs

**Using both**
- Both can live in one project — for example Bean Validation for API and entity constraints, s2-validator for user-facing forms whose rules are shared with the browser.
- **Forms already using Bean Validation**: keep the annotations, generate browser rules with `S2BeanValidation`, and add only the rules Bean Validation lacks to the `@Valid` flow with `S2SpringValidator` ([Section 2.9](#29-using-with-bean-validation-s2beanvalidation-s2springvalidator)).
- Check a given rule on one side only; checking the same rule on both sides can report the same error twice.

---

## ✨ Key Features

1. **Fluent Validation Chain API**
   - Natural, readable validation rules: `.field("fieldName").rule(S2RuleType.REQUIRED).ko("필수입력").en("Required")`
   - Chainable methods for sequential rule application
   - Chain multiple rules: Validate multiple fields or apply multiple rules to a single field (e.g., REQUIRED and LENGTH)
   - `when()` conditional validation: Apply rules only when conditions are met

2. **Performance Optimization**
   - **High-Performance Reflection with Method Handles**: MethodHandles for field access are cached, so repeated calls skip the usual reflective lookups (and can be inlined by the JIT)
   - **Intelligent Caching with Caffeine**: W-TinyLFU algorithm for optimal hit rates; Prevents data eviction during traffic spikes; Automatic cache optimization
   - **Java Version-Adaptive Thread Factory**: Virtual Thread support for Java 21+; Optimized platform thread pools for earlier versions
   - **Pattern Caching**: Regex patterns cached to reduce compilation overhead on repeated validations

3. **30+ Built-in Rule Types (S2RuleType)**
   - **Basic**: REQUIRED, ASSERT_TRUE, ASSERT_FALSE, EQUALS_FIELD
   - **String**: LENGTH, MIN_LENGTH, MAX_LENGTH, REGEX
   - **Numeric**: MIN_VALUE, MAX_VALUE, NUMBER, MIN_BYTE, MAX_BYTE
   - **Count**: MIN_SIZE, MAX_SIZE (collections, checkbox groups, multi-selects)
   - **Format**: EMAIL, INTERNATIONAL_TEL_NO, LOGIN_ID, PASSWORD
   - **Korea-specific Format** 🇰🇷: MPHONE_NO, TEL_NO, ZIP, BIZRNO, NWINO, JUMIN, PASSWORD_ANSWR
   - **Date**: DATE, DATE_AFTER, DATE_BEFORE
   - **Structure**: NESTED, EACH
   - **Text**: TEXT_INTACT, TEXT_COMBINE
   - **Custom**: CustomRule for application-specific validation logic

4. **Cross-Platform Validation**
   - Single configuration for server-side validation (Java)
   - Generate client-side validation rules (JavaScript, TypeScript, etc.)
   - Consistent validation behavior across platforms
   - Message template support for unified error messaging

5. **Advanced Nested Object Support**
   - Dot notation: `user.address.street`, `employee.department.manager.name`
   - Bracket notation: `items[0].name`, `matrix[1][2]`, `users[0].roles[1]`
   - Mixed notation: `company.departments[0].employees[1].salary`
   - Automatic handling of Optional, List, and Array traversal
   - Support for both immediate and lazy validation

6. **Comprehensive Internationalization (i18n)**
   - Default built-in messages for Korean and English on every rule
   - Custom message overrides via `.ko()` and `.en()` methods
   - Custom locale support via `.message(String, Locale)` method (e.g., Japanese, Chinese, etc.)
   - `S2ResourceBundle` integration for centralized message management
   - Message parameter substitution: `{0}`, `{1}` for field names and rule values
   - Labels as message keys: write `.field("email", "#{term.email}")` and the label becomes the text for the request locale (Spring `MessageSource` → validation bundle); Korean postpositions follow it (manual 4-1)
   - Korean postposition auto-completion: `{0|은}`, `{0|이}`, `{0|을}`, `{0|과}`, `{0|로}` automatically completes to the grammatically correct particle (specifying one particle completes the pair, e.g. "이" -> "이/가"; paired slash notation is excluded to prevent pairing errors)

7. **Custom & Conditional Validation**
   - Functional interfaces (`Predicate`, `BiPredicate`) for user-defined validation logic
   - Reusable validation rules as standalone objects
   - `when()` with `and()` for complex AND conditions
   - Multiple `when()` chains for OR logic

8. **Error Handling & Reporting**
   - Comprehensive error information: field name, error code, error message, default message
   - Consumer-based error handler for flexible error processing
   - Fail-fast mode vs. collect-all-errors mode
   - Circular reference detection for safe nested object validation

9. **Spring Framework Integration (Optional)**
   - `S2BindValidator` for Spring Data Binding with `BindingResult`
   - `S2SpringValidator` (a Spring `SmartValidator`) registered with `@InitBinder` runs with Bean Validation on `@Valid`
   - `validateAll(...).toMap()` for REST responses, in the same `{field: [messages]}` shape as the browser
   - Supplier pattern for lazy evaluation and convenient rule management
   - Unified validation rules: Same ruleset for both server and client
   - Standard Spring error handling with automatic error field binding

10. **Bean Validation Bridge (Optional)**
    - `S2BeanValidation`: converts existing annotations (`@NotBlank`, `@Size`, `@Pattern`, `@Valid`, ...) into browser rules
    - Converts only constraints that are never stricter than Bean Validation; the rest are reported as server-only
    - Needs `jakarta.validation-api` only for this feature (optional dependency)

---

## 🚀 Quick Start

### 1. Installation

Add the following dependency to your `build.gradle` or `pom.xml`.

**[Gradle]**

```groovy
dependencies {
    implementation 'io.github.devers2:s2-validator:2.2.1'

    // (Optional) Required only when using Spring integration (S2BindValidator)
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

#### Optional: `s2-validator-plugin` (Compile-Time Static Analysis & Dead Code Prevention)

You can optionally add the **`s2-validator-plugin`** Gradle plugin to perform AST-based static source code analysis **at build time**:
- **Field Name Validation**: Catches typos and refactoring regressions in `.field("name")` against target DTO classes.
- **Chaining Completeness Check (Dead Code Prevention)**: Detects incomplete validator chains where terminal methods are missing (`of()` without `.validate()`, `builder()` without `.build()`, `check()` without `.validate()`) and fails the build immediately.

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
> This is a **Gradle plugin**, not a library dependency. Add it to the `plugins {}` block, **not** the `dependencies {}` block. Maven is not supported.

---

### 2. Usage

S2Validator supports two primary execution patterns:
1. **Standalone Backend Validation (No Client Setup)**: Immediate inline validation via `S2Validator.of(...)` — perfect for REST APIs, batch jobs, and service layers.
2. **Full-Stack Form Synchronization (Server + Client)**: Define rules once and bind to Spring `BindingResult` + browser tooltips via `S2BindValidator` (see [Section 2.7](#27-spring-framework-integration-s2bindvalidator)).
3. **On Top of Bean Validation**: Generate browser rules from existing annotations and add only the missing rules to the `@Valid` flow (see [Section 2.9](#29-using-with-bean-validation-s2beanvalidation-s2springvalidator)).

#### 2.1. Basic Validation (Immediate Mode vs. Blueprint Mode)

- **Immediate Mode (`S2Validator.of`)**: Perform one-off validation directly on a target object (DTO/VO or Map) with zero client setup. If `.rule(...)` is omitted, `S2RuleType.REQUIRED` is enforced automatically.
  - Call `.validate()` directly to throw an `S2ValidationException` immediately on the first error (Fail-Fast mode).
  - Pass an error handler (`Consumer<S2ValidationError>`) to collect all errors without throwing exceptions.
- **Blueprint / Builder Mode (`S2Validator.builder`)**: Define a reusable validation blueprint. Built `S2Validator` instances are thread-safe and can be cached and reused across requests for optimal performance in high-concurrency environments.

##### Immediate Mode (`S2Validator.of`)

```java
Map<String, Object> data = new HashMap<>();
data.put("userId", "admin");
data.put("email", "test@s2.kr");
data.put("birthDate", "20250101");

// 1) Fail-fast mode: Throws S2ValidationException immediately on the first failure
// Ideal when client integration is not required (e.g., REST APIs, service layer)
S2Validator.of(data)
    .field("userId", "User ID") // Rule omitted -> REQUIRED by default
    .field("email", "Email").rule(S2RuleType.EMAIL) // Specifying rules disables default REQUIRED (optional); add REQUIRED explicitly if needed
    .field("birthDate", "Birth Date").rule(S2RuleType.REQUIRED).rule(S2RuleType.DATE)
    .validate();

// 2) Collect-all mode: Collect all errors with an error handler without throwing
List<S2ValidationError> errors = new ArrayList<>();
boolean isValid = S2Validator.of(data)
    .field("userId", "User ID")
    .field("age", "Age").rule(S2RuleType.MIN_VALUE, 19)
    .field("email", "Email").rule(S2RuleType.EMAIL)
    .validate(errors::add, Locale.ENGLISH);

if (!isValid) {
    errors.forEach(err -> System.out.println(err.fieldName() + ": " + err.defaultMessage()));
}
```

##### Blueprint / Builder Mode (`S2Validator.builder`)

```java
// Define reusable validator blueprint
S2Validator<UserVO> userValidator = S2Validator.<UserVO>builder()
    .field("userId", "User ID").rule(S2RuleType.REQUIRED)
    .field("userPw", "Password").rule(S2RuleType.MIN_LENGTH, 8)
    .field("email", "Email").rule(S2RuleType.EMAIL)
    .build();

// Reuse across requests and threads safely
UserVO user = new UserVO();
user.setUserId("user01");
user.setUserPw("pass1234");
user.setEmail("user01@s2.kr");

List<S2ValidationError> errors = new ArrayList<>();
boolean isValid = userValidator.validate(user, errors::add, Locale.ENGLISH);
```

---

#### 2.2. Single Value Check (`S2Validator.check`)

Quickly validate an individual value or variable without creating a DTO or Map:
- **Boolean Mode (`check(value)`)**: Returns `true`/`false` without throwing exceptions.
- **Exception Mode with Label (`check(value, label)`)**: Throws `S2ValidationException` with a localized message on failure.
- **Custom Predicate (Server-Only)**: Validate with custom lambda functions (executed on the server side).

```java
// 1) Boolean Mode: returns true/false without throwing exceptions
boolean isValidEmail = S2Validator.check("test@s2.kr")
    .rule(S2RuleType.REQUIRED)
    .rule(S2RuleType.EMAIL)
    .validate();

// 2) Exception Mode with Label: throws S2ValidationException on failure
S2Validator.check(userInput, "Name")
    .rule(S2RuleType.REQUIRED) // Uses default message or .en() for customization
    .validate();

// 3) Custom Predicate validation (Server-Only: executed on the server, not serialized to JS)
boolean isAdult = S2Validator.check(25)
    .rule((Integer age) -> age >= 19)
    .validate();
```

---

#### 2.3. Cross-Field Validation

Validate relationships between multiple fields (e.g., date ranges, password confirmation):
- **Type-based rules**: Use built-in rules like `DATE_AFTER`, `DATE_BEFORE`, and `EQUALS_FIELD` (synchronized to both server and client).
- **BiPredicate custom rule (Server-Only)**: Access both the field value and the entire target object `(value, target) -> boolean`.

```java
Map<String, Object> form = new HashMap<>();
form.put("startDate", "2025-01-01");
form.put("endDate", "2025-01-10");
form.put("password", "s2secret123");
form.put("confirmPassword", "s2secret123");

// 1) Built-in type-based cross-validation (Supported on both server and client)
S2Validator.of(form)
    .field("startDate", "Start Date").rule(S2RuleType.DATE_BEFORE, "endDate")
    .field("endDate", "End Date").rule(S2RuleType.DATE_AFTER, "startDate")
    .field("confirmPassword", "Confirm Password").rule(S2RuleType.EQUALS_FIELD, "password")
    .validate(errors::add, Locale.ENGLISH);

// 2) Custom cross-validation with BiPredicate (Server-Only: not serialized to client JS)
S2Validator.of(form)
    .field("confirmPassword", "Confirm Password")
        .rule(S2RuleType.REQUIRED)
        .rule((value, target) -> {
            String password = S2Util.getValue(target, "password", "");
            return password.equals(value);
        }).en("{0} must match original password.")
    .validate(errors::add, Locale.ENGLISH);
```

> ⚠️ **Server-Only Validation Note**: Custom lambda rules (`Predicate`, `BiPredicate`) are executed exclusively on the server side (Java JVM) and are not serialized into client-side JSON rules. For rules that require parity across client and server, use built-in rules or `S2RuleType.REGEX`.

---

#### 2.4. Conditional Validation (`when`, `and`)

Apply validation rules only when specified conditions are met (`String`, `Boolean`, `Number`, etc.):
- **Single condition**: `.when("fieldName", value)`
- **AND condition**: `.when(...).and(...)`
- **OR condition**: Multiple `.when(...)` chains

```java
S2Validator<Map<String, Object>> validator = S2Validator.<Map<String, Object>>builder()
    // Simple condition: required only when isPremium == true
    .field("premiumEmail", "Premium Email")
        .when("isPremium", true)
        .rule(S2RuleType.REQUIRED)

    // AND condition: useAdvanced == 'Y' AND advancedMode == 'FULL'
    .field("advancedOption", "Advanced Option")
        .when("useAdvanced", "Y").and("advancedMode", "FULL")
        .rule(S2RuleType.REQUIRED)

    // OR condition: useAdvanced == 'Y' OR isTest == 'true'
    .field("otherOption", "Other Option")
        .when("useAdvanced", "Y").when("isTest", "true")
        .rule(S2RuleType.REQUIRED)
    .build();
```

---

#### 2.5. Nested Objects & Collections

Effortlessly navigate and validate complex hierarchical structures:
- **Dot Notation (`user.address.street`) & Bracket Notation (`items[0].name`)**
- **Wildcard Syntax (`products[].name`)**: Automatically iterates and validates every element in a collection or array. Supports per-item conditional validation (e.g., `.when("products[].type", "NORMAL")`).
- **Recursive Sub-Validators (`NESTED` & `EACH`)**: Validate single nested objects (`NESTED`) or collection items (`EACH`) using child validator blueprints.

```java
// 1) Dot Notation & Bracket Notation
S2Validator<Map<String, Object>> dotValidator = S2Validator.<Map<String, Object>>builder()
    .field("user.address.street", "Street Address").rule(S2RuleType.REQUIRED)
    .field("users[0].name", "First User Name").rule(S2RuleType.REQUIRED)
    .build();

// 2) Wildcard Syntax: automatically iterates collection / array items
S2Validator<Map<String, Object>> wildcardValidator = S2Validator.<Map<String, Object>>builder()
    .field("products[].name", "Product Name").rule(S2RuleType.REQUIRED)
    .field("products[].price", "Price").rule(S2RuleType.MIN_VALUE, 0)
    .when("products[].type", "NORMAL") // Per-item conditional validation supported
    .build();

// 3) Recursive Sub-Validators (NESTED & EACH)
S2Validator<AddressVO> addressValidator = S2Validator.<AddressVO>builder()
    .field("zipCode", "Postal Code").rule(S2RuleType.REQUIRED)
    .field("street", "Street Address").rule(S2RuleType.REQUIRED)
    .build();

S2Validator<ItemVO> itemValidator = S2Validator.<ItemVO>builder()
    .field("itemId", "Item ID").rule(S2RuleType.REQUIRED)
    .field("quantity", "Quantity").rule(S2RuleType.MIN_VALUE, 1)
    .build();

S2Validator<OrderVO> orderValidator = S2Validator.<OrderVO>builder()
    .field("orderId", "Order ID").rule(S2RuleType.REQUIRED)
    .field("shippingAddress", "Shipping Address").rule(S2RuleType.NESTED, addressValidator) // Single nested object
    .field("items", "Order Items").rule(S2RuleType.EACH, itemValidator)                   // Collection / array elements
    .build();
```

---

#### 2.6. Built-in Messages & Localization

- **Default Built-in Messages**: Every built-in rule in `S2RuleType` already provides default messages for both English and Korean out-of-the-box (e.g., `REQUIRED` generates `"{0} is required."` for English, and `"{0|은} 필수 입력 항목입니다."` for Korean). **You do not need to call `.en()` or `.ko()` in standard situations.**
- **Custom Messages (`.en()`, `.ko()`)**: Use `.en("...")` or `.ko("...")` only when you need to customize or override the default message for a specific rule.
- **Other Languages (`.message(String, Locale)`)**: For languages other than English and Korean (e.g., Japanese, Chinese, French, etc.), use `.message(String template, Locale locale)` (e.g., `.message("{0}は必須入力項目です。", Locale.JAPANESE)`).
- **Message Placeholders**:
  - `{0}`: Field label (e.g., "User ID", "Username").
  - `{1}`: Rule criteria value (e.g., minimum length, numeric threshold).
- **Korean Postposition Auto-Completion Support**: Specifying any particle like `{0|은}`, `{0|이}`, `{0|을}`, `{0|과}`, `{0|로}` automatically completes to the grammatically correct Korean particle based on whether `{0}` ends with a final consonant (paired slash notations like `이/가` are excluded to eliminate pairing errors).
- **Global ResourceBundle**: Centralize messages across the application using `S2Validator.setValidationBundle("messages/validation")`.

```java
S2Validator<UserVO> validator = S2Validator.<UserVO>builder()
    // 1) Default message usage: No .en()/.ko() needed!
    //    EN -> "User ID is required." | KO -> "User ID는 필수 입력 항목입니다."
    .field("userId", "User ID").rule(S2RuleType.REQUIRED)

    // 2) Custom message override via .en(), .ko()
    .field("userPw", "Password")
        .rule(S2RuleType.MIN_LENGTH, 8)
            .en("{0} must be at least {1} characters for security.")
            .ko("{0|은} 보안을 위해 최소 {1}자 이상이어야 합니다.")

    // Support for other languages via .message(String, Locale)
    .field("email", "Email")
        .rule(S2RuleType.EMAIL)
            .message("{0}の形式が正しくありません。", Locale.JAPANESE)
            .message("{0}格式不正确。", Locale.SIMPLIFIED_CHINESE)
    .build();

// Global ResourceBundle integration (e.g., messages/validation_en.properties)
S2Validator.setValidationBundle("messages/validation");
```

---

#### 2.7. Spring Framework Integration (`S2BindValidator`)

Seamlessly bridges `s2-validator` validation with Spring MVC's `BindingResult`, and exposes the exact same server rules to client-side JavaScript (`s2.validator.js`) via `getRulesJson()`.

```java
@Controller
@RequestMapping("/member")
public class MemberController {

    // Validation rules (one definition shared by GET and POST)
    private S2Validator<MemberDTO> memberRules() {
        return S2Validator.<MemberDTO>builder()
            .field("userId", "User ID").rule(S2RuleType.REQUIRED)
            .field("userPw", "Password").rule(S2RuleType.MIN_LENGTH, 8)
            .field("confirmPw", "Confirm Password")
                .rule(S2RuleType.REQUIRED)
                .rule(S2RuleType.EQUALS_FIELD, "userPw") // built-in rule: validated on both server and client
                .en("Passwords do not match.")
            .field("email", "Email").rule(S2RuleType.EMAIL)
            .build();
    }

    // Bind once and share it between GET and POST (the request locale is applied on each call)
    private final S2BindValidator.BoundContext<MemberDTO> joinValidator = S2BindValidator.bind(memberRules());

    // GET: Pass rules JSON to the view for client-side validation
    @GetMapping("/join")
    public String joinForm(Model model) {
        model.addAttribute("member", new MemberDTO());
        // Generate JSON metadata for client-side s2.validator.js
        String rulesJson = joinValidator.getRulesJson();
        model.addAttribute("validationRules", rulesJson);
        return "member/join";
    }

    // POST: Execute server-side validation and automatically bind to BindingResult
    @PostMapping("/join")
    public String joinSubmit(@ModelAttribute MemberDTO member, BindingResult result, Model model) {
        // Execute server validation: automatically registers field errors to BindingResult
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

##### Client-Side View Integration (Thymeleaf & HTML Guide)

###### 1) HTML Form Markup

Bind the JSON rules string passed from the controller to the form's `th:data-s2-rules` attribute:

```html
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head>
    <meta charset="UTF-8">
    <title>Member Registration</title>
</head>
<body>
    <h2>Join Us</h2>

    <!-- Pass the server-generated JSON rules via th:data-s2-rules -->
    <form id="joinForm" th:action="@{/member/join}" method="post"
          th:object="${member}" th:data-s2-rules="${validationRules}">

        <div>
            <label for="userId">User ID:</label>
            <input type="text" id="userId" th:field="*{userId}" />
            <span th:errors="*{userId}" style="color: red;"></span>
        </div>

        <div>
            <label for="userPw">Password:</label>
            <input type="password" id="userPw" th:field="*{userPw}" />
            <span th:errors="*{userPw}" style="color: red;"></span>
        </div>

        <div>
            <label for="confirmPw">Confirm Password:</label>
            <input type="password" id="confirmPw" th:field="*{confirmPw}" />
            <span th:errors="*{confirmPw}" style="color: red;"></span>
        </div>

        <button type="submit">Sign Up</button>
    </form>

    <!-- Import s2.validator.js -->
    <script type="module" th:src="@{/s2-util/js/s2.validator.js}"></script>
</body>
</html>
```

###### 2) JavaScript Import & Static Resource Mechanism

> [!NOTE]
> **Why does importing `s2.validator.js` work without copying any files?**
>
> According to the Servlet 3.0+ specification and Spring Boot's default static resource handling conventions, all files located inside a library JAR's `META-INF/resources/` directory are automatically served as static web resources from the root (`/`) path.
>
> Because `s2.validator.js` is packaged inside `s2-validator.jar` at `META-INF/resources/s2-util/js/s2.validator.js`, you do not need to download or copy the file to your project's `static` folder. The browser can access it directly via `/s2-util/js/s2.validator.js`!

**Recommended Import Methods:**

- **Option A (Recommended - Thymeleaf `th:src`)**:
  Handles dynamic deployment context paths (e.g., `/`, `/my-app`) automatically via Thymeleaf's `@{...}` syntax:
  ```html
  <script type="module" th:src="@{/s2-util/js/s2.validator.js}"></script>
  ```

- **Option B (Inline Script Dynamic Import)**:
  Dynamically imports the module within an inline script block using Thymeleaf's evaluated context path:
  ```html
  <script type="module" th:inline="javascript">
      const contextPath = /*[[@{/}]]*/ '';
      import(`${contextPath.endsWith('/') ? contextPath : contextPath + '/'}s2-util/js/s2.validator.js`);
  </script>
  ```

- **Option C (Import Map for Modular / AJAX Usage)**:
  Defines an import map for clean ES module imports, especially useful for manual AJAX validation:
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
      // Use S2Validator where needed
  </script>
  ```

###### 3) Zero-Code Client Automatic Validation

When `s2.validator.js` is loaded, `initS2Validator()` runs automatically. You do **not** need to write any JavaScript code; everything happens out-of-the-box:

1. **Disables Native Validation (`noValidate`)**: Automatically sets `form.noValidate = true` on all forms with `data-s2-rules` to prevent browser raw English tooltips, using `MutationObserver` to also cover dynamic forms (SPAs, modals, AJAX).
2. **Intercepts Submit Events**: Listens for document-level form submissions (clicks or Enter key) and parses the JSON rules. A clicked button with `formnovalidate` submits without validation, as in HTML (step navigation, add-row buttons).
3. **Blocks Submit & Focuses First Error**: If any validation fails, calls `e.preventDefault()`, automatically focuses the first invalid element, and displays the localized error message using the browser's native tooltip via `form.reportValidity()`.
4. **Real-time Error Reset**: Automatically clears the error state (`setCustomValidity('')`) as soon as the user starts typing (`input`) or changes selection (`change`).

###### 4) Practical Tips for Beginners

- **Tip 1: Manual Validation for AJAX / Fetch**:
  When submitting data via `fetch` or `axios` instead of standard form submission, invoke `S2Validator.validate()` directly:
  ```html
  <script type="module" th:inline="javascript">
      const contextPath = /*[[@{/}]]*/ '';
      const { S2Validator } = await import(`${contextPath.endsWith('/') ? contextPath : contextPath + '/'}s2-util/js/s2.validator.js`);

      document.getElementById('ajaxSubmitBtn').addEventListener('click', async () => {
          // Run form validation (focuses first error and shows tooltip automatically)
          const errors = S2Validator.validate('#joinForm');

          // Abort if errors exist
          if (Object.keys(errors).length > 0) {
              console.warn('Validation errors:', errors);
              return;
          }

          // Proceed with AJAX request if valid
          const formData = new FormData(document.getElementById('joinForm'));
          const response = await fetch('/api/member/join', {
              method: 'POST',
              body: formData
          });
      });
  </script>
  ```

- **Tip 2: Proxy Error Elements for Hidden Inputs (`{fieldName}_error`)**:
  Hidden inputs (`<input type="hidden">`) or custom UI widgets cannot show browser native tooltips. Add a proxy element named `{fieldName}_error` (e.g., a `span` or `div`), and S2Validator will automatically populate it with the error message text:
  ```html
  <!-- Hidden input -->
  <input type="hidden" name="profileImage" />

  <!-- Proxy error element for displaying error text -->
  <span name="profileImage_error" style="color: red; font-size: 12px;"></span>
  ```

---

#### 2.8. Compile-Time Static Analysis & Chaining Completeness (`s2-validator-plugin`)

When you add the optional **`s2-validator-plugin`** (see [Installation](#1-installation)), the plugin performs **static analysis (AST-based)** of your project's source code **before `compileJava`** runs. It inspects every `.field("fieldName")` call to verify that the field exists on the target class, and verifies that every validator chain is properly terminated with `.validate()` or `.build()`.

**What it catches:**

- **Field Name Typos**: Misspelling field names (e.g., `.field("userNaem")` when the actual field is `userName`)
- **Non-existent Field References**: Referencing fields that do not exist on the target DTO/VO class
- **Refactoring Regressions**: Outdated field references left after renaming or refactoring DTO fields
- **Incomplete Chaining (Dead Code)**:
  - Omitting `.validate()` on `S2Validator.of(...)` chains — validation is **never executed**
  - Omitting `.build()` on `S2Validator.builder()` chains — validator is **never created**
  - Omitting `.validate()` on `S2Validator.check(...)` chains — check is **never performed**

**Example — build fails immediately with clear error reporting:**

```
> Task :compileJava FAILED

[S2Validator Field Check Error]
❌ 1 file(s) contained invalid field names.
  📄 src/main/java/com/example/UserController.java
    ⚠️  Line 42: 'address' (method: field) field not found in UserDTO

[S2Validator Chaining Error]
🚫 1 file(s) contained 1 incomplete chaining error(s) (Dead Code).
   Validation logic is NEVER executed unless properly terminated!
  📄 src/main/java/com/example/UserService.java
    🚫 Line 28: S2Validator.of() chain does not end with .validate() (dead code)
```

**Key behaviors:**

- Zero configuration required — auto-activates on `compileJava`, `check`, and `bootRun` tasks
- Supports class inheritance: checks fields declared in parent classes as well
- Chaining completeness check: prevents dead validation code from reaching production
- Works in multi-project builds
- Built against s2-validator 2.2.0 (every check on 2.0.0 or later, the field name check on 1.1.0 or later, rules added later are skipped); requires Java 17+, Gradle 8.0+

For full plugin documentation, see the [`s2-validator-plugin` README](../s2-validator-plugin/README.md).

#### 2.9. Using with Bean Validation (`S2BeanValidation`, `S2SpringValidator`)

This is how to put s2-validator **on top of** forms already validated with Bean Validation. The annotations and `@Valid` stay as they are.

1. **Browser validation** — `S2BeanValidation` converts the DTO's annotations into S2 rules. Attach the rules JSON to the form and `s2.validator.js` checks the same constraints.
2. **Rules Bean Validation lacks** — Define only conditional (`when`), cross-field and Korean business rules in S2 and add them to the `@Valid` flow with `S2SpringValidator`. Errors from both end up in one `BindingResult`.

```java
public class JoinForm {
    @NotBlank @Size(max = 20)   private String name;
    @NotNull @Min(19)           private Integer age;
    @Pattern(regexp = "01[016789]-\\d{3,4}-\\d{4}") private String phone;
    @Size(min = 1, max = 3)     private List<String> interests;
    private String type;        // vipCode is required when "VIP" — needs a class-level constraint in Bean Validation
    private String vipCode;
    private String bizNo;       // business number check digit — no built-in Bean Validation rule
}

@Controller
class JoinController {
    // Only the rules Bean Validation lacks, as S2 rules (conditional, Korean business rules)
    private static final S2Validator<JoinForm> EXTRA = S2Validator.<JoinForm>builder()
            .field("vipCode", "VIP code").when("type", "VIP").rule(S2RuleType.REQUIRED)
            .field("bizNo", "Business No.").rule(S2RuleType.BIZRNO, true)
            .build();

    // Browser rules: converted from the annotations + the same S2 rules
    private static final S2Validator<JoinForm> BROWSER = S2BeanValidation.of(JoinForm.class)
            .labels(Map.of("name", "Name", "age", "Age", "phone", "Mobile", "interests", "Interests"))
            .toBuilder()
            .field("vipCode", "VIP code").when("type", "VIP").rule(S2RuleType.REQUIRED)
            .field("bizNo", "Business No.").rule(S2RuleType.BIZRNO, true)
            .build();

    @InitBinder("joinForm")
    void initBinder(WebDataBinder binder) {
        binder.addValidators(S2SpringValidator.of(JoinForm.class, EXTRA)); // runs with Bean Validation on @Valid
    }

    @GetMapping("/join")
    String form(Model model, Locale locale) {
        model.addAttribute("rules", BROWSER.getRulesJson(locale)); // <form th:data-s2-rules="${rules}">
        return "join";
    }

    @PostMapping("/join")
    String join(@Valid @ModelAttribute JoinForm joinForm, BindingResult result) {
        if (result.hasErrors()) {
            return "join"; // Bean Validation and S2 errors in one BindingResult
        }
        return "redirect:/done";
    }
}
```

- Converted rules are **never stricter than Bean Validation** (the browser never blocks a value the server accepts). Constraints that cannot be converted that way, such as `@Past`, `@Digits` and plain `@Email`, stay server-only; see `serverOnly()` and the log.
- `.practical()` also converts `@NotEmpty`, `@NotNull` on text and plain `@Email` (stricter only for unusual input such as only spaces).
- Set labels with `.labels(Map)` or `.labelResolver(...)`; otherwise the field name is used.
- For REST APIs, `S2Validator.validateAll(target, locale).toMap()` returns errors in the same `{field: [messages]}` shape as the browser.
- For the full mapping table and message rules, see [MANUAL 5-5](../MANUAL.md#5-5-rules-from-bean-validation-annotations-s2beanvalidation).

---

## ⚙️ Requirements

This project is built with **JDK 21**, but it can be used reliably in all environments running **Java 17 or higher**.

---

## 📜 License & Copyright

This library is provided under the **Apache License 2.0**. You are free to use, modify, and distribute this software, provided that you comply with the obligations of the license (such as copyright notice and source code disclosure requirements). For detailed terms and conditions, please refer to the **[LICENSE](./LICENSE)** file.

- **Copyright 2020 - 2026 devers2 (이승수, Daejeon, Korea)**
- Contact: [eseungsu.dev@gmail.com](mailto:eseungsu.dev@gmail.com)

**Third-party Notice:** This project uses external libraries. For detailed third-party license notices, please refer to the **[licenses/NOTICE](./licenses/NOTICE)** file.

---

s2-validator Version: 2.2.1 (2026-12-02)

[//]: # 'S2_DEPS_INFO_START'

---

**To use certain functionalities (e.g., S2BindValidator), the end-user project must explicitly add the following dependencies to be available at runtime.** Failure to include these dependencies will result in a `java.lang.NoClassDefFoundError` at runtime.

**[For Gradle Users]**

```groovy
dependencies {
    // Essential runtime dependencies for optional functionalities
    implementation 'org.springframework:spring-context:6.2.19'
    implementation 'org.springframework.boot:spring-boot-autoconfigure:3.5.16'
    implementation 'jakarta.validation:jakarta.validation-api:3.1.1'
}
```

[//]: # 'S2_DEPS_INFO_END'
