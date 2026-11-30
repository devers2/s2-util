package io.github.devers2.s2util.core;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * "(이)랑" 조사 자동 완성 — 받침이 있으면 "이랑", 없으면 "랑"(ㄹ 받침도 "이랑").
 */
class S2JosaRangTest {

    @Test
    @DisplayName("(이)랑: 받침 유무에 맞춰 자동 완성")
    void rang() {
        Assertions.assertEquals("한마디랑", S2StringUtil.appendJosa("한마디", "이랑"));
        Assertions.assertEquals("한마디랑", S2StringUtil.appendJosa("한마디", "랑"));
        Assertions.assertEquals("멍석이랑", S2StringUtil.appendJosa("멍석", "랑"));
        Assertions.assertEquals("깃발이랑", S2StringUtil.appendJosa("깃발", "랑"));
        Assertions.assertEquals("멍석이랑 한마디랑", S2StringUtil.formatMessage("{0|랑} {1|이랑}", "멍석", "한마디"));
    }

    @Test
    @DisplayName("(이)랑: 한글이 아닌 끝 글자는 두 형태를 함께 표시")
    void rangNonHangul() {
        Assertions.assertEquals("ABC(이)랑", S2StringUtil.appendJosa("ABC", "랑"));
    }
}
