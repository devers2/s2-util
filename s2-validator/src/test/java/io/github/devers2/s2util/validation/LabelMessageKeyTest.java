package io.github.devers2.s2util.validation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 필드 라벨을 메시지 키 참조({@code "#{키}"})로 쓰면 요청 로케일의 문구로 바뀐다 — 오류 메시지, 필드 간 비교 대상, 규칙 JSON 모두.
 */
class LabelMessageKeyTest {

    public record Signup(String email, String password, String passwordConfirm) {
    }

    @BeforeEach
    void setUp() {
        S2Validator.setMessageResolver((key, locale) -> switch (key + "/" + locale.getLanguage()) {
            case "term.email/ko" -> Optional.of("이메일");
            case "term.email/en" -> Optional.of("Email");
            case "term.password/ko" -> Optional.of("비밀번호");
            case "term.password/en" -> Optional.of("Password");
            case "term.passwordConfirm/ko" -> Optional.of("비밀번호 확인");
            default -> Optional.empty();
        });
    }

    @AfterEach
    void tearDown() {
        S2Validator.resetAll();
    }

    private static final S2Validator<Signup> VALIDATOR = S2Validator.<Signup>builder()
            .field("email", "#{term.email}").rule(S2RuleType.REQUIRED)
            .field("password", "#{term.password}").rule(S2RuleType.REQUIRED)
            .field("passwordConfirm", "#{term.passwordConfirm}").rule(S2RuleType.EQUALS_FIELD, "password")
            .build();

    private static List<String> messages(Signup target, Locale locale) {
        List<String> out = new ArrayList<>();
        VALIDATOR.validate(target, e -> out.add(e.defaultMessage()), locale);
        return out;
    }

    @Test
    @DisplayName("오류 메시지의 라벨이 로케일별 문구로 바뀌고 조사도 맞는다")
    void labelInMessage() {
        List<String> ko = messages(new Signup(null, "a", "a"), Locale.KOREAN);
        Assertions.assertTrue(ko.get(0).startsWith("이메일은"), ko.get(0));
        List<String> en = messages(new Signup(null, "a", "a"), Locale.ENGLISH);
        Assertions.assertTrue(en.get(0).contains("Email"), en.get(0));
    }

    @Test
    @DisplayName("필드 간 비교 대상 라벨도 메시지 키로 푼다")
    void crossFieldTargetLabel() {
        List<String> ko = messages(new Signup("a@b.co", "a", "b"), Locale.KOREAN);
        Assertions.assertTrue(ko.get(0).contains("비밀번호 확인") && ko.get(0).contains("비밀번호"), ko.get(0));
        Assertions.assertFalse(ko.get(0).contains("#{"), ko.get(0));
    }

    @Test
    @DisplayName("규칙 JSON 의 label 과 message 는 요청 로케일 문구")
    void rulesJson() {
        String ko = VALIDATOR.getRulesJson(Locale.KOREAN);
        Assertions.assertTrue(ko.contains("\"label\":\"이메일\""), ko);
        Assertions.assertFalse(ko.contains("#{term.email}"), ko);
        String en = VALIDATOR.getRulesJson(Locale.ENGLISH);
        Assertions.assertTrue(en.contains("\"label\":\"Email\""), en);
    }

    @Test
    @DisplayName("없는 키는 키 자체를 보여 주고, 일반 라벨은 그대로")
    void fallback() {
        S2Validator<Signup> v = S2Validator.<Signup>builder()
                .field("email", "#{term.unknown}").rule(S2RuleType.REQUIRED)
                .field("password", "비밀번호").rule(S2RuleType.REQUIRED)
                .build();
        List<String> out = new ArrayList<>();
        v.validateAll(new Signup(null, null, null), Locale.KOREAN).toMap().values().forEach(out::addAll);
        Assertions.assertTrue(out.get(0).startsWith("term.unknown"), out.get(0));
        Assertions.assertTrue(out.get(1).startsWith("비밀번호는"), out.get(1));
    }
}
