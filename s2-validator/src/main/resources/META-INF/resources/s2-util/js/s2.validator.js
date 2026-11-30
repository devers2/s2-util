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

/**
 * Initializes automatic S2Validator binding.
 * <p>
 * Listens for document-level submit events and automatically validates forms
 * with the data-s2-rules attribute. Automatically executed when the library loads,
 * so no manual invocation is required.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * S2Validator 자동 바인딩 초기화.
 * <p>
 * document 레벨에서 제출(submit) 이벤트를 감지하여, data-s2-rules 속성이 정의된
 * 폼에 대해 자동으로 검증을 수행합니다. 라이브러리 로드 시 기본적으로 자동 실행되므로,
 * 별도로 호출할 필요가 없습니다.
 * </p>
 *
 * @function initS2Validator
 * @example
 * // ⚠️ Both forms below assume the consuming app hasn't disabled/overridden its framework's
 * // default "serve static files from classpath:/META-INF/resources/" behavior (e.g. Spring
 * // Boot's default static resource handling) — that's what actually serves this file.
 * // ⚠️ 아래 두 방식 모두, 소비 프로젝트가 프레임워크의 기본 "classpath:/META-INF/resources/
 * // 정적 파일 서빙"(예: Spring Boot 기본 정적 리소스 핸들링)을 끄거나 오버라이드하지 않았다는
 * // 전제가 있습니다 — 이 파일이 실제로 서빙되는 것도 그 기본 동작 덕분입니다.
 * //
 * // Import only - absolute path. Only works if the app is deployed at the server ROOT
 * // context path ("/"); breaks under any other context path (e.g. "/app").
 * // 임포트만 하면 되지만 절대경로라서, 앱이 서버 루트 컨텍스트 경로("/")로 배포된 경우에만
 * // 동작한다. "/app"처럼 컨텍스트 경로가 있으면 깨진다.
 * import '/s2-util/js/s2.validator.js';
 *
 * // With Thymeleaf (recommended) - @{...} resolves the actual context path at render time,
 * // so this works regardless of the deployment's context path.
 * // With Thymeleaf (권장) - @{...}가 렌더링 시점에 실제 컨텍스트 경로를 채워주므로,
 * // 배포 컨텍스트 경로와 무관하게 항상 동작한다.
 * const contextPath = \/*[[@{/}]]*\/ '';
 * import(`${contextPath.endsWith('/') ? contextPath : contextPath + '/'}s2-util/js/s2.validator.js`);
 *
 * <form id="myForm" th:data-s2-rules="${rules}">
 *   ...
 * </form>
 */
export const initS2Validator = () => {
  if (typeof document === 'undefined' || isS2ValidatorInitialized) return;

  // 네이티브 제약(required, pattern, type="email" 등)이 하나라도 걸려 있으면, 브라우저가 submit
  // 이벤트 자체를 발생시키지 않고(스펙상 "제약 조건 대화형 검증" 단계에서 자체 차단) 자체 기본
  // 메시지만 띄운 뒤 끝나버린다. 그러면 아래 submit 리스너가 아예 실행되지 않아 S2Validator의
  // 커스텀 메시지는커녕 같은 폼의 다른 필드 검증까지 통째로 건너뛰게 된다. data-s2-rules가 붙은
  // 폼은 noValidate를 강제하여 네이티브 검증이 끼어들지 못하게 하고, 이 라이브러리가 검증을 전담한
  // 뒤 setCustomValidity()+reportValidity()로 동일한 네이티브 UI를 그대로 활용한다. |
  // If a field carries any native constraint (required, pattern, type="email", ...), the browser
  // blocks the submit event entirely during its own "interactively validate the constraints" step
  // and shows only its own default message — so the submit listener below never runs at all,
  // silently skipping validation for every other field in the form too, not just that one. Forms
  // with data-s2-rules get noValidate forced on so native validation can never intercept; this
  // library then owns validation end-to-end while still reusing the same native UI via
  // setCustomValidity()+reportValidity().
  const disableNativeValidation = (form) => {
    if (form instanceof HTMLFormElement) {
      form.noValidate = true;
    }
  };

  // 페이지 로드 시점에 이미 존재하는 폼 처리
  document.querySelectorAll('form[data-s2-rules]').forEach(disableNativeValidation);

  // 이후 동적으로 추가되거나(SPA/AJAX) data-s2-rules 속성이 나중에 붙는 폼까지 확실하게 커버함.
  // "사용자가 제출 전 필드를 먼저 포커스한다"처럼 상호작용 타이밍에 기대는 방식은, 필드를 한 번도
  // 건드리지 않고 곧장 제출 버튼만 누르는 극단적인 경우 놓칠 수 있어 채택하지 않는다. 대신
  // MutationObserver로 DOM 삽입/속성 변경 시점에 직접, 확정적으로 처리한다. | Also reliably covers
  // forms added dynamically (SPA/AJAX) or that get data-s2-rules set later. A timing-based
  // approach (e.g. "the user focuses a field before submitting") can miss the case where the user
  // never touches any field and goes straight for the submit button, so a MutationObserver is used
  // instead to react deterministically to DOM insertion / attribute changes.
  const scanAndDisable = (root) => {
    if (root.matches?.('form[data-s2-rules]')) disableNativeValidation(root);
    root.querySelectorAll?.('form[data-s2-rules]').forEach(disableNativeValidation);
  };

  const observer = new MutationObserver((mutations) => {
    for (const mutation of mutations) {
      if (mutation.type === 'childList') {
        mutation.addedNodes.forEach((node) => {
          if (node instanceof Element) scanAndDisable(node);
        });
      } else if (mutation.type === 'attributes' && mutation.target instanceof HTMLFormElement) {
        disableNativeValidation(mutation.target);
      }
    }
  });
  observer.observe(document.documentElement, {
    childList: true,
    subtree: true,
    attributes: true,
    attributeFilter: ['data-s2-rules']
  });

  document.addEventListener('submit', (e) => {
    const form = e.target;

    // 선택자에 매칭되는 폼인 경우 자동 검증 수행
    if (form && form instanceof HTMLFormElement && form.matches('form[data-s2-rules]')) {
      // 제출 버튼에 formnovalidate 가 있으면 검증하지 않는다(HTML 표준과 같음) — 단계 이동, 목록 행 더하기·빼기처럼 입력을
      // 서버로 보내 화면만 다시 그리는 버튼 | A submitter with formnovalidate skips validation (same as HTML) — e.g. step
      // navigation or add/remove-row buttons that only re-render the form on the server
      if (e.submitter && e.submitter.hasAttribute('formnovalidate')) return;
      let errors;
      try {
        errors = S2Validator.validate(form);
      } catch (err) {
        // 검증 중 예상하지 못한 오류가 나도 검증 없이 제출되지 않게 막는다(fail-closed) — 이전에는 예외가 그대로 나가
        // preventDefault 가 불리지 않아 폼이 제출됐다
        console.error('[S2Validator] 검증 중 오류가 나서 제출을 막았습니다. | Submission blocked: validation failed with an error.', err);
        e.preventDefault();
        return;
      }

      // 검증 에러가 존재할 경우 전송 중단
      if (Object.keys(errors).length > 0) {
        e.preventDefault();
      }
    }
  });

  // Live validation (opt-in: data-s2-live or setLiveMode) | 실시간 검증 (선택: data-s2-live 또는 setLiveMode)
  document.addEventListener('focusout', onLiveEvent);
  document.addEventListener('change', onLiveEvent);
  document.addEventListener('input', onLiveEvent);

  isS2ValidatorInitialized = true;
};

/**
 * Client-side validation library.
 * <p>
 * Validates form fields based on JSON rules received from the server.
 * Provides comprehensive validation support for various data types and formats.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 클라이언트 측 유효성 검증 라이브러리.
 * <p>
 * 서버에서 받은 JSON 규칙을 기반으로 폼 필드를 검증합니다.
 * 다양한 데이터 타입과 형식에 대한 포괄적인 검증 기능을 제공합니다.
 * </p>
 *
 * @module S2Validator
 */
