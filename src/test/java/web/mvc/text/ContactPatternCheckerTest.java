package web.mvc.text;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

// 연락처 "형태"만 막고, 키워드가 들어간 일반 문장은 통과
class ContactPatternCheckerTest {

    private final ContactPatternChecker checker = new ContactPatternChecker();

    @ParameterizedTest
    @ValueSource(strings = {
            // 전화번호
            "010-1234-5678", "연락은 010 1234 5678로", "01012345678", "010.123.4567", "011-234-5678", "019 1234 5678 문자 주세요",
            // 이메일
            "abc@gmail.com", "메일은 me@example.com", "lov3.user_1@naver.co.kr로 주세요",
            // http(s) 링크 전부
            "https://open.kakao.com/o/sAbc", "https://linktr.ee/me", "http://example.com",
            // http 없이 쓴 도메인
            "open.kakao.com/o/sAbc123", "OPEN.KAKAO.COM/o/x", "pf.kakao.com/_abc", "kakao.me/lov3", "instagram.com/lov3_user",
            "www.instagram.com/abc", "linktr.ee/abc", "ig.me/abc",
            // @아이디
            "@love_me.22", "인스타 @abc", "팔로우 @lov3user",
            // 키워드 + ":"·"아이디" + 아이디 (숫자 없어도 막음)
            "카톡: abc", "카톡:abcd", "카카오톡 아이디 lovely", "카카오 아이디: lov3", "kakao:abc12", "IG: hello.world", "카톡id abc", "인스타 id myname",
            // 키워드 + 공백 + 숫자·_·. 이 들어간 아이디
            "카톡 abc123", "insta abc_12", "인스타 my.insta", "insta abc_def", "instagram lov3.kr", "DM abc123"
    })
    void 연락처_형태는_막는다(String text) {
        assertThat(checker.containsContact(text)).as(text).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "인스타 감성 카페 좋아해요", "카톡은 잘 안 봐요", "DM 주세요", "카카오프렌즈 굿즈 모아요", "인스타그램보다 직접 만나는 게 좋아요",
            "인스타 ootd 사진", "인스타 맛집 abc", "insta vibe 좋아요", "카톡 hello 해요", "인스타 abc.",
            "1995년생이에요", "키 180", "2024.10.12 전시 다녀왔어요", "주말 10시부터 6시까지 시간 돼요", "010은 비밀",
            "big apple 좋아해요", "하루 2잔 커피", "카톡 답장 느려요", "인스타 사진 찍는 거 좋아해요", "instagram.comic 아님",
            "", "   "
    })
    void 연락처가_아닌_문장은_통과한다(String text) {
        assertThat(checker.containsContact(text)).as(text).isFalse();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "카톡 abc123 으로 연락 주세요 | 카톡 abc123",
            "편하게 010-1234-5678로 문자 | 010-1234-5678",
            "메일 me@example.com 주세요 | me@example.com",
            "여기로 open.kakao.com/o/abc 와요 | open.kakao.com/o/abc",
            "IG: hello.world 팔로우 | IG: hello.world",
    })
    void 걸린_부분을_찾아준다(String text, String expected) {
        assertThat(checker.findContact(text)).contains(expected);
    }

    @Test
    void 여러_개면_앞에_있는_것을_보여준다() {
        assertThat(checker.findContact("인스타 @first 아니면 010-1234-5678")).contains("@first");
    }

    @Test
    void 거부_메시지_형식() {
        assertThat(ContactPatternChecker.rejectMessage("카톡 abc123")).isEqualTo("연락처로 보이는 부분이 있어요: '카톡 abc123'");
    }

    // ---------- 커뮤니티 모드 (게시판, U3) ----------

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "오픈채팅 https://open.kakao.com/o/abcd 들어오세요", "open.kakao.com/o/abcd", "텔레그램 t.me/abc_12",
            "인스타 계정 instagram.com/abc_12", "https://www.instagram.com/abc.def/", "디코 discord.gg/xyz12",
            "discord.com/invite/abc", "line.me/ti/p/abc", "linktr.ee/abc", "wa.me/821012345678",
            "010-1234-5678로 연락", "메일 abc@naver.com", "카톡 abc123", "카톡: abcd", "@abc_12 dm 주세요"
    })
    void 커뮤니티_모드도_개인_연락처와_연락_수단_링크는_막는다(String text) {
        assertThat(checker.findContact(text, ContactPatternChecker.Mode.COMMUNITY)).isPresent();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "기사 https://news.naver.com/article/123 참고", "학교 공지 https://www.shingu.ac.kr/notice/1",
            "인스타 게시물 https://www.instagram.com/p/AbC123/", "릴스 instagram.com/reel/xyz", "유튜브 https://youtu.be/abc",
            "블로그 blog.naver.com/abc/123", "인스타 감성 카페 추천", "카톡은 잘 안 봐요", "notion.so/abc"
    })
    void 커뮤니티_모드는_일반_링크를_허용한다(String text) {
        assertThat(checker.findContact(text, ContactPatternChecker.Mode.COMMUNITY)).isEmpty();
    }

    @Test
    void 엄격_모드는_일반_링크도_막는다() {
        assertThat(checker.findContact("기사 https://news.naver.com/article/123")).contains("https://news.naver.com/article/123");
        assertThat(checker.findContact("https://www.instagram.com/p/AbC123/", ContactPatternChecker.Mode.STRICT)).isPresent();
    }
}
