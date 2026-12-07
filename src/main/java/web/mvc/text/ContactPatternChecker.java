package web.mvc.text;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 글에 연락처 "형태"가 들어 있는지 규칙으로 검사 (4-2)
 * 연락처는 매칭이 확정된 상대에게만 공개하므로 닉네임·한 줄 메시지·자기소개·원하는 데이트에 적지 못하게 함
 * - 키워드만으로는 막지 않음 ("인스타 감성 카페", "카톡은 잘 안 봐요"는 통과)
 * - 7장 안전 검사에서 AI 검사를 이 검사 앞에 붙임
 */
@Component
public class ContactPatternChecker {

    private static final List<Pattern> PATTERNS = List.of(
            // 휴대전화: 010/011/016~019 + 7~8자리, 숫자 사이 공백·점·하이픈 허용
            Pattern.compile("(?<!\\d)01[016-9](?:[\\s.\\-]*\\d){7,8}(?!\\d)"),
            // 메신저·SNS 링크 (http 없이 적어도 막음)와 그 밖의 http(s) 링크
            Pattern.compile("(?i)(?:open|pf|qr)\\.kakao\\.com|kakao\\.me|instagram\\.com|instagr\\.am|ig\\.me|https?://"),
            // @아이디: @ 뒤 영문·숫자·._ 3자 이상 (이메일 주소의 @는 앞에 글자가 붙어 있어서 제외)
            Pattern.compile("(?<![A-Za-z0-9._%+\\-])@[A-Za-z0-9._]{3,}"),
            // 키워드 바로 뒤 구분자(:, 공백, "아이디"/"id") + 영문·숫자 아이디 ("카톡 abc123", "인스타: my.id", "카카오톡 아이디 lov3")
            Pattern.compile("(?i)(?<![A-Za-z0-9])(?:카카오톡|카톡|카카오|kakaotalk|kakao|katalk|인스타그램|인스타|instagram|insta|ig|dm)"
                    + "(?:\\s*(?:아이디|id)\\s*[:：]?\\s*|\\s*[:：]\\s*|\\s+)[A-Za-z0-9._]{3,}")
    );

    public boolean containsContact(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        return PATTERNS.stream().anyMatch(p -> p.matcher(text).find());
    }
}