export const S2Validator = {
  /**
   * Validates the entire form and returns an error object.
   * <p>
   * Can validate based on JSON rules received from the server, or can be used
   * for form validation by passing rule objects directly without server JSON.
   * Integrates with browser's native validation UI via HTML5 Constraint Validation API.
   * </p>
   *
   * <p>
   * <b>[한국어 설명]</b>
   * </p>
   * 전체 폼을 검증하고 에러 객체를 반환합니다.
   * <p>
   * 서버에서 받은 JSON 규칙을 기반으로 검증할 수 있으며, 서버 JSON 없이도 직접 규칙 객체를
   * 전달하여 폼 검증 용도로 사용할 수 있습니다. HTML5 Constraint Validation API를 통해
   * 브라우저의 기본 검증 UI와 통합됩니다.
   * </p>
   *
   * <h3>Supported RuleTypes (지원되는 규칙 타입)</h3>
   * <ul>
   * <li><b>REQUIRED:</b> Required field | 필수 입력</li>
   * <li><b>LENGTH:</b> Exact length | 정확한 길이</li>
   * <li><b>MIN_LENGTH:</b> Minimum length | 최소 길이</li>
   * <li><b>MAX_LENGTH:</b> Maximum length | 최대 길이</li>
   * <li><b>MIN_BYTE:</b> Minimum byte size | 최소 바이트</li>
   * <li><b>MAX_BYTE:</b> Maximum byte size | 최대 바이트</li>
   * <li><b>MIN_VALUE:</b> Minimum value (numeric) | 최소 값 (숫자)</li>
   * <li><b>MAX_VALUE:</b> Maximum value (numeric) | 최대 값 (숫자)</li>
   * <li><b>REGEX:</b> Regular expression (value: regex string) | 정규식 (value: regex 문자열)</li>
   * <li><b>NUMBER:</b> Numeric format | 숫자 형식</li>
   * <li><b>TEXT_INTACT:</b> Text as-is | 텍스트 그대로</li>
   * <li><b>TEXT_COMBINE:</b> Combined text | 텍스트 결합</li>
   * <li><b>MPHONE_NO:</b> Mobile phone number | 휴대폰 번호</li>
   * <li><b>TEL_NO:</b> Telephone number | 전화번호</li>
   * <li><b>INTERNATIONAL_TEL_NO:</b> International telephone number | 국제 전화번호</li>
   * <li><b>EMAIL:</b> Email address | 이메일</li>
   * <li><b>ZIP:</b> Postal code | 우편번호</li>
   * <li><b>LOGIN_ID:</b> Login identifier | 로그인 ID</li>
   * <li><b>PASSWORD:</b> Password | 비밀번호</li>
   * <li><b>PASSWORD_ANSWR:</b> Password answer | 비밀번호 답변</li>
   * <li><b>BIZRNO:</b> Business registration number | 사업자 번호</li>
   * <li><b>NWINO:</b> Workplace management number | 사업장관리번호</li>
   * <li><b>JUMIN:</b> Resident registration number | 주민번호</li>
   * <li><b>DATE:</b> Date format | 날짜 형식</li>
   * <li><b>DATE_AFTER:</b> Date after (value: target field name) | 날짜 이후 (value: targetField 이름)</li>
   * <li><b>DATE_BEFORE:</b> Date before (value: target field name) | 날짜 이전 (value: targetField 이름)</li>
   * <li><b>EQUALS_FIELD:</b> Field equality (value: target field name) | 필드 동등 (value: targetField 이름)</li>
   * <li><b>NESTED:</b> Nested object validation (value: sub-validator) | 중첩 객체 검증 (value: 하위 S2Validator)</li>
   * <li><b>EACH:</b> List/array element iteration validation (value: sub-validator) | 리스트/배열 요소 반복 검증 (value: 하위 S2Validator)</li>
   * </ul>
   *
   * <h3>JSON Structure Example (JSON 구조 예시)</h3>
   * <pre>
   * [
   *   {
   *     "name": "userId",
   *     "label": "아이디",
   *     "rules": [
   *       { "type": "REQUIRED", "value": null, "regex": null, "message": "아이디는 필수입니다." },
   *       { "type": "MIN_LENGTH", "value": 5, "regex": null, "message": "최소 5자 이상 입력하세요." }
   *     ]
   *   },
   *   {
   *     "name": "password",
   *     "label": "비밀번호",
   *     "rules": [
   *       { "type": "PASSWORD", "value": null, "regex": "^(?=.*\\d)(?=.*[a-zA-Z]).{8,}$", "message": "비밀번호 형식이 올바르지 않습니다." },
   *       { "type": "EQUALS_FIELD", "value": "confirmPassword", "regex": null, "message": "비밀번호가 일치하지 않습니다." }
   *     ]
   *   }
   * ]
   * </pre>
   *
   * <p>
   * <b>Note:</b> validationRules can be passed as rulesSource argument or set on the form/child element.
   * </p>
   * <p>
   * <b>참고:</b> validationRules 은 JSON 구조로 rulesSource 인자로 넘겨주거나 폼 또는 하위 엘리먼트에 설정할 수 있습니다.
   * </p>
   * <pre>
   * &lt;form id="saveForm" th:data-s2-rules="${validationRules}"&gt; ... &lt;/form&gt;
   * </pre>
   * <p>
   * <b>Proxy Error Element: (프록시 에러 엘리먼트)</b><br>
   * If validation fails for a hidden field or a field where browser tooltips cannot be shown,
   * you can provide a proxy element with the name <code>"{fieldName}_error"</code> to display the error
   * at the exact UI location you want. This is useful for file uploads or custom UI widgets
   * where the actual input is hidden.
   * <br>
   * 히든 필드나 브라우저 툴팁을 표시할 수 없는 필드의 경우, <code>"{fieldName}_error"</code> 라는 이름의
   * 프록시 엘리먼트를 두어 원하는 화면 위치에 에러를 정확하게 표시할 수 있습니다.
   * 파일 업로드나 커스텀 UI 위젯 등 실제 input이 숨겨진 경우 유용합니다.
   * </p>
   * <pre>
   * &lt;!-- Example: Hidden file input with proxy error element --&gt;
   * &lt;input type="hidden" name="files" ...&gt;
   * &lt;!-- Tooltip: use a transparent input / Text: use span or div --&gt;
   * &lt;input name="files_error" style="width: 1px; opacity: 0;" /&gt;
   * </pre>
   * <p>
   * <b>Auto-Fallback for Hidden Fields: (히든 필드 자동 Fallback)</b><br>
   * If no <code>"{fieldName}_error"</code> proxy is found and no element of the field is rendered (hidden
   * input, or inside a <code>display:none</code> container), S2Validator creates one temporary 1px anchor
   * (see <code>applyFieldError</code>) so that the browser can display a native tooltip instead of failing
   * silently. This anchor is automatically removed on the next validation or when the user interacts with the form.
   * <br>
   * <code>"{fieldName}_error"</code> 프록시가 없고 필드의 어떤 요소도 렌더링되지 않는 경우(히든 입력칸,
   * 또는 <code>display:none</code> 컨테이너 안), S2Validator가 1px 앵커 하나를 임시로 만들어
   * (<code>applyFieldError</code> 참고) 브라우저 네이티브 툴팁이 표시되도록 합니다 (폼 먹통 방지).
   * 이 앵커는 다음 검증 시 또는 사용자 입력 시 자동으로 제거됩니다.
   * </p>
   *
   * @function validate
   * @param {string|HTMLFormElement} formSource - Form element selector or HTMLFormElement object | 검증할 폼 요소의 셀렉터 또는 HTMLFormElement 객체
   * @param {string|Object} [rulesSource] - Validation rules (JSON/Object). If omitted, searches element's data-s2-rules | 검증 규칙(JSON/Object). 생략 시 엘리먼트의 data-s2-rules를 탐색
   * @param {Object} [additionalData] - Additional data for validation (priority: additionalData > DOM). Use this to validate data not present in the form DOM (e.g., file arrays). | 검증을 위한 추가 데이터 (우선순위: additionalData > DOM). 폼 DOM에 없는 데이터(예: 파일 배열)를 검증할 때 사용합니다.
   * @returns {Object} Error object {fieldName: [errorMessages]} – empty object if valid | 에러 객체 {fieldName: [errorMessages]} – 빈 객체 시 유효
   * @example
   * // ⚠️ Absolute path. Only works if the app is deployed at the server ROOT context path
   * // ("/"); breaks under any other context path (e.g. "/app"). Also assumes the consuming
   * // app hasn't disabled/overridden its framework's default static-resource-from-JAR serving.
   * // ⚠️ 절대경로라서 앱이 서버 루트 컨텍스트 경로("/")로 배포된 경우에만 동작하며, 그 외
   * // 컨텍스트 경로(예: "/app")에서는 깨진다. 또한 프레임워크의 기본 JAR 정적 리소스 서빙을
   * // 끄거나 오버라이드하지 않았다는 전제도 필요하다.
   * import { S2Validator } from '/s2-util/js/s2.validator.js';
   *
   * // With Thymeleaf (recommended) - @{...} resolves the actual context path at render time,
   * // so this works regardless of the deployment's context path.
   * // With Thymeleaf (권장) - @{...}가 렌더링 시점에 실제 컨텍스트 경로를 채워주므로,
   * // 배포 컨텍스트 경로와 무관하게 항상 동작한다.
   * <script type="importmap" th:inline="javascript">
   *   {
   *     "imports": {
   *       "s2-validator": [[@{/s2-util/js/s2.validator.js}]]
   *     }
   *   }
   * </script>
   * <script type="module">
   *   import { S2Validator } from 's2-validator';
   *   // S2Validator 사용
   * </script>
   *
   * // 1. Basic usage (automatically searches HTML's data-s2-rules attribute)
   * // 1. 기본 사용 (HTML의 data-s2-rules 속성 자동 탐색)
   * const errors = S2Validator.validate('#myForm');
   *
   * <form id="myForm" th:data-s2-rules="${rules}">
   *   ...
   * </form>
   *
   * // 2. Passing custom rules directly
   * // 2. 커스텀 규칙을 직접 전달하는 경우
   * const myRules = [
   *   { name: 'email', rules: [{ type: 'EMAIL', message: '올바른 이메일 형식이 아닙니다.' }] }
   * ];
   * const errors = S2Validator.validate('#myForm', myRules);
   *
   * // 3. With additional data (prioritizes additionalData over form fields)
   * // 3. 추가 데이터와 함께 사용 (폼 필드보다 additionalData 우선)
   * const additionalData = { 'files': myFilesArray };
   * const errors = S2Validator.validate('#myForm', rules, additionalData);
   */
  validate(formSource, rulesSource, additionalData) {
    const form = typeof formSource === 'string' ? document.querySelector(formSource) : formSource;
    if (!form || !(form instanceof HTMLFormElement)) {
      return { __system_error__: [systemMessage('유효한 폼 요소를 찾을 수 없습니다.', 'No valid form element was found.')] };
    }

    // 검증 전 이전에 생성된 임시 1px 더미 앵커 제거
    form.querySelectorAll('.__s2_dummy_anchor__').forEach((el) => el.remove());
    // 이름 → 요소 색인을 한 번만 만든다(필드마다 querySelectorAll 로 폼을 다시 훑으면 요소 수의 제곱으로 느려짐)
    const byName = elementsByName(form);

    // Custom renderer: clear the previous error display before validating | 사용자 렌더러: 검증 전 이전 오류 표시 제거
    callRenderer('clear', form);

    // 검증 전 모든 폼 엘리먼트의 CustomValidity 초기화 및 자동 초기화 이벤트 등록
    Array.from(form.elements).forEach((el) => {
      if (typeof el.setCustomValidity === 'function') {
        el.setCustomValidity('');

        // 커스텀 에러 엘리먼트 초기화
        const errorEl = (byName.get(el.name + '_error') || [])[0];
        if (errorEl) {
          if (typeof errorEl.setCustomValidity === 'function') errorEl.setCustomValidity('');
          errorEl.textContent = '';
        }

        // HTML5 Validation 연동: 사용자가 입력을 시작하면 즉시 에러 상태를 해제
        if (!el.__s2_val_bound__) {
          const clearValidity = () => {
            if (activeRenderer) {
              // Custom renderer owns the display; let it clear this field | 사용자 렌더러가 표시를 담당하므로 해당 필드 해제를 위임
              callRenderer('clearField', form, el.name);
              return;
            }
            if (el.type === 'radio' || el.type === 'checkbox') {
              // 라디오/체크박스는 그룹 전체의 에러를 해제해야 함
              const group = form.querySelectorAll(`[name="${cssAttr(el.name)}"]`);
              group.forEach((groupEl) => groupEl.setCustomValidity(''));
            } else {
              el.setCustomValidity('');
            }
            // 커스텀 에러 엘리먼트 및 임시 더미 앵커 초기화
            const errorEl = form.querySelector(`[name="${cssAttr(el.name + '_error')}"]`);
            if (errorEl) {
              if (typeof errorEl.setCustomValidity === 'function') errorEl.setCustomValidity('');
              errorEl.textContent = '';
            }
            form.querySelectorAll('.__s2_dummy_anchor__').forEach((anchor) => anchor.remove());
          };

          el.addEventListener('input', clearValidity);
          el.addEventListener('change', clearValidity); // 라디오/체크박스 대응
          el.__s2_val_bound__ = true;
        }
      }
    });

    const rules = readRules(form, rulesSource);
    if (rules.length === 0) {
      // 제출은 계속 막되(fail-closed) 화면에 아무 표시가 없으므로 원인을 콘솔에 남김
      console.error(
        '[S2Validator] 검증 규칙 JSON 이 없거나 올바르지 않아 제출을 막았습니다. data-s2-rules 값을 확인하세요. | ' +
          'Submission blocked: the rules JSON is missing or invalid. Check the data-s2-rules value.',
        form
      );
      return {
        __system_error__: [
          systemMessage(
            '검증 규칙 데이터(JSON) 형식이 올바르지 않거나 존재하지 않습니다.',
            'The validation rules (JSON) are missing or malformed.'
          )
        ]
      };
    }

    const formData = getFormData(form, byName); // 전체 필드 값 맵 (cross-field용)
    if (additionalData && typeof additionalData === 'object') {
      Object.assign(formData, additionalData);
    }
    const errors = collectErrors(rules, formData, formFieldReader(form, additionalData, byName));

    // Native UI: attach the first message of each field, in validation order (anchors keep field order) | 기본 UI: 필드마다 첫 메시지를 검증 순서대로 설정 (앵커가 필드 순서를 유지)
    if (!activeRenderer) {
      Object.entries(errors).forEach(([name, messages]) => {
        applyFieldError(form, name, byName.get(name) || [], messages[0], byName);
      });
    }
    // Fields with errors are re-checked while typing in live "blur" mode | 오류가 난 필드는 실시간 "blur" 모드에서 입력 중에도 다시 검사
    form.__s2_live_invalid__ = new Set(Object.keys(errors));

    // 에러 발생 시 표시: 사용자 렌더러가 있으면 위임, 없으면 브라우저 에러 메시지 즉시 표시 (HTML5 Validation 연동)
    if (Object.keys(errors).length > 0) {
      if (activeRenderer) {
        callRenderer('show', form, errors);
      } else {
        try {
          form.reportValidity();
        } catch (e) {
          console.warn(
            'S2Validator: 브라우저가 에러 메시지를 표시할 수 없습니다. 비표시 필드 설정을 확인하세요.',
            e
          );
        }
      }
    }

    return errors;
  },

  /**
   * Validates plain data against rules without a form: the pure judgment used by <code>validate</code>, for
   * applications that render from state (React, Vue) or validate before sending JSON.
   * <p>
   * <code>data</code> may be nested (<code>{ name, items: [{ qty }] }</code>) or flat
   * (<code>{ 'items[0].qty': 1 }</code>); arrays of objects are rows (<code>items[0].qty</code>), other arrays are values
   * (a checkbox group). A field missing from <code>data</code> is judged as empty, like the server treats a missing key
   * (the form-based <code>validate</code> instead skips fields that are not on the page). Nothing is displayed.
   * </p>
   *
   * <p>
   * <b>[한국어 설명]</b>
   * </p>
   * 폼 없이 일반 데이터를 규칙으로 검증합니다. <code>validate</code>가 쓰는 판정 그 자체이며, 상태로 화면을 그리는 애플리케이션(React, Vue)이나
   * JSON 을 보내기 전 검증에 씁니다.
   * <p>
   * <code>data</code>는 중첩(<code>{ name, items: [{ qty }] }</code>)이거나 펼친 형태(<code>{ 'items[0].qty': 1 }</code>)일 수 있습니다. 객체 배열은
   * 행(<code>items[0].qty</code>), 그 밖의 배열은 값(체크박스 그룹)입니다. <code>data</code>에 없는 필드는 서버가 없는 키를 다루듯 빈 값으로 판정합니다
   * (폼 기반 <code>validate</code>는 화면에 없는 필드를 건너뜀). 화면에는 아무것도 표시하지 않습니다.
   * </p>
   *
   * @param {string|Object|Array} rulesSource - Rules JSON (as from the server's getRulesJson) or parsed rules | 규칙 JSON 또는 파싱한 규칙
   * @param {Object} data - Data to validate | 검증할 데이터
   * @returns {Object} Error object {fieldName: [messages]}, empty if valid | 에러 객체, 유효하면 빈 객체
   * @example
   * const errors = S2Validator.check(rules, { name: '', email: 'a@b', items: [{ qty: 0 }] });
   * // { name: ['이름은 필수 입력 항목입니다.'], email: [...], 'items[0].qty': [...] }
   */
  check(rulesSource, data) {
    const rules = parseRules(rulesSource);
    if (rules.length === 0) {
      return {
        __system_error__: [
          systemMessage(
            '검증 규칙 데이터(JSON) 형식이 올바르지 않거나 존재하지 않습니다.',
            'The validation rules (JSON) are missing or malformed.'
          )
        ]
      };
    }
    const flat = flattenData(data && typeof data === 'object' ? data : {});
    // Objects and rows that exist, including those only implied by flat keys such as 'items[0].qty' | 존재하는 객체·행 ('items[0].qty' 같은 펼친 키로만 드러나는 것 포함)
    const existing = new Set();
    Object.keys(flat).forEach((key) => {
      for (let p = parentPath(key); p; p = parentPath(p)) existing.add(p);
    });
    return collectErrors(rules, flat, (name) => {
      // Like the server: a missing field is empty, but nothing under a missing (or null) object or row is validated | 서버처럼 없는 필드는 빈 값이지만, 없거나 null 인 객체·행 아래는 검증하지 않음
      const parent = parentPath(name);
      if (parent && (flat[parent] === null || (flat[parent] === undefined && !existing.has(parent)))) {
        return { present: false };
      }
      return { present: true, value: Object.prototype.hasOwnProperty.call(flat, name) ? flat[name] : null };
    });
  },

  /**
   * Sets the default live validation mode for forms with <code>data-s2-rules</code> (global); a form's
   * <code>data-s2-live</code> attribute overrides it.
   * <ul>
   * <li><code>'blur'</code>: validate a field when it loses focus (and on <code>change</code> for checkboxes, radios and
   * selects); a field that shows an error is re-checked while typing, so the error disappears as soon as it is fixed.</li>
   * <li><code>'input'</code>: validate a field on every input.</li>
   * <li><code>null</code> or <code>'submit'</code>: only on submit (default).</li>
   * </ul>
   * <p>
   * Live validation never moves focus or pops up bubbles: with a renderer it calls <code>showField</code> (or
   * <code>show</code>) and <code>clearField</code>; with the native UI it only sets the field's validity (for
   * <code>:invalid</code>/<code>:user-invalid</code> styles) and the bubble appears on submit. Use
   * <code>classRenderer()</code> for inline messages. Other fields that refer to the edited one (e.g. a password
   * confirmation) are checked on their own events and on submit.
   * </p>
   *
   * <p>
   * <b>[한국어 설명]</b>
   * </p>
   * <code>data-s2-rules</code> 폼의 기본 실시간 검증 모드를 설정합니다(전역). 폼의 <code>data-s2-live</code> 속성이 우선합니다.
   * <ul>
   * <li><code>'blur'</code>: 필드가 초점을 잃을 때 검증합니다(체크박스·라디오·셀렉트는 <code>change</code> 시). 오류가 표시된 필드는 입력하는 동안
   * 다시 검사하므로 고치는 즉시 오류가 사라집니다.</li>
   * <li><code>'input'</code>: 입력할 때마다 검증합니다.</li>
   * <li><code>null</code> 또는 <code>'submit'</code>: 제출 시에만 검증합니다(기본값).</li>
   * </ul>
   * <p>
   * 실시간 검증은 초점을 옮기거나 말풍선을 띄우지 않습니다. 렌더러가 있으면 <code>showField</code>(없으면 <code>show</code>)와
   * <code>clearField</code>를 호출하고, 기본 UI 에서는 필드의 유효성 상태만 설정하며(<code>:invalid</code>/<code>:user-invalid</code> 스타일용)
   * 말풍선은 제출 시 나타납니다. 입력칸 옆 메시지에는 <code>classRenderer()</code>를 쓰십시오. 고친 필드를 참조하는 다른 필드(예: 비밀번호
   * 확인)는 자신의 이벤트와 제출 시 검사됩니다.
   * </p>
   *
   * @param {'blur'|'input'|'submit'|null} mode - Live validation mode | 실시간 검증 모드
   * @example
   * S2Validator.setLiveMode('blur');
   * // or per form: <form data-s2-rules="..." data-s2-live="input">
   */
  setLiveMode(mode) {
    if (mode === null || mode === undefined || mode === 'submit') {
      liveMode = null;
    } else if (mode === 'blur' || mode === 'input') {
      liveMode = mode;
    } else {
      console.warn(`[S2Validator] Unknown live mode "${mode}" (use 'blur', 'input' or null).`);
    }
  },

  /**
   * Replaces the browser's native error UI with an application renderer (global).
   * <p>
   * The renderer is an object with optional methods: <code>clear(form)</code> before each validation,
   * <code>show(form, errors)</code> when there are errors (<code>{ fieldName: [messages] }</code>), and
   * <code>clearField(form, fieldName)</code> when the user edits a field, and <code>showField(form, fieldName, messages)</code>
   * for live validation (without it, <code>show</code> is called with that one field). While a renderer is set, native bubbles,
   * <code>{fieldName}_error</code> proxies and hidden-field anchors are not used. Exceptions thrown by the renderer
   * are logged and do not change the result, so a form with errors still is not submitted. Pass <code>null</code> to
   * restore the native UI.
   * </p>
   *
   * <p>
   * <b>[한국어 설명]</b>
   * </p>
   * 브라우저 기본 오류 UI 를 애플리케이션 렌더러로 바꿉니다 (전역).
   * <p>
   * 렌더러는 선택 메서드를 가진 객체입니다: 검증 전 <code>clear(form)</code>, 오류가 있을 때 <code>show(form, errors)</code>
   * (<code>{ 필드명: [메시지] }</code>), 사용자가 필드를 고칠 때 <code>clearField(form, fieldName)</code>, 실시간 검증 시
   * <code>showField(form, fieldName, messages)</code>(없으면 해당 필드만 담아 <code>show</code> 호출). 렌더러가 설정되어 있으면 브라우저
   * 말풍선, <code>{필드명}_error</code> 대리 요소, 히든 필드 앵커를 쓰지 않습니다. 렌더러가 던진 예외는 기록만 하고 결과를 바꾸지 않으므로
   * 오류가 있는 폼은 여전히 제출되지 않습니다. <code>null</code>을 넘기면 기본 UI 로 돌아갑니다.
   * </p>
   *
   * @param {{show?: Function, clear?: Function, clearField?: Function, showField?: Function}|null} renderer - Renderer or null | 렌더러 또는 null
   * @example
   * S2Validator.setRenderer(S2Validator.classRenderer()); // is-invalid + [data-s2-error-for]
   * S2Validator.setRenderer({
   *   show(form, errors) { showToast(Object.values(errors)[0][0]); },
   *   clear(form) {}
   * });
   * S2Validator.setRenderer(null); // back to native bubbles
   */
  setRenderer(renderer) {
    activeRenderer = renderer || null;
  },

  /**
   * Creates a renderer that marks invalid fields with a CSS class and writes the first message into
   * <code>[data-s2-error-for="fieldName"]</code> elements (Bootstrap-style <code>is-invalid</code> by default).
   * <p>
   * On <code>show</code> it also focuses the first invalid field; <code>showField</code> (live validation) marks one field
   * without moving focus. <code>clear</code> removes the class and empties the message elements; <code>clearField</code>
   * does the same for one field.
   * </p>
   *
   * <p>
   * <b>[한국어 설명]</b>
   * </p>
   * 오류 필드에 CSS 클래스를 붙이고 <code>[data-s2-error-for="필드명"]</code> 요소에 첫 메시지를 넣는 렌더러를 만듭니다
   * (기본값은 Bootstrap 방식의 <code>is-invalid</code>).
   * <p>
   * <code>show</code> 시 첫 오류 필드로 초점을 옮기고, <code>showField</code>(실시간 검증)는 초점을 옮기지 않고 필드 하나를 표시합니다.
   * <code>clear</code>는 클래스를 제거하고 메시지 요소를 비우며,
   * <code>clearField</code>는 필드 하나에 대해 같은 일을 합니다.
   * </p>
   *
   * @param {{invalidClass?: string, messageAttribute?: string, focus?: boolean}} [options] - Options | 옵션
   * @returns {{show: Function, clear: Function, clearField: Function, showField: Function}} Renderer | 렌더러
   * @example
   * <input name="email" /> <div class="invalid-feedback" data-s2-error-for="email"></div>
   * S2Validator.setRenderer(S2Validator.classRenderer({ invalidClass: 'is-invalid' }));
   */
  classRenderer({ invalidClass = 'is-invalid', messageAttribute = 'data-s2-error-for', focus = true } = {}) {
    const messageElements = (form, name) => form.querySelectorAll(`[${messageAttribute}="${cssAttr(name)}"]`);
    const clearField = (form, name) => {
      form.querySelectorAll(`[name="${cssAttr(name)}"]`).forEach((el) => el.classList?.remove(invalidClass));
      messageElements(form, name).forEach((el) => {
        el.textContent = '';
      });
    };
    const showField = (form, name, messages) => {
      const fields = form.querySelectorAll(`[name="${cssAttr(name)}"]`);
      fields.forEach((el) => el.classList?.add(invalidClass));
      messageElements(form, name).forEach((el) => {
        el.textContent = messages[0];
      });
      return fields;
    };
    return {
      clear(form) {
        form.querySelectorAll(`.${invalidClass}`).forEach((el) => el.classList?.remove(invalidClass));
        form.querySelectorAll(`[${messageAttribute}]`).forEach((el) => {
          el.textContent = '';
        });
      },
      clearField,
      showField,
      show(form, errors) {
        let first = null;
        Object.entries(errors).forEach(([name, messages]) => {
          const fields = showField(form, name, messages);
          if (!first && fields.length > 0) first = fields[0];
        });
        if (focus && first && typeof first.focus === 'function') first.focus();
      }
    };
  },

  /**
   * Renumbers the rows of a collection so the indices are contiguous (<code>0..n-1</code>), in document order.
   * <p>
   * Call it after removing a row. Deleting a row can leave names such as <code>items[0]</code> and
   * <code>items[2]</code>; Spring's DTO list binding then auto-grows the list and fills the gap with an empty object
   * that the server validates as a real (empty) row. This renames the <code>name</code> of inputs (including sub-paths
   * such as <code>items[2].addr.zip</code> and <code>{fieldName}_error</code> proxies) and
   * <code>data-s2-error-for</code> attributes. Other collections, <code>id</code> attributes and elements outside
   * the form are not changed. For a nested collection pass its full path, e.g. <code>'items[0].options'</code>.
   * It is never applied automatically: indices may be meaningful (e.g. map keys or IDs such as <code>items[1234]</code>).
   * </p>
   *
   * <p>
   * <b>[한국어 설명]</b>
   * </p>
   * 컬렉션 행의 인덱스를 문서 순서대로 연속 번호(<code>0..n-1</code>)로 다시 매깁니다.
   * <p>
   * 행을 삭제한 뒤 호출합니다. 행을 삭제하면 <code>items[0]</code>, <code>items[2]</code> 같은 이름이 남을 수 있고, Spring 의 DTO 목록 바인딩은
   * 목록을 자동 확장하며 빈칸을 빈 객체로 채워 서버가 이를 실제(빈) 행으로 검증합니다. 입력칸의 <code>name</code>(<code>items[2].addr.zip</code>
   * 같은 하위 경로와 <code>{필드명}_error</code> 대리 요소 포함)과 <code>data-s2-error-for</code> 속성을 바꿉니다. 다른 컬렉션, <code>id</code>
   * 속성, 폼 밖의 요소는 바꾸지 않습니다. 중첩 컬렉션은 전체 경로를 넘깁니다(예: <code>'items[0].options'</code>). 인덱스가 의미를 가질 수 있으므로
   * (예: Map 키나 <code>items[1234]</code> 같은 ID) 자동으로 적용하지 않습니다.
   * </p>
   *
   * @param {HTMLFormElement|string} formSource - Form element or selector | 폼 요소 또는 선택자
   * @param {string} collection - Collection path, e.g. 'items' or 'items[0].options' | 컬렉션 경로
   * @returns {number} Number of rows after renumbering | 재번호 후 행 수
   * @example
   * row.remove();
   * S2Validator.reindex(form, 'items'); // items[0], items[2] -> items[0], items[1]
   */
  reindex(formSource, collection) {
    const form = typeof formSource === 'string' ? document.querySelector(formSource) : formSource;
    if (!form || !collection) return 0;

    const pattern = new RegExp(`^${escapeRegExp(collection)}\\[(\\d+)\\]`);
    const attributes = ['name', 'data-s2-error-for'];
    const elements = Array.from(form.querySelectorAll('[name], [data-s2-error-for]'));

    // Old index -> new index, in order of first appearance in the document | 문서에 처음 나타나는 순서대로 이전 인덱스 -> 새 인덱스
    const mapping = new Map();
    elements.forEach((el) => {
      attributes.forEach((attr) => {
        const match = el.getAttribute(attr)?.match(pattern);
        if (match && !mapping.has(match[1])) mapping.set(match[1], mapping.size);
      });
    });

    elements.forEach((el) => {
      attributes.forEach((attr) => {
        const value = el.getAttribute(attr);
        const match = value?.match(pattern);
        if (match) {
          el.setAttribute(attr, value.replace(pattern, `${collection}[${mapping.get(match[1])}]`));
        }
      });
    });
    return mapping.size;
  }
};

