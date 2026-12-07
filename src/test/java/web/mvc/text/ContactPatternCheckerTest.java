package web.mvc.text;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

// 연락처 "형태"만 막고, 키워드가 들어간 일반 문장은 통과
class ContactPatternCheckerTest {

    private final ContactPatternChecker checker = new ContactPatternChecker();

    @ParameterizedTest
    @ValueSource(strings = {
            // 전화번호
            "010-1234-5678", "연락은 010 1234 5678로", "01012345678", "010.123.4567", "011-234-5678", "019 1234 5678 문자 주세요",
            // 링크
            "open.kakao.com/o/sAbc123", "https://open.kakao.com/o/sAbc", "OPEN.KAKAO.COM/o/x", "instagram.com/lov3_user",
            "https://linktr.ee/me", "pf.kakao.com/_abc",
            // @아이디
            "@love_me.22", "인스타 @abc", "팔로우 @lov3user",
            // 키워드 + 구분자 + 아이디
            "카톡 abc123", "카톡: abc123", "카톡:abc123", "카카오톡 아이디 lov3_user", "카카오 아이디: lov3", "kakao:abc12",
            "인스타 my.insta_", "insta abc_def", "IG: hello.world", "instagram lov3.kr", "DM abc123", "카톡id abc99"
    })
    void 연락처_형태는_막는다(String text) {
        assertThat(checker.containsContact(text)).as(text).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "인스타 감성 카페 좋아해요", "카톡은 잘 안 봐요", "DM 주세요", "카카오프렌즈 굿즈 모아요", "인스타그램보다 직접 만나는 게 좋아요",
            "1995년생이에요", "키 180", "2024.10.12 전시 다녀왔어요", "주말 10시부터 6시까지 시간 돼요", "010은 비밀",
            "big apple 좋아해요", "메일은 me@example.com", "하루 2잔 커피", "카톡 답장 느려요", "인스타 사진 찍는 거 좋아해요",
            "", "   "
    })
    void 연락처가_아닌_문장은_통과한다(String text) {
        assertThat(checker.containsContact(text)).as(text).isFalse();
    }
}