/**
 * Currently active error renderer (see <code>S2Validator.setRenderer</code>); null means the native browser UI.
 */
let activeRenderer = null;

/**
 * Calls a renderer hook, isolating its exceptions so validation results and submit blocking are unaffected.
 *
 * @function callRenderer
 * @param {string} hook - Hook name (show, clear, clearField) | 훅 이름
 * @param {...*} args - Hook arguments | 훅 인자
 */
const callRenderer = (hook, ...args) => {
  const fn = activeRenderer && activeRenderer[hook];
  if (typeof fn !== 'function') return;
  try {
    fn.apply(activeRenderer, args);
  } catch (e) {
    console.error(`[S2Validator] renderer.${hook}() 실행 중 오류가 발생했습니다.`, e);
  }
};

/**
 * Default live validation mode (see <code>S2Validator.setLiveMode</code>); null means submit only.
 */
let liveMode = null;

/**
 * Parses rules given as JSON text, a parsed object or an array; an empty array when they cannot be read.
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * JSON 문자열, 파싱한 객체, 배열로 받은 규칙을 읽습니다. 읽을 수 없으면 빈 배열입니다.
 *
 * @function parseRules
 * @param {string|Object|Array} rulesSource - Rules | 규칙
 * @returns {Array} Field rules | 필드 규칙
 */
const parseRules = (rulesSource) => {
  if (!rulesSource) return [];
  try {
    return toFieldRules(typeof rulesSource === 'string' ? JSON.parse(rulesSource) : rulesSource);
  } catch {
    return [];
  }
};

/**
 * Reads a form's rules: the explicit source, else the form's <code>data-s2-rules</code>, else a descendant's.
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 폼의 규칙을 읽습니다: 명시한 규칙, 없으면 폼의 <code>data-s2-rules</code>, 없으면 하위 요소의 것.
 *
 * @function readRules
 * @param {HTMLFormElement} form - Form | 폼
 * @param {string|Object|Array} [rulesSource] - Explicit rules | 명시한 규칙
 * @returns {Array} Field rules | 필드 규칙
 */
const readRules = (form, rulesSource) => {
  const explicit = parseRules(rulesSource);
  if (explicit.length > 0) return explicit;
  if (form.dataset.s2Rules) return parseRules(form.dataset.s2Rules);
  const holder = form.querySelector('[data-s2-rules]');
  return holder ? parseRules(holder.dataset.s2Rules) : [];
};

/**
 * Field reader for forms: additional data first, else the elements' value; fields without elements are absent.
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 폼용 필드 읽기: 추가 데이터를 먼저, 없으면 요소의 값. 요소가 없는 필드는 없는 것으로 봅니다.
 *
 * @function formFieldReader
 * @param {HTMLFormElement} form - Form | 폼
 * @param {Object} [additionalData] - Additional data | 추가 데이터
 * @returns {Function} name → {present, value} | 이름 → {present, value}
 */
/**
 * Indexes the form's elements that have a {@code name} attribute by that name, in document order — the same elements
 * {@code form.querySelectorAll('[name="…"]')} returns, found with one pass instead of one scan per field.
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 폼 안에서 name 속성이 있는 요소를 이름별로(문서 순서) 모읍니다. 이름마다 querySelectorAll 로 폼을 다시 훑는 대신
 * 한 번 훑어 같은 결과를 얻습니다(요소 수의 제곱으로 늘던 검증 비용 제거).
 *
 * @param {HTMLFormElement} form - Form | 폼
 * @returns {Map<string, Element[]>} Elements by name | 이름별 요소
 */
const elementsByName = (form) => {
  const map = new Map();
  form.querySelectorAll('[name]').forEach((el) => {
    const name = typeof el.getAttribute === 'function' ? el.getAttribute('name') : el.name;
    const list = map.get(name);
    if (list) list.push(el);
    else map.set(name, [el]);
  });
  return map;
};

const formFieldReader = (form, additionalData, byName = elementsByName(form)) => (name) => {
  if (additionalData && Object.prototype.hasOwnProperty.call(additionalData, name)) {
    return { present: true, value: additionalData[name] };
  }
  const elements = byName.get(name) || [];
  return elements.length === 0 ? { present: false } : { present: true, value: getFieldValue(elements) };
};

const isPlainObject = (value) =>
  value !== null && typeof value === 'object' && Object.getPrototypeOf(value) === Object.prototype;

/**
 * Path of the object or row that contains a field: <code>items[0].qty</code> → <code>items[0]</code>,
 * <code>tags[1]</code> → <code>tags</code>, <code>name</code> → <code>''</code>.
 *
 * @function parentPath
 * @param {string} name - Field path | 필드 경로
 * @returns {string} Parent path, or '' for a top-level field | 부모 경로, 최상위 필드면 ''
 */
const parentPath = (name) => {
  const cut = Math.max(name.lastIndexOf('.'), name.lastIndexOf('['));
  return cut > 0 ? name.substring(0, cut) : '';
};

/**
 * Flattens nested data into form-style paths: <code>{ a: { b: 1 }, items: [{ qty: 2 }], tags: ['x'] }</code> →
 * <code>{ a, 'a.b': 1, items, 'items[0]', 'items[0].qty': 2, tags, 'tags[0]': 'x' }</code>. Arrays of objects are
 * rows (null rows are skipped, like the server); arrays of other values stay a value (a checkbox group) and are also
 * indexed for <code>tags[]</code> rules. Flat keys pass through.
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 중첩 데이터를 폼 방식 경로로 펼칩니다. 객체 배열은 행이며(null 행은 서버처럼 건너뜀), 그 밖의 배열은 값(체크박스 그룹)으로 두면서
 * <code>tags[]</code> 규칙을 위해 요소별로도 펼칩니다. 이미 펼친 키는 그대로 둡니다.
 *
 * @function flattenData
 * @param {Object} data - Data | 데이터
 * @param {string} [prefix] - Path prefix | 경로 접두사
 * @param {Object} [out] - Output map | 결과 맵
 * @returns {Object} Flat map | 펼친 맵
 */
const flattenData = (data, prefix = '', out = {}) => {
  Object.entries(data).forEach(([key, value]) => {
    const path = prefix ? `${prefix}.${key}` : key;
    out[path] = value;
    if (isPlainObject(value)) {
      flattenData(value, path, out);
    } else if (
      Array.isArray(value) &&
      value.some(isPlainObject) &&
      value.every((item) => item === null || item === undefined || isPlainObject(item))
    ) {
      value.forEach((item, i) => {
        if (isPlainObject(item)) {
          out[`${path}[${i}]`] = item;
          flattenData(item, `${path}[${i}]`, out);
        }
      });
    } else if (Array.isArray(value)) {
      value.forEach((item, i) => {
        out[`${path}[${i}]`] = item;
      });
    }
  });
  return out;
};

/**
 * Judges rules against a field-value map without touching the page: the shared engine of <code>validate</code>,
 * <code>check</code> and live validation.
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 화면을 건드리지 않고 필드-값 맵에 대해 규칙을 판정합니다. <code>validate</code>, <code>check</code>, 실시간 검증이 함께 쓰는 판정 엔진입니다.
 *
 * @function collectErrors
 * @param {Array} rules - Field rules | 필드 규칙
 * @param {Object} formData - Field name → value (for cross-field rules, conditions and row discovery) | 필드 이름 → 값
 * @param {Function} readField - name → {present, value}; absent fields are skipped | 이름 → {present, value}, 없는 필드는 건너뜀
 * @returns {Object} Error object {fieldName: [messages]} | 에러 객체
 */
const collectErrors = (rules, formData, readField) => {
  const errors = {};
  const allFieldNames = Object.keys(formData); // 모든 등록된 필드명 리스트

  /**
   * 규칙들을 재귀적으로 검증한다.
   * @param {Array} currentRules - 현재 레벨의 규칙 리스트
   * @param {string} prefix - 필드명 접두사 (중첩 경로용)
   */
  const validateRules = (currentRules, prefix = '') => {
    // 와일드카드 필드(products[].name)를 컬렉션별로 묶는다
    const wildcardGroups = {};
    currentRules.forEach((rule) => {
      const fullPath = prefix + rule.name;
      if (fullPath.includes('[]')) {
        const collectionPrefix = fullPath.substring(0, fullPath.indexOf('[]'));
        (wildcardGroups[collectionPrefix] = wildcardGroups[collectionPrefix] || []).push(rule);
      }
    });

    // 폼에 있는 이 경로의 행 번호들(products[0]… → "0"…)
    const rowIndices = (collectionPath) => {
      const indices = new Set();
      const pattern = new RegExp(`^${escapeRegExp(collectionPath)}\\[(\\d+)\\]`);
      allFieldNames.forEach((name) => {
        const match = name.match(pattern);
        if (match) indices.add(match[1]);
      });
      return indices;
    };

    // NESTED·EACH: 하위 규칙을 이 경로 아래에서 검증(일반 필드와 와일드카드 행이 함께 씀)
    const validateNested = (check, path) => {
      if (check.type === 'NESTED') {
        validateRules(check.nestedRules || [], path + '.');
      } else {
        rowIndices(path).forEach((idx) => validateRules(check.nestedRules || [], `${path}[${idx}].`));
      }
    };

    // 와일드카드 그룹 하나를 행별로 검증
    const validateWildcardGroup = (collectionPrefix, groupRules) => {
      rowIndices(collectionPrefix).forEach((idx) => {
        groupRules.forEach((rule) => {
          // 조건 체크 (조건 필드명에 '[]'가 있으면 현재 아이템 인덱스로 치환하여 평가)
          if (!isConditionSatisfied(rule, formData, prefix, idx)) return;

          const fullPath = prefix + rule.name;
          // "products[].name" -> ".name" 추출 → 실제 필드명: products[0].name
          const suffix = fullPath.substring(fullPath.indexOf('[]') + 2);
          const actualFieldName = collectionPrefix + '[' + idx + ']' + suffix;

          // 행의 하위 객체·목록(products[].address 등)도 하위 규칙으로 검증한다(서버와 같음 — 이전에는 건너뜀)
          rule.rules.forEach((check) => {
            if (check.type === 'NESTED' || check.type === 'EACH') validateNested(check, actualFieldName);
          });

          const field = readField(actualFieldName);
          if (!field.present) return;

          const fieldErrors = [];
          rule.rules.forEach((check) => {
            if (check.type === 'NESTED' || check.type === 'EACH') return;
            if (!validateCheck(field.value, check, formData, prefix, actualFieldName)) {
              fieldErrors.push(check.message);
            }
          });

          if (fieldErrors.length > 0) {
            errors[actualFieldName] = fieldErrors;
          }
        });
      });
    };

    // 선언 순서대로 처리한다 — 와일드카드 그룹은 그 그룹의 첫 규칙 위치에서 행별로(서버와 같은 오류 순서)
    const processedGroups = new Set();
    currentRules.forEach((rule) => {
      const fullPath = prefix + rule.name;

      if (fullPath.includes('[]')) {
        const collectionPrefix = fullPath.substring(0, fullPath.indexOf('[]'));
        if (!processedGroups.has(collectionPrefix)) {
          processedGroups.add(collectionPrefix);
          validateWildcardGroup(collectionPrefix, wildcardGroups[collectionPrefix]);
        }
        return;
      }

      // 1. 조건부 검증 로직 가동
      if (!isConditionSatisfied(rule, formData, prefix)) return;

      const fieldErrors = [];

      rule.rules.forEach((check) => {
        if (check.type === 'NESTED' || check.type === 'EACH') {
          validateNested(check, fullPath);
        } else {
          // 일반 규칙 검증
          const field = readField(fullPath);
          if (!field.present) return;

          if (!validateCheck(field.value, check, formData, prefix, fullPath)) {
            fieldErrors.push(check.message);
          }
        }
      });

      if (fieldErrors.length > 0) {
        errors[fullPath] = fieldErrors;
      }
    });
  };

  validateRules(rules);
  return errors;
};

/** Field names with a displayed error in a form | 폼에서 오류가 표시된 필드 이름 */
const liveInvalid = (form) => {
  if (!form.__s2_live_invalid__) form.__s2_live_invalid__ = new Set();
  return form.__s2_live_invalid__;
};

/**
 * Validates one field of a form and updates only that field's display, without moving focus (live validation).
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 폼의 필드 하나를 검증하고 그 필드의 표시만 초점 이동 없이 갱신합니다(실시간 검증).
 *
 * @function validateLiveField
 * @param {HTMLFormElement} form - Form | 폼
 * @param {string} name - Field name | 필드 이름
 */
const validateLiveField = (form, name) => {
  const rules = readRules(form);
  if (rules.length === 0) return;
  const byName = elementsByName(form);
  const messages = collectErrors(rules, getFormData(form, byName), formFieldReader(form, undefined, byName))[name];

  if (activeRenderer) {
    callRenderer('clearField', form, name);
    if (messages) {
      if (typeof activeRenderer.showField === 'function') {
        callRenderer('showField', form, name, messages);
      } else {
        callRenderer('show', form, { [name]: messages });
      }
    }
  } else {
    const message = messages ? messages[0] : '';
    form.querySelectorAll(`[name="${cssAttr(name)}"]`).forEach((el) => {
      if (typeof el.setCustomValidity === 'function') el.setCustomValidity(message);
    });
    const proxy = form.querySelector(`[name="${cssAttr(name + '_error')}"]`);
    if (proxy) {
      if (typeof proxy.setCustomValidity === 'function') proxy.setCustomValidity(message);
      else proxy.textContent = message;
    }
  }

  if (messages) liveInvalid(form).add(name);
  else liveInvalid(form).delete(name);
};

/**
 * Handles focusout/change/input for live validation (see <code>S2Validator.setLiveMode</code>).
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 실시간 검증용 focusout/change/input 처리기입니다.
 *
 * @function onLiveEvent
 * @param {Event} e - Event | 이벤트
 */
const onLiveEvent = (e) => {
  const el = e.target;
  const form = el && el.form;
  if (!(form instanceof HTMLFormElement) || !form.matches('form[data-s2-rules]')) return;
  if (!el.name || el.name.endsWith('_error')) return;
  const mode = form.dataset.s2Live || liveMode;
  if (mode !== 'blur' && mode !== 'input') return;
  const committed = e.type === 'focusout' || e.type === 'change';
  if (mode === 'input' || committed || liveInvalid(form).has(el.name)) {
    validateLiveField(form, el.name);
  }
};

/**
 * Creates a complete form data map (for cross-field validation).
 * <p>
 * Groups fields with the same name and extracts their values.
 * Supports text inputs, radio groups, checkbox groups, and select elements.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 전체 폼 데이터 맵을 생성합니다 (cross-field 검증용).
 * <p>
 * 동일한 이름을 가진 필드들을 그룹화하여 값을 추출합니다.
 * 텍스트 입력, 라디오 그룹, 체크박스 그룹, 셀렉트 요소를 지원합니다.
 * </p>
 *
 * @function getFormData
 * @param {HTMLFormElement} form - Form element | 폼 요소
 * @returns {Object} Field name to value map | 필드 이름: 값 맵
 */
const getFormData = (form, byName = elementsByName(form)) => {
  const data = {};
  const processedNames = new Set();
  const elements = form.elements;

  for (let i = 0; i < elements.length; i++) {
    const name = elements[i].name;
    if (name && !processedNames.has(name)) {
      data[name] = getFieldValue(byName.get(name) || []);
      processedNames.add(name);
    }
  }
  return data;
};

/**
 * Determines whether the conditions set in the rule are satisfied by comparing with current form data.
 * <p>
 * Each condition compares with its operator ({@code op}, default EQ; see evaluateCondition). For array data
 * (checkboxes, etc.), EQ/IN check for inclusion.
 * Implements OR logic between condition groups and AND logic within each group.
 * Normalizes Boolean, Enum, Number, and String values for consistent comparison.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 규칙에 설정된 조건(conditions)을 현재 폼 데이터와 비교하여 만족 여부를 판단합니다.
 * <p>
 * 각 조건은 연산자({@code op}, 기본 EQ, evaluateCondition 참고)로 비교하며, 배열(체크박스 등) 데이터에서 EQ/IN 은 포함 여부를
 * 확인합니다.
 * 조건 그룹 간에는 OR 로직을, 각 그룹 내에서는 AND 로직을 적용합니다.
 * Boolean, Enum, Number, String 값을 정규화하여 일관된 비교를 수행합니다.
 * </p>
 *
 * @param {Object} rule - Validation rule object | 검증 규칙 객체
 * @param {Object} formData - Current form data object | 현재 폼의 데이터 객체
 * @param {string} prefix - Field name prefix (for nested paths) | 필드명 접두사 (중첩 경로용)
 * @param {string|number} [wildcardIndex] - Current wildcard item's index. When given, a condition
 *   field name containing "[]" (e.g. "items[].type") is resolved against this item (e.g.
 *   "items[3].type") instead of being looked up as a literal, always-undefined key. | 현재
 *   와일드카드 아이템의 인덱스. 지정되면 조건의 필드명에 포함된 "[]"(예: "items[].type")를 해당
 *   아이템 기준으로 치환하여(예: "items[3].type") 조회합니다.
 * @returns {boolean} True if conditions are satisfied or no conditions exist, false otherwise | 조건을 만족하거나 조건이 없으면 true, 만족하지 않으면 false
 */
const isConditionSatisfied = (rule, formData, prefix = '', wildcardIndex = null) => {
  // 조건이 없으면 항상 검증 수행
  if (!rule.conditions || rule.conditions.length === 0) return true;

  // OR 연산: 하나라도 만족하는 그룹(AND 그룹)이 있으면 true
  return rule.conditions.some((group) => {
    // AND 연산: 그룹 내 모든 조건이 일치해야 함
    return group.every((cond) => {
      let condField = cond.field;
      if (wildcardIndex !== null && condField.includes('[]')) {
        const bracketIndex = condField.indexOf('[]');
        condField =
          condField.substring(0, bracketIndex) +
          '[' +
          wildcardIndex +
          ']' +
          condField.substring(bracketIndex + 2);
      }
      // Look the field up in the current object, then in each outer object up to the root, while empty (same order as
      // the server's S2Condition). | 값이 비어 있으면 현재 객체 → 바깥 객체들 → 루트 순서로 조회 (서버 S2Condition 과 같은 순서)
      let actual = null;
      let scope = prefix;
      for (;;) {
        const candidate = normalizeConditionValue(formData[scope + condField]);
        if (!isEmptyConditionValue(candidate)) {
          actual = candidate;
          break;
        }
        if (!scope) break;
        scope = parentPrefix(scope);
      }
      return evaluateCondition(cond.op || 'EQ', actual, cond.value);
    });
  });
};

/**
 * Empty for conditions: null, '' or an empty array (unchecked group), same as the server's S2Condition.
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 조건에서의 빈 값: null, '' 또는 빈 배열(체크 안 한 그룹). 서버 S2Condition 과 같습니다.
 *
 * @param {*} value - Normalized value | 정규화한 값
 * @returns {boolean} Whether the value is empty | 빈 값 여부
 */
const isEmptyConditionValue = (value) =>
  value === null || value === undefined || value === '' || (Array.isArray(value) && value.length === 0);

/**
 * Judges one condition operator (replicates server S2Condition, see S2Operator).
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 조건 연산자 하나를 판정합니다 (서버 S2Condition 복제, S2Operator 참고).
 *
 * @param {string} op - EQ, NE, GT, GTE, LT, LTE, IN, NOT_IN, EMPTY, NOT_EMPTY
 * @param {*} actual - Normalized field value, null when empty; an array for groups | 정규화한 필드 값 (비면 null, 그룹은 배열)
 * @param {*} criterion - The condition value from the rules JSON | 규칙 JSON 의 조건 값
 * @returns {boolean} Whether the condition is satisfied | 충족 여부
 */
const evaluateCondition = (op, actual, criterion) => {
  const values = Array.isArray(actual) ? actual : [actual];
  const isEqual = () => {
    const expected = normalizeConditionValue(criterion);
    if (actual === null) return expected === null;
    if (expected === null) return false;
    return values.some((v) => v === expected);
  };
  const isIn = () => {
    if (actual === null || !Array.isArray(criterion)) return false;
    const expected = criterion.map(normalizeConditionValue);
    return values.some((v) => expected.includes(v));
  };
  switch (op) {
    case 'EQ':
      return isEqual();
    case 'NE':
      return !isEqual();
    case 'IN':
      return isIn();
    case 'NOT_IN':
      return !isIn();
    case 'EMPTY':
      return actual === null;
    case 'NOT_EMPTY':
      return actual !== null;
    case 'GT':
    case 'GTE':
    case 'LT':
    case 'LTE': {
      if (actual === null || Array.isArray(actual)) return false;
      // 정확한 십진 비교(서버 S2Condition 과 같은 방식)
      const cmp = compareExactDecimal(actual, criterion);
      if (Number.isNaN(cmp)) return false;
      if (op === 'GT') return cmp > 0;
      if (op === 'GTE') return cmp >= 0;
      if (op === 'LT') return cmp < 0;
      return cmp <= 0;
    }
    default:
      // Unknown operator (newer server): not satisfied, so conditional rules are skipped; the server still validates. | 모르는 연산자(더 새 서버): 불충족으로 보아 조건부 규칙을 건너뜀. 서버 검증은 그대로 수행됨
      return false;
  }
};

/**
 * Returns the prefix of the enclosing object: {@code "order.lines[0]."} → {@code "order."} → {@code ""}.
 *
 * @function parentPrefix
 * @param {string} prefix - A nested prefix ending with "." | "."로 끝나는 중첩 접두사
 * @returns {string} The parent prefix | 부모 접두사
 */
const parentPrefix = (prefix) => {
  const trimmed = prefix.endsWith('.') ? prefix.slice(0, -1) : prefix;
  const dot = trimmed.lastIndexOf('.');
  return dot < 0 ? '' : trimmed.slice(0, dot + 1);
};

/**
 * Normalizes condition values for consistent comparison (Boolean, String, etc.).
 * <p>
 * Boolean values are normalized to "true"/"false" (lowercase).
 * String values are trimmed and Boolean strings are normalized.
 * Other values are converted to string.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 조건 비교를 위해 Boolean, String 등의 값을 정규화합니다.
 * <p>
 * Boolean 값은 "true"/"false" (소문자)로 정규화되고,
 * String 값은 공백이 제거되며 Boolean 문자열은 소문자로 정규화됩니다.
 * 다른 타입은 문자열로 변환됩니다.
 * </p>
 *
 * @function normalizeConditionValue
 * @param {any} val - Value to normalize | 정규화할 값
 * @returns {string|null} Normalized value | 정규화된 값
 */
const normalizeConditionValue = (val) => {
  if (val === null || val === undefined) {
    return null;
  }

  // Arrays (checkbox group, multi-select) keep their elements for "contains" checks; joining them into "a,b" broke
  // conditions when several boxes were checked. | 배열(체크박스 그룹, 다중 선택)은 "포함" 판정을 위해 요소를 유지. "a,b"로 합치면 여러 개를
  // 체크했을 때 조건이 깨졌음
  if (Array.isArray(val)) {
    return val.map(normalizeConditionValue);
  }

  // Boolean 처리: true -> "true", false -> "false"
  if (typeof val === 'boolean') {
    return val ? 'true' : 'false';
  }

  // String 처리: 공백 제거, Boolean 문자열 정규화
  if (typeof val === 'string') {
    const trimmed = val.trim();
    if (trimmed.toLowerCase() === 'true') {
      return 'true';
    }
    if (trimmed.toLowerCase() === 'false') {
      return 'false';
    }
    return trimmed;
  }

  // Number 및 기타: 문자열로 변환
  return String(val);
};

/**
 * Extracts field value by type (text, radio, checkbox, select, etc.).
 * <p>
 * For group fields (radio, checkbox), iterates through the entire element list to check state.
 * Returns single value for radio/text, array for checkboxes, or null for empty fields.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 필드 값 추출 (타입별: text, radio, checkbox, select 등).
 * <p>
 * 그룹 필드(radio, checkbox)의 경우 전체 엘리먼트 리스트를 순회하며 상태를 확인합니다.
 * 라디오/텍스트는 단일 값을, 체크박스는 배열을, 빈 필드는 null을 반환합니다.
 * </p>
 *
 * @function getFieldValue
 * @param {NodeList|Array|HTMLCollection} elements - Field elements | 필드 요소들
 * @returns {string|Array|null} Field value | 필드 값
 */
const getFieldValue = (elements) => {
  if (!elements || elements.length === 0) return null;

  // 그룹 내에 하나의 라디오 버튼이라도 있으면 전체를 라디오 그룹으로 처리
  const isRadio = Array.from(elements).some((el) => el.type?.toLowerCase() === 'radio');
  const isCheckbox =
    !isRadio && Array.from(elements).some((el) => el.type?.toLowerCase() === 'checkbox');

  if (isRadio) {
    for (const el of elements) {
      if (el.checked) return el.value;
    }
    return null;
  } else if (isCheckbox) {
    const values = [];
    for (const el of elements) {
      if (el.checked) values.push(el.value);
    }
    return values.length > 0 ? values : null;
  } else if (elements[0].type?.toLowerCase() === 'select-multiple') {
    const values = [];
    for (const option of elements[0].options) {
      if (option.selected) values.push(option.value);
    }
    return values;
  } else {
    // text, password, email, number, tel, select-one 등 일반 입력 필드
    // 전송되는 원래 값을 유지 (상한 규칙이 공백 포함 길이로 판정하도록). 공백만인 값도 그대로 두고 validateCheck 가 빈 값으로 판정
    const val = elements[0].value;
    return val !== undefined && val !== null && val !== '' ? val : null;
  }
};

/**
 * Resolves the target field value from formData for cross-field comparison rules
 * (DATE_AFTER, DATE_BEFORE, EQUALS_FIELD).
 * <p>
 * Supports:
 * 1. Relative field names within the same array item (e.g., targetKey="start" for field="items[0].end")
 * 2. Wildcard array paths (e.g., targetKey="items[].start" -> resolved to "items[0].start")
 * 3. Exact indexed paths (e.g., targetKey="items[0].start")
 * 4. Nested object prefix paths (e.g., prefix="user." + targetKey="password")
 * 5. Fallback to root-level form fields
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 교차 필드 검증 규칙(DATE_AFTER, DATE_BEFORE, EQUALS_FIELD)을 위해 formData에서 기준 필드 값을 조회합니다.
 * 같은 행 내부의 상대 필드명("start"), 와일드카드 표기("items[].start"), 중첩 객체 접두사 및 루트 필드를 모두 지원합니다.
 *
 * @function getTargetFieldValue
 * @param {string} targetKey - The target field name or wildcard path | 기준 필드명 또는 와일드카드 경로
 * @param {Object} formData - Form data map | 전체 폼 데이터 맵
 * @param {string} prefix - Current path prefix | 현재 경로 접두사
 * @param {string} currentFieldName - Full name of the field currently being validated | 현재 검증 중인 필드의 전체 이름
 * @returns {any} Target field value, or undefined if not found | 기준 필드 값 (없으면 undefined)
 */
/** 비교 대상으로 쓸 수 없는 빈 값: null·undefined, 공백만인 문자열, 빈 배열 */
const isEmptyTargetValue = (value) =>
  value === null || value === undefined || (typeof value === 'string' && value.trim() === '') ||
  (Array.isArray(value) && value.length === 0);

const getTargetFieldValue = (targetKey, formData, prefix = '', currentFieldName = '') => {
  // Trim the looked-up string, matching the server (S2Rule.resolveTargetValue). | 서버(S2Rule.resolveTargetValue)와 같도록 조회한 문자열 값의 앞뒤 공백 제거
  const found = lookupTargetFieldValue(targetKey, formData, prefix, currentFieldName);
  return typeof found === 'string' ? found.trim() : found;
};

const lookupTargetFieldValue = (targetKey, formData, prefix = '', currentFieldName = '') => {
  if (!targetKey || !formData) return undefined;

  // 서버(S2Rule.lookupTargetValue)·조건 조회와 같이, 키가 있어도 값이 비어 있으면 다음(바깥) 후보로 넘어간다
  const has = (key) =>
    Object.prototype.hasOwnProperty.call(formData, key) && !isEmptyTargetValue(formData[key]);

  const keyStr = String(targetKey);

  // 1. 현재 필드가 컬렉션/배열 인덱스를 포함하는지 확인 (예: "items[0].end" -> itemPrefix: "items[0].", currentIndex: "0")
  let itemPrefix = '';
  let currentIndex = null;
  if (currentFieldName) {
    const match = currentFieldName.match(/^(.*\[(\d+)\])(?:\.|$)/);
    if (match) {
      itemPrefix = match[1] + '.';
      currentIndex = match[2];
    }
  }

  // 2. targetKey가 "[]" 와일드카드를 포함하는 경우 (예: "items[].start")
  if (keyStr.includes('[]')) {
    if (currentIndex !== null) {
      // "items[].start" -> "items[0].start"로 치환
      const resolvedWithIndex = keyStr.replace('[]', `[${currentIndex}]`);
      if (has(resolvedWithIndex)) {
        return formData[resolvedWithIndex];
      }
      if (prefix && has(prefix + resolvedWithIndex)) {
        return formData[prefix + resolvedWithIndex];
      }
    }
    // 동일 컬렉션 내 상대 경로로 변환 (예: "items[].start" -> "start" -> "items[0].start")
    const bracketIndex = keyStr.indexOf('[]');
    let suffix = keyStr.substring(bracketIndex + 2);
    if (suffix.startsWith('.')) suffix = suffix.substring(1);
    if (itemPrefix && has(itemPrefix + suffix)) {
      return formData[itemPrefix + suffix];
    }
  }

  // 3. 서버(S2Rule.lookupTargetValue)와 같은 순서로 찾는다: 가장 가까운 객체부터 바깥으로(자기 객체 → 행 → 그 위 부모 …).
  //    이전에는 행(itemPrefix)을 자기 객체(prefix)보다 먼저 봐서, 행 안 중첩 객체(items[0].period.end 의 "start")가
  //    같은 이름의 행 필드(items[0].start)를 골라 서버와 판정이 갈렸다
  const scopes = [];
  const addScope = (scope) => {
    if (scope && !scopes.includes(scope)) scopes.push(scope);
  };
  // 와일드카드 행(items[0].)이 자기 객체보다 안쪽이면 행이 가장 가깝다(예: prefix "a.", 필드 "a.items[0].x")
  if (itemPrefix && itemPrefix.length > prefix.length && itemPrefix.startsWith(prefix)) addScope(itemPrefix);
  // 자기 객체에서 바깥으로: "items[0].period." → "items[0]." → …
  for (let scope = prefix; scope; scope = parentPrefix(scope)) addScope(scope);
  addScope(itemPrefix);
  for (const scope of scopes) {
    if (has(scope + keyStr)) {
      return formData[scope + keyStr];
    }
  }

  // 5. 루트 레벨 필드 직접 탐색
  if (has(keyStr)) {
    return formData[keyStr];
  }

  // 6. 폴백
  // 폴백: 일반 객체가 아닌 데이터(hasOwnProperty 가 통하지 않는 호스트 객체 등)는 직접 읽는다.
  // 모든 후보가 비어 있으면 대상 값이 없는 것(서버와 같이 null)
  const fallback = formData[prefix + keyStr] ?? formData[keyStr];
  return isEmptyTargetValue(fallback) ? null : fallback;
};

/**
 * Validates an individual check.
 * <p>
 * Executes validation logic based on rule type. Supports numeric comparison,
 * string length/pattern matching, date comparison, cross-field validation, and more.
 * Empty values pass all checks except REQUIRED, ASSERT_TRUE, and ASSERT_FALSE.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 개별 체크를 검증합니다.
 * <p>
 * 규칙 타입에 따라 검증 로직을 실행합니다. 숫자 비교, 문자열 길이/패턴 매칭,
 * 날짜 비교, 필드 간 교차 검증 등을 지원합니다.
 * 빈 값은 REQUIRED, ASSERT_TRUE, ASSERT_FALSE를 제외한 모든 검사를 통과합니다.
 * </p>
 *
 * @function validateCheck
 * @param {any} value - Field value | 필드 값
 * @param {Object} rule - Rule object {type, value, regex, message} | 규칙 객체 {type, value, regex, message}
 * @param {Object} formData - Complete form data map | 전체 폼 데이터 맵
 * @param {string} prefix - Field name prefix (for nested paths) | 필드명 접두사 (중첩 경로용)
 * @param {string} [fieldName] - Full field name, used only for the "unsupported rule type" diagnostic log | 전체 필드명, "미지원 규칙 타입" 진단 로그에만 사용
 * @returns {boolean} Validity status | 유효 여부
 */
const validateCheck = (value, rule, formData, prefix = '', fieldName = '') => {
  // Trim string values before judging, matching the server (S2Rule.trimIfString). | 서버(S2Rule.trimIfString)와 같도록 판정 전 문자열 값의 앞뒤 공백 제거
  // 상한 규칙(LENGTH·MAX_LENGTH·MAX_BYTE)은 서버와 같이 전송될 원래 값으로 판정
  const rawValue = value;
  if (typeof value === 'string') {
    value = value.trim();
  }

  // 여러 값(체크박스 그룹·다중 선택 등 배열)은 서버(S2Rule)와 같이 요소별로 판정. 빈 값이 아닌 요소가 있어야 값이 있는 것
  if (Array.isArray(value) && rule.type !== 'ASSERT_TRUE' && rule.type !== 'ASSERT_FALSE') {
    const present = value.filter((v) => !isBlankValue(v));
    if (rule.type === 'REQUIRED') {
      return present.length > 0;
    }
    if (ELEMENT_WISE_RULES.has(rule.type)) {
      // 공백만인 요소도 상한 규칙은 원래 길이로 판정하므로 null 이 아닌 모든 요소를 본다(서버 S2Rule 과 같음)
      return value
        .filter((v) => v !== null && v !== undefined)
        .every((v) => validateCheck(v, rule, formData, prefix, fieldName));
    }
    if (present.length === 0) {
      return true;
    }
  }

  // ASSERT_TRUE, ASSERT_FALSE는 null이나 빈 값이어도 검증을 수행해야 함 (체크 안 된 상태를 잡아야 하므로)
  // 빈 배열(아무것도 고르지 않은 다중 선택)도 서버(S2Util.isEmpty)와 같이 빈 값
  if (
    (value === null || value === '' || value === undefined || (Array.isArray(value) && value.length === 0)) &&
    rule.type !== 'ASSERT_TRUE' &&
    rule.type !== 'ASSERT_FALSE'
  ) {
    if (rule.type === 'REQUIRED') return false; // REQUIRED만 실패, 나머지 empty 무시
    // 공백만인 문자열은 그대로 저장될 수 있으므로 상한 규칙은 원래 길이가 기준을 넘는지 본다(서버 S2Rule 과 같음)
    if (typeof rawValue === 'string' && rawValue !== '') {
      if (rule.type === 'LENGTH' || rule.type === 'MAX_LENGTH') return rawValue.length <= parseInt(rule.value);
      if (rule.type === 'MAX_BYTE') return new Blob([rawValue]).size <= parseInt(rule.value);
    }
    return true;
  }

  // ASSERT_TRUE, ASSERT_FALSE는 단일 값(체크박스 하나 등)에 대해서만 유효함
  // 여러 개가 선택된 경우(배열 길이가 1보다 큰 경우)는 불리언 판단이 부적절하므로 실패(false) 처리
  if (
    Array.isArray(value) &&
    value.length > 1 &&
    (rule.type === 'ASSERT_TRUE' || rule.type === 'ASSERT_FALSE')
  ) {
    return false;
  }

  // 배열인 경우 (체크박스 그룹 등) 첫 번째 값을 기준으로 판단
  const firstValue = Array.isArray(value) ? (value.length > 0 ? value[0] : null) : value;

  switch (rule.type) {
    case 'REQUIRED':
      // 서버(S2Util.isEmpty)와 동일하게 숫자 0과 boolean false는 "값 있음"으로 취급함(단순 truthy
      // 판단(!!value)은 0/false를 falsy로 봐서 additionalData로 원시값이 들어오면 오판했었음) |
      // Matches the server (S2Util.isEmpty): numeric 0 and boolean false count as "present", unlike
      // a plain truthy check (!!value) which treats them as falsy and misjudges raw additionalData values.
      if (Array.isArray(value)) return value.length > 0;
      if (typeof value === 'string') return value.trim().length > 0;
      return value !== null && value !== undefined;
    case 'ASSERT_TRUE':
      // 체크박스는 'on' 또는 'true' (문자열/불리언) 일 때 통과
      if (firstValue === true) return true;
      if (typeof firstValue === 'string') {
        const trimmed = firstValue.trim().toLowerCase();
        return trimmed === 'true' || trimmed === 'on';
      }
      return false;
    case 'ASSERT_FALSE':
      // 체크박스가 체크되지 않았거나 (null/undefined/빈문자열), 명시적 false/off일 때 통과
      if (firstValue === false || firstValue === null || firstValue === undefined) return true;
      if (typeof firstValue === 'string') {
        const trimmed = firstValue.trim().toLowerCase();
        return trimmed === '' || trimmed === 'false' || trimmed === 'off';
      }
      return false;
    case 'LENGTH':
      return String(rawValue).length === parseInt(rule.value);
    case 'MIN_LENGTH':
      return String(value).length >= parseInt(rule.value);
    case 'MAX_LENGTH':
      return String(rawValue).length <= parseInt(rule.value);
    case 'MIN_BYTE':
      return new Blob([String(value)]).size >= parseInt(rule.value);
    case 'MAX_BYTE':
      return new Blob([String(rawValue)]).size <= parseInt(rule.value);
    case 'MIN_SIZE':
      return sizeOfValue(value) >= parseInt(rule.value);
    case 'MAX_SIZE':
      return sizeOfValue(value) <= parseInt(rule.value);
    case 'MIN_VALUE':
      // 정확한 십진 비교(서버 BigDecimal 과 같음). 숫자가 아니면 NaN 이라 항상 false
      return compareExactDecimal(value, rule.value) >= 0;
    case 'MAX_VALUE':
      return compareExactDecimal(value, rule.value) <= 0;
    case 'REGEX':
    case 'NUMBER':
    case 'TEXT_INTACT':
    case 'TEXT_COMBINE':
    case 'MPHONE_NO':
    case 'TEL_NO':
    case 'INTERNATIONAL_TEL_NO':
    case 'EMAIL':
    case 'ZIP':
    case 'LOGIN_ID':
    case 'PASSWORD':
    case 'PASSWORD_ANSWR':
    case 'NWINO': {
      const rawRegex = rule.regex || rule.value; // REGEX는 value, 나머지 regex
      if (!rawRegex) return false;
      try {
        // Always wrap to mirror Java matcher.matches(): one-sided anchors (^\d+) or anchors on a single alternative (^a|b$) would otherwise allow partial matches. | Java matcher.matches()와 같도록 항상 감쌈: 한쪽 앵커(^\d+)나 대체 한 갈래에만 걸린 앵커(^a|b$)는 부분 일치를 허용하기 때문
        return fullMatchRegExp(String(rawRegex)).test(String(value));
      } catch (e) {
        console.error(
          `[S2Validator] 정규식 패턴 평가 중 오류가 발생했습니다: "${rawRegex}" (필드: "${fieldName}")`,
          e
        );
        return false;
      }
    }
    case 'BIZRNO': {
      const text = String(value);
      if (!rule.regex || !fullMatchRegExp(rule.regex).test(text)) return false;
      // Check digit only when the rule criterion is true, same as server S2Rule.isChecksumEnabled. | 검증번호 검사는 규칙 기준값이 true 일 때만 수행 (서버 S2Rule.isChecksumEnabled 와 동일)
      return !isChecksumEnabled(rule.value) || isBizrnoChecksumValid(text);
    }
    case 'JUMIN':
      // Check digit only when the rule criterion is true, same as server S2Rule.isChecksumEnabled. | 검증번호 검사는 규칙 기준값이 true 일 때만 수행 (서버 S2Rule.isChecksumEnabled 와 동일)
      return validateJumin(String(value), isChecksumEnabled(rule.value));
    case 'DATE':
      return validateDate(value); // 문자열/날짜 객체 지원
    case 'DATE_AFTER': {
      const afterRaw = getTargetFieldValue(rule.value, formData, prefix, fieldName);
      if (!afterRaw) return true;
      const date1 = parseDate(value);
      const date2 = parseDate(afterRaw);
      // 날짜로 볼 수 없으면 서버와 같이 형식 검사(DATE)에 맡기고 통과
      if (!date1 || !date2) return true;
      return date1 >= date2;
    }
    case 'DATE_BEFORE': {
      const beforeRaw = getTargetFieldValue(rule.value, formData, prefix, fieldName);
      if (!beforeRaw) return true;
      const date3 = parseDate(value);
      const date4 = parseDate(beforeRaw);
      if (!date3 || !date4) return true;
      return date3 <= date4;
    }
    case 'EQUALS_FIELD': {
      const eqValue = getTargetFieldValue(rule.value, formData, prefix, fieldName);
      return (
        value === eqValue ||
        (Array.isArray(value) &&
          Array.isArray(eqValue) &&
          value.slice().sort().join(',') === eqValue.slice().sort().join(','))
      );
    }
    default:
      // 모르는 규칙 타입은 무조건 통과(fail-open)시키지 않고 실패 처리함 — 조용히 통과되면 서버가
      // 거부하는 값이 클라이언트에서만 통과된 것처럼 보여서 더 위험함. 대신 개발자가 바로 원인을 알고
      // s2.validator.js에 케이스를 추가할 수 있도록 console.error로 필드명/타입을 명확히 남긴다. |
      // Unknown rule types now fail closed instead of silently passing (fail-open) — a silent pass would
      // let data through client-side that the server rejects. console.error surfaces the exact field and
      // rule type so a developer can immediately add the missing case to s2.validator.js.
      console.error(
        `[S2Validator] 지원하지 않는 규칙 타입입니다: "${rule.type}" (필드: "${fieldName}"). ` +
          's2.validator.js의 validateCheck()에 해당 case를 추가해야 클라이언트 검증이 정상 동작합니다.'
      );
      return false;
  }
};

// CSS 속성 선택자 값(따옴표 안)으로 쓸 수 있게 이스케이프 — name 에 따옴표·역슬래시가 있으면 선택자 오류로 submit 처리가 중단되던 문제
const cssAttr = (value) =>
  typeof CSS !== 'undefined' && typeof CSS.escape === 'function'
    ? CSS.escape(String(value))
    : String(value).replace(/["\\]/g, '\\$&');

// 여러 값이면 요소마다 판정하는 규칙 (서버 S2Rule.ELEMENT_WISE 와 같음)
const ELEMENT_WISE_RULES = new Set([
  'LENGTH', 'MIN_LENGTH', 'MAX_LENGTH', 'MIN_BYTE', 'MAX_BYTE', 'MIN_VALUE', 'MAX_VALUE', 'DATE', 'REGEX', 'NUMBER',
  'TEXT_INTACT', 'TEXT_COMBINE', 'MPHONE_NO', 'TEL_NO', 'INTERNATIONAL_TEL_NO', 'EMAIL', 'ZIP', 'LOGIN_ID', 'PASSWORD',
  'PASSWORD_ANSWR', 'BIZRNO', 'NWINO', 'JUMIN'
]);

// Java 정규식의 \s 와 같은 공백 문자 (JS \s 는 NBSP 등 유니코드 공백도 포함해 서버보다 엄격·느슨해짐)
const JAVA_SPACE = '\\t\\n\\x0B\\f\\r ';

// 정규식의 \s·\S·. 를 Java 의미로 바꿈. 문자 클래스 안의 \S 는 서버가 내보내지 않음(S2RegexCompatibility)
// Java 의 '.' 은 줄 끝 문자(\n \r U+0085 U+2028 U+2029)와 일치하지 않지만 JS 는 U+0085 와 일치하므로 클래스 밖의 '.' 을 바꿈
const JAVA_DOT = '[^\\n\\r\\u0085\\u2028\\u2029]';
const javaWhitespace = (pattern) => {
  let out = '';
  let inClass = false;
  for (let i = 0; i < pattern.length; i++) {
    const c = pattern[i];
    if (c === '\\' && i + 1 < pattern.length) {
      const next = pattern[i + 1];
      if (next === 's') out += inClass ? JAVA_SPACE : `[${JAVA_SPACE}]`;
      else if (next === 'S' && !inClass) out += `[^${JAVA_SPACE}]`;
      else out += c + next;
      i++;
      continue;
    }
    if (inClass) {
      if (c === ']') inClass = false;
    } else if (c === '[') {
      inClass = true;
    } else if (c === '.') {
      out += JAVA_DOT;
      continue;
    }
    out += c;
  }
  return out;
};

// 전체 일치용 RegExp 캐시: 검사할 때마다 패턴 변환·컴파일을 반복하지 않도록 원래 패턴을 키로 보관한다.
// g 플래그가 없는 RegExp 의 test() 는 상태(lastIndex)를 남기지 않으므로 재사용해도 안전하다.
// 규칙 수만큼만 쌓이지만, 패턴이 계속 바뀌는 비정상 상황에 대비해 상한을 넘으면 비운다.
const FULL_MATCH_CACHE = new Map();
const FULL_MATCH_CACHE_LIMIT = 500;

const fullMatchRegExp = (rawRegex) => {
  let regExp = FULL_MATCH_CACHE.get(rawRegex);
  if (!regExp) {
    // Java matcher.matches() 와 같도록 항상 전체를 감싼다(잘못된 패턴이면 SyntaxError 를 그대로 던짐 — 호출부가 처리)
    const source = `^(?:${javaWhitespace(rawRegex)})$`;
    try {
      // u 플래그: Java 처럼 코드 포인트 단위로 본다('.' 이 이모지 한 글자와 일치, [\uD83D\uDE00] 이 한 문자)
      regExp = new RegExp(source, 'u');
    } catch (e) {
      // u 에서만 문법 오류인 패턴(\- 같은 Java 가 허용하는 이스케이프)은 플래그 없이 평가한다
      regExp = new RegExp(source);
    }
    if (FULL_MATCH_CACHE.size >= FULL_MATCH_CACHE_LIMIT) FULL_MATCH_CACHE.clear();
    FULL_MATCH_CACHE.set(rawRegex, regExp);
  }
  return regExp;
};

// 값의 개수: 배열은 길이, 일반 객체는 키 수, 단일 값은 1 (서버 S2Rule.sizeOf 와 같음)
const sizeOfValue = (value) => {
  if (Array.isArray(value)) return value.length;
  if (isPlainObject(value)) return Object.keys(value).length;
  return 1;
};

// 빈 요소: null·undefined·공백뿐인 문자열
const isBlankValue = (v) => v === null || v === undefined || (typeof v === 'string' && v.trim() === '');

/**
 * Returns whether the check digit is requested for JUMIN/BIZRNO (true or "true"), same as server S2Rule.isChecksumEnabled.
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * JUMIN/BIZRNO 검증번호 검사 요청 여부(true 또는 "true"). 서버 S2Rule.isChecksumEnabled 와 동일합니다.
 *
 * @function isChecksumEnabled
 * @param {*} criterion - The rule criterion | 규칙 기준값
 * @returns {boolean} Whether checksum verification is enabled | 검증번호 검사 사용 여부
 */
const isChecksumEnabled = (criterion) => criterion === true || String(criterion).trim().toLowerCase() === 'true';

/** Check digit weights of the business registration number | 사업자등록번호 검증번호 가중치 */
const BIZRNO_WEIGHTS = [1, 3, 7, 1, 3, 7, 1, 3, 5];

/**
 * Verifies the business registration number check digit (replicates server S2Rule.isBizrnoChecksumValid).
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 사업자등록번호 검증번호를 확인합니다 (서버 S2Rule.isBizrnoChecksumValid 복제).
 *
 * @function isBizrnoChecksumValid
 * @param {string} text - A number that already matched the BIZRNO format | BIZRNO 형식을 통과한 번호
 * @returns {boolean} Whether the check digit matches | 검증번호 일치 여부
 */
const isBizrnoChecksumValid = (text) => {
  const digits = text.replace(/-/g, '');
  let sum = 0;
  for (let i = 0; i < BIZRNO_WEIGHTS.length; i++) {
    sum += Number(digits[i]) * BIZRNO_WEIGHTS[i];
  }
  sum += Math.floor((Number(digits[8]) * 5) / 10);
  return (10 - (sum % 10)) % 10 === Number(digits[9]);
};

/**
 * JUMIN (Resident Registration Number) validation (replicates server logic).
 * <p>
 * Validates Korean resident registration numbers using a smart hybrid algorithm:
 * - Checks calendar date validity (YYMMDD) and gender code (0~9).
 * - For born before October 2020: Evaluates legacy Modulo 11 checksum.
 * - For born on or after October 2020: Bypasses checksum due to MOIS revision (randomized digits).
 * </p>
 * <p>
 * <b>Notice:</b> Adults who had their number reissued after October 2020 may fail checksum verification.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * JUMIN 검증 (서버 로직 복제).
 * <p>
 * 주민등록번호의 유효성을 검증합니다:
 * - 기본: 13자리 숫자(하이픈 허용), 생년월일 달력 유효성(윤년 포함), 성별 코드(0~9)만 검증.
 * - checksumEnabled=true(규칙 기준값 true): 2020년 10월 이전 출생자에 한해 기존 Modulo 11 검증번호도 검사.
 * </p>
 * <p>
 * <b>참고:</b> 2020년 10월 이후 번호를 새로 부여·변경받은 사람은 출생일과 무관하게 임의번호라 검증번호 검사에 실패할 수 있어 기본값은 끔입니다.
 * </p>
 *
 * @function validateJumin
 * @param {string} jumin - Resident registration number string | 주민번호 문자열
 * @returns {boolean} Validity status | 유효 여부
 */
const validateJumin = (jumin, checksumEnabled = false) => {
  if (typeof jumin !== 'string') jumin = String(jumin);
  jumin = jumin.replace(/-/g, '');
  if (!/^\d{13}$/.test(jumin)) return false;

  const yy = parseInt(jumin.substring(0, 2), 10);
  const mm = parseInt(jumin.substring(2, 4), 10);
  const dd = parseInt(jumin.substring(4, 6), 10);
  const flag = parseInt(jumin.charAt(6), 10);

  let year;
  if (flag === 9 || flag === 0) {
    year = 1800 + yy;
  } else if (flag === 1 || flag === 2 || flag === 5 || flag === 6) {
    year = 1900 + yy;
  } else if (flag === 3 || flag === 4 || flag === 7 || flag === 8) {
    year = 2000 + yy;
  } else {
    return false;
  }

  // 달력 날짜 유효성 검증 (윤년 포함)
  if (mm < 1 || mm > 12 || dd < 1 || dd > 31) return false;
  const date = new Date(year, mm - 1, dd);
  if (date.getFullYear() !== year || date.getMonth() !== mm - 1 || date.getDate() !== dd) {
    return false;
  }

  // Checksum is opt-in: numbers issued or changed from Oct 2020 carry random digits regardless of birth date. | 검증번호 검사는 선택: 2020-10 이후 부여·변경된 번호는 출생일과 무관하게 임의번호
  if (!checksumEnabled) {
    return true;
  }

  // 2020년 10월 이후 출생자: 행정안전부 개정(뒷자리 6자리 임의번호 부여)으로 체크섬 생략
  if (year > 2020 || (year === 2020 && mm >= 10)) {
    return true;
  }

  // 2020년 10월 이전 출생자: 기존 Modulo 11 체크섬 검증
  const isKorean = flag < 5 || flag > 8;
  let check = 0;

  for (let i = 0; i < 12; i++) {
    if (isKorean) {
      check += ((i % 8) + 2) * parseInt(jumin.charAt(i), 10);
    } else {
      check += (9 - (i % 8)) * parseInt(jumin.charAt(i), 10);
    }
  }

  if (isKorean) {
    check = 11 - (check % 11);
    check %= 10;
  } else {
    const remainder = check % 11;
    if (remainder === 0) check = 1;
    else if (remainder === 10) check = 0;
    else check = remainder;

    const check2 = check + 2;
    check = check2 > 9 ? check2 - 10 : check2;
  }

  return check === parseInt(jumin.charAt(12), 10);
};

/**
 * DATE validation (string yyyyMMdd or yyyy-MM-dd, or Date object).
 * <p>
 * Validates the date format and that the date exists on the calendar (leap years included).
 * There is no year lower bound, same as the server. Supports both string and Date object inputs.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * DATE 검증 (문자열 yyyyMMdd or yyyy-MM-dd, or Date 객체).
 * <p>
 * 날짜 형식과 달력상 존재하는 날짜인지(윤년 포함)를 검증합니다.
 * 서버와 같이 연도 하한은 없습니다. 문자열과 Date 객체 입력을 모두 지원합니다.
 * </p>
 *
 * @function validateDate
 * @param {string|Date} value - Value to validate | 검증 값
 * @returns {boolean} Validity status | 유효 여부
 */
const validateDate = (value) => {
  if (typeof value === 'string') {
    value = value.replace(/[-.]/g, '');
    if (!/^\d{8}$/.test(value)) return false;
    const year = parseInt(value.substring(0, 4));
    const month = parseInt(value.substring(4, 6));
    const day = parseInt(value.substring(6, 8));
    if (isNaN(year) || isNaN(month) || isNaN(day)) return false;
    // No year lower bound, same as the server (a fixed "current year - 100" limit rejected valid birth dates). | 서버와 같이 연도 하한 없음 ("현재 연도 - 100" 고정 하한은 정상 생년월일을 거부했음)
    // JS Date는 존재하지 않는 날짜(2월 30일 등)를 예외 없이 다음 날짜로 굴려버리므로, 만든 Date를
    // 되짚어 입력값과 일치하는지 확인해야 서버(LocalDate.of)와 동일하게 걸러낼 수 있다 | JS Date silently
    // rolls invalid dates over (e.g. Feb 30 -> Mar 2) instead of throwing, so the constructed Date must
    // be checked back against the input to reject them the same way the server's LocalDate.of() does.
    // setFullYear keeps years 0-99 as-is; new Date(50, 0, 1) would map to 1950. | setFullYear 는 0~99년을 그대로 둠 (new Date(50, 0, 1)은 1950년이 됨)
    const parsed = new Date(2000, 0, 1);
    parsed.setFullYear(year, month - 1, day);
    return (
      parsed.getFullYear() === year && parsed.getMonth() === month - 1 && parsed.getDate() === day
    );
  } else if (value instanceof Date) {
    return !isNaN(value.getTime());
  }
  return false;
};

/**
 * Date parsing for DATE_AFTER/DATE_BEFORE (yyyyMMdd with optional '-'/'.' separators, optionally followed by
 * 'T' or a space and HH:mm[:ss[.fraction]], e.g. a datetime-local value).
 * <p>
 * Converts string date formats or Date objects into standardized Date objects, the same way as the server
 * (S2Rule.toComparableDateTime). A date without time is midnight; the fraction is ignored.
 * Returns null if the input cannot be parsed.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * DATE_AFTER/DATE_BEFORE 용 날짜 파싱 (yyyyMMdd, '-'/'.' 구분자 선택, 뒤에 'T' 또는 공백과 HH:mm[:ss[.소수]] 선택 — 예: datetime-local 값).
 * <p>
 * 문자열 날짜 형식 또는 Date 객체를 서버(S2Rule.toComparableDateTime)와 같은 방식으로 Date 객체로 변환합니다.
 * 시간이 없으면 0시, 소수 초는 무시합니다. 입력을 파싱할 수 없는 경우 null을 반환합니다.
 * </p>
 *
 * @function parseDate
 * @param {string|Date} value - Value to parse | 파싱 값
 * @returns {Date|null} Date object or null | Date 객체 or null
 */
const parseDate = (value) => {
  if (typeof value === 'string') {
    const m = DATE_TIME_TEXT.exec(value.trim());
    if (!m) return null;
    const [year, month, day] = [Number(m[1]), Number(m[2]), Number(m[3])];
    const [hour, minute, second] = [Number(m[4] || 0), Number(m[5] || 0), Number(m[6] || 0)];
    if (hour > 23 || minute > 59 || second > 59) return null;
    // setFullYear 는 0~99년을 그대로 둠 (new Date(50, 0, 1)은 1950년). 굴러간(rolled-over) 날짜는 되짚어 걸러냄
    const parsed = new Date(2000, 0, 1);
    parsed.setFullYear(year, month - 1, day);
    parsed.setHours(hour, minute, second, 0);
    if (parsed.getFullYear() !== year || parsed.getMonth() !== month - 1 || parsed.getDate() !== day) {
      return null;
    }
    return parsed;
  } else if (value instanceof Date) {
    return isNaN(value.getTime()) ? null : value;
  }
  return null;
};

// 날짜·일시 문자열: yyyyMMdd(구분자 '-'/'.' 선택) + 선택적 (T|공백)HH:mm[:ss[.소수]] — 서버 S2Rule.DATE_TIME_TEXT 와 같음
const DATE_TIME_TEXT = /^(\d{4})[-.]?(\d{2})[-.]?(\d{2})(?:[T ](\d{2}):(\d{2})(?::(\d{2})(?:\.\d{1,9})?)?)?$/;

/**
 * Shows a validation message for a field using the browser's native constraint validation UI.
 * <p>
 * Priority: the <code>{fieldName}_error</code> proxy element, then the rendered field elements, then a single 1px
 * anchor input when no element of the field is rendered (hidden input, or inside a <code>display:none</code>
 * container). The anchor is placed after the outermost non-rendered ancestor inside the form so that it is rendered
 * and the browser can focus it. It carries the message as <code>aria-label</code> instead of being hidden from
 * assistive technology, and has no <code>name</code> so it is never submitted.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 브라우저 기본 제약 검증 UI 로 필드의 오류 메시지를 표시합니다.
 * <p>
 * 우선순위: <code>{필드명}_error</code> 대리 요소 → 렌더링된 필드 요소 → 필드의 어떤 요소도 렌더링되지 않을 때(히든 입력칸, 또는
 * <code>display:none</code> 컨테이너 안) 1px 앵커 입력칸 하나. 앵커는 폼 안에서 렌더링되지 않는 가장 바깥 조상 바로 뒤에 두어 실제로 그려지고
 * 브라우저가 초점을 줄 수 있게 합니다. 보조기술에서 숨기지 않고 메시지를 <code>aria-label</code>로 제공하며, <code>name</code>이 없어
 * 전송되지 않습니다.
 * </p>
 *
 * @function applyFieldError
 * @param {HTMLFormElement} form - The form | 폼
 * @param {string} fieldName - Full field name | 전체 필드명
 * @param {NodeList|Array} fieldElements - Elements of the field | 필드 요소들
 * @param {string} message - The message to show | 표시할 메시지
 */
const applyFieldError = (form, fieldName, fieldElements, message, byName) => {
  const errorEl = byName
    ? (byName.get(fieldName + '_error') || [])[0]
    : form.querySelector(`[name="${cssAttr(fieldName + '_error')}"]`);
  if (errorEl) {
    if (typeof errorEl.setCustomValidity === 'function') {
      errorEl.setCustomValidity(message);
    } else {
      errorEl.textContent = message;
    }
    return;
  }

  const elements = Array.from(fieldElements).filter((el) => typeof el.setCustomValidity === 'function');
  if (elements.length === 0) return;

  const rendered = elements.filter((el) => !isNotRendered(el));
  if (rendered.length > 0) {
    rendered.forEach((el) => el.setCustomValidity(message));
    return;
  }

  // No element of the field is rendered: one anchor per field (not per radio/checkbox) | 필드 요소가 하나도 렌더링되지 않음: 라디오/체크박스도 필드당 앵커 하나
  const dummy = document.createElement('input');
  dummy.type = 'text';
  dummy.tabIndex = -1;
  dummy.setAttribute('aria-label', message);
  dummy.className = '__s2_dummy_anchor__';
  dummy.style.cssText =
    'position:absolute;width:1px;height:1px;opacity:0;' +
    'pointer-events:none;border:0;padding:0;margin:0;outline:none;';

  // Climb out of non-rendered containers (closed tab, accordion) so the anchor itself is rendered | 렌더링되지 않는 컨테이너(닫힌 탭·아코디언) 밖으로 올라가 앵커가 그려지도록 함
  let host = elements[0];
  while (host.parentElement && host.parentElement !== form && isNotRendered(host.parentElement)) {
    host = host.parentElement;
  }
  // Go after anchors already placed there so the bubble order follows the field order | 이미 놓인 앵커 뒤에 두어 말풍선 순서가 필드 순서를 따르도록 함
  while (host.nextElementSibling && host.nextElementSibling.classList.contains('__s2_dummy_anchor__')) {
    host = host.nextElementSibling;
  }
  host.insertAdjacentElement('afterend', dummy);
  dummy.setCustomValidity(message);
};

/**
 * Returns whether an element produces no box (hidden input or <code>display:none</code> itself or in an ancestor).
 * <p>
 * Uses <code>getClientRects()</code> rather than <code>offsetParent</code>, which is also null for rendered
 * <code>position:fixed</code> elements.
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 요소가 박스를 만들지 않는지(히든 입력칸, 또는 자신·조상이 <code>display:none</code>) 반환합니다.
 * <p>
 * 렌더링된 <code>position:fixed</code> 요소에서도 null 인 <code>offsetParent</code> 대신 <code>getClientRects()</code>를 씁니다.
 * </p>
 *
 * @function isNotRendered
 * @param {Element} el - The element | 요소
 * @returns {boolean} true if not rendered | 렌더링되지 않으면 true
 */
const isNotRendered = (el) => {
  if (el.type === 'hidden') return true;
  if (typeof el.getClientRects === 'function') return el.getClientRects().length === 0;
  return !el.offsetParent;
};

/**
 * Escapes special characters for use in a regular expression.
 * <p>
 * Ensures that characters like ., *, +, ?, ^, $, {, }, (, ), |, [, ], and \ are treated as literals.
 * </p>
 *
 * @function escapeRegExp
 * @param {string} string - The string to escape
 * @returns {string} The escaped string
 */
const escapeRegExp = (string) => {
  return string.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'); // $& means the whole matched string
};

/**
 * Picks the Korean or English text of a system message (shown to users, not from the rules JSON) by the page
 * language: {@code <html lang>} first, then the browser language. Korean when it cannot be determined (outside a
 * browser), as before.
 *
 * @function systemMessage
 * @param {string} ko - Korean text
 * @param {string} en - English text
 * @returns {string} The text for the page language
 */
const systemMessage = (ko, en) => {
  let lang = '';
  try {
    lang =
      (typeof document !== 'undefined' && document.documentElement && document.documentElement.lang) ||
      (typeof navigator !== 'undefined' && navigator.language) ||
      '';
  } catch (e) {
    lang = '';
  }
  return !lang || String(lang).toLowerCase().startsWith('ko') ? ko : en;
};

/**
 * Plain decimal number notation shared with the server validator (S2Rule.NUMERIC_PATTERN).
 */
const NUMERIC_PATTERN = /^[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?$/;

/**
 * Parses a plain decimal number exactly as { sign, digits, exp } (value = sign × digits × 10^exp, digits without
 * leading/trailing zeros), or returns null if the value is not a finite plain decimal number.
 *
 * @function toExactDecimal
 * @param {*} value - The value to parse
 * @returns {{sign: number, digits: string, exp: number}|null} The exact decimal, or null
 */
const toExactDecimal = (value) => {
  let str;
  if (typeof value === 'number') {
    if (!Number.isFinite(value)) return null;
    str = String(value); // 가장 짧은 십진 표기(서버 BigDecimal.valueOf(double) 과 같은 값)
  } else if (typeof value === 'bigint') {
    str = value.toString();
  } else {
    if (value === null || value === undefined) return null;
    str = String(value).trim();
  }
  if (!NUMERIC_PATTERN.test(str)) return null;
  const m = /^([+-]?)(\d*)(?:\.(\d*))?(?:[eE]([+-]?\d+))?$/.exec(str);
  if (!m) return null;
  const fraction = m[3] || '';
  let exp = (m[4] ? Number(m[4]) : 0) - fraction.length;
  // 서버 BigDecimal 이 표현할 수 없는 지수(scale 범위 초과)는 숫자가 아닌 것으로 봄
  if (!Number.isSafeInteger(exp) || Math.abs(exp) > 2147483647) return null;
  const all = ((m[2] || '') + fraction).replace(/^0+/, '');
  if (all === '') return { sign: 0, digits: '', exp: 0 };
  const digits = all.replace(/0+$/, '');
  exp += all.length - digits.length;
  return { sign: m[1] === '-' ? -1 : 1, digits, exp };
};

/**
 * Compares two plain decimal numbers exactly, like the server's BigDecimal.compareTo: unlike Number, values with
 * more than 15-16 significant digits (9007199254740993 vs 9007199254740992) are told apart.
 *
 * @function compareExactDecimal
 * @param {*} a - First value
 * @param {*} b - Second value
 * @returns {number} -1, 0 or 1, or NaN if either value is not a finite plain decimal number
 */
const compareExactDecimal = (a, b) => {
  const x = toExactDecimal(a);
  const y = toExactDecimal(b);
  if (!x || !y) return NaN;
  if (x.sign !== y.sign) return x.sign < y.sign ? -1 : 1;
  if (x.sign === 0) return 0;
  // 크기 비교: 가장 높은 자리의 위치가 같으면 숫자열을 같은 길이로 맞춰 사전 순 비교
  const topX = x.digits.length + x.exp;
  const topY = y.digits.length + y.exp;
  let magnitude;
  if (topX !== topY) {
    magnitude = topX < topY ? -1 : 1;
  } else {
    const length = Math.max(x.digits.length, y.digits.length);
    const dx = x.digits.padEnd(length, '0');
    const dy = y.digits.padEnd(length, '0');
    magnitude = dx === dy ? 0 : dx < dy ? -1 : 1;
  }
  return x.sign > 0 ? magnitude : -magnitude;
};

/**
 * Rules JSON format version this script reads (S2RulesJsonWriter.SCHEMA_VERSION on the server).
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 이 스크립트가 읽는 규칙 JSON 형식 버전 (서버의 S2RulesJsonWriter.SCHEMA_VERSION).
 */
const SCHEMA_VERSION = 1;

// Versions already warned about, so a mismatch is logged once per version. | 이미 경고한 버전 (버전당 한 번만 기록)
const warnedSchemaVersions = new Set();

/**
 * Returns the field rules array from parsed rules JSON: {@code {schemaVersion, fields}} or the pre-2.0.0 bare array.
 * <p>
 * A newer {@code schemaVersion} means the server and this script come from different releases; it is logged once and
 * the rules are still applied as far as they are understood (the server validates on submit regardless).
 * </p>
 *
 * <p>
 * <b>[한국어 설명]</b>
 * </p>
 * 파싱한 규칙 JSON 에서 필드 규칙 배열을 꺼냅니다. {@code {schemaVersion, fields}} 형식과 2.0.0 이전의 배열 형식을 모두 받습니다.
 * <p>
 * 더 높은 {@code schemaVersion}은 서버와 이 스크립트의 릴리스가 다르다는 뜻이며, 한 번 기록하고 이해하는 범위에서 규칙을 적용합니다
 * (제출 시 서버 검증은 그대로 수행됨).
 * </p>
 *
 * @function toFieldRules
 * @param {*} parsed - Parsed rules JSON | 파싱한 규칙 JSON
 * @returns {Array} The field rules, or an empty array when the shape is unknown | 필드 규칙 배열, 형식을 모르면 빈 배열
 */
const toFieldRules = (parsed) => {
  if (Array.isArray(parsed)) return parsed;
  if (!parsed || typeof parsed !== 'object' || !Array.isArray(parsed.fields)) return [];
  const version = parsed.schemaVersion;
  if (typeof version === 'number' && version > SCHEMA_VERSION && !warnedSchemaVersions.has(version)) {
    warnedSchemaVersions.add(version);
    console.warn(
      `[S2Validator] Rules schemaVersion ${version} is newer than this script supports (${SCHEMA_VERSION}); ` +
        'update s2.validator.js to the server release. | 규칙 schemaVersion 이 이 스크립트보다 높습니다. ' +
        's2.validator.js 를 서버 릴리스와 맞추십시오.'
    );
  }
  return parsed.fields;
};

// 초기화 상태 관리용 (중복 리스너 등록 방지)
let isS2ValidatorInitialized = false;

// 라이브러리 로드 시 기본 초기화
initS2Validator();
