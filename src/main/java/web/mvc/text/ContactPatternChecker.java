package web.mvc.text;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 글에 연락처 "형태"가 들어 있는지 규칙으로 검사 (4-2, U3에서 모드 2개)
 * 연락처는 매칭이 확정된 상대에게만 공개하므로 닉네임·한 줄 메시지·자기소개·원하는 데이트에 적지 못하게 함
 * - 키워드만으로는 막지 않음 ("인스타 감성 카페", "카톡은 잘 안 봐요", "인스타 ootd 사진"은 통과)
 * - 거부 메시지는 걸린 부분을 보여줌 (rejectMessage). 7장 AI 검사도 같은 형식을 씀
 * - 7장 안전 검사에서 AI 검사를 이 검사 앞에 붙임
 */
@Component
public class ContactPatternChecker {

    private static final String KEYWORD = "(?i)(?<![A-Za-z0-9])(?:카카오톡|카톡|카카오|kakaotalk|kakao|katalk|인스타그램|인스타|instagram|insta|ig|dm)";

    // 검사 모드 (U3, SPEC 12장): 공통(전화·이메일·@아이디·키워드+아이디)은 같고 링크 규칙만 다름
    public enum Mode {
        STRICT,      // 프로필·과팅 신청 메시지: 모든 http(s) 링크와 메신저·SNS 주소 차단 (4-2 동작 그대로)
        COMMUNITY    // 게시판 글·댓글: 연락 수단 링크(CONTACT_LINK)만 차단, 일반 웹 링크 허용
    }

    // 휴대전화: 010/011/016~019 + 7~8자리, 숫자 사이 공백·점·하이픈 허용
    private static final Pattern PHONE = Pattern.compile("(?<!\\d)01[016-9](?:[\\s.\\-]*\\d){7,8}(?!\\d)");
    // 이메일 주소
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}");
    // http(s) 링크 전부, http 없이 쓴 메신저·SNS·링크 모음 주소 (경로까지 표시) — STRICT
    private static final Pattern ANY_LINK = Pattern.compile("(?i)(?:https?://|(?<![A-Za-z0-9.])(?:(?:open|pf|qr)\\.kakao\\.com|kakao\\.me|(?:www\\.)?instagram\\.com|instagr\\.am|ig\\.me|linktr\\.ee)(?![A-Za-z0-9\\-]))[^\\s]*");
    // 연락 수단 링크 (http 있든 없든) — COMMUNITY. 오픈채팅·텔레그램·인스타 계정·라인·디스코드 초대·링크 모음·왓츠앱·메신저
    // 인스타는 계정 주소만 (게시물 /p/, 릴스 /reel(s)/, /tv/, /explore/는 허용). 목록을 바꾸면 ContactPatternCheckerTest도 같이
    private static final Pattern CONTACT_LINK = Pattern.compile("(?i)(?<![A-Za-z0-9.\\-])(?:https?://)?(?:www\\.)?(?:"
            + "(?:open|pf|qr)\\.kakao\\.com|kakao\\.me|t\\.me|telegram\\.me|ig\\.me|instagr\\.am|line\\.me|lin\\.ee"
            + "|discord\\.gg|discord(?:app)?\\.com/invite|linktr\\.ee|wa\\.me|m\\.me"
            + "|instagram\\.com/(?!(?:p|reel|reels|tv|explore)/)[A-Za-z0-9._]+"
            + ")(?![A-Za-z0-9\\-])[^\\s]*");
    // @아이디: @ 뒤 영문·숫자·._ 3자 이상 (이메일 주소는 위에서 처리)
    private static final Pattern AT_ID = Pattern.compile("(?<![A-Za-z0-9._%+\\-])@[A-Za-z0-9._]{3,}");
    // 키워드 + ":" 또는 "아이디"/"id" + 영문·숫자 아이디 ("카톡: abc", "카카오톡 아이디 lov3")
    private static final Pattern KEYWORD_COLON_ID = Pattern.compile(KEYWORD + "\\s*(?:(?:아이디|id)\\s*[:：]?|[:：])\\s*[A-Za-z0-9._]{3,}");
    // 키워드 + 공백 + 숫자·_·.(가운데)가 들어간 아이디 ("카톡 abc123", "insta abc_12"). "인스타 ootd 사진"은 통과
    private static final Pattern KEYWORD_SPACE_ID = Pattern.compile(KEYWORD + "\\s+(?=[A-Za-z0-9._]{3,})[A-Za-z0-9._]*(?:[0-9_]|\\.[A-Za-z0-9])[A-Za-z0-9._]*");

    private static final List<Pattern> STRICT_PATTERNS = List.of(PHONE, EMAIL, ANY_LINK, AT_ID, KEYWORD_COLON_ID, KEYWORD_SPACE_ID);
    private static final List<Pattern> COMMUNITY_PATTERNS = List.of(PHONE, EMAIL, CONTACT_LINK, AT_ID, KEYWORD_COLON_ID, KEYWORD_SPACE_ID);

    // 엄격 모드 (프로필 등 기존 호출)
    public Optional<String> findContact(String text) {
        return findContact(text, Mode.STRICT);
    }

    // 연락처로 보이는 첫 부분 (글 앞쪽에 있는 것)
    public Optional<String> findContact(String text, Mode mode) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        int bestStart = Integer.MAX_VALUE;
        String best = null;
        for (Pattern pattern : mode == Mode.COMMUNITY ? COMMUNITY_PATTERNS : STRICT_PATTERNS) {
            Matcher matcher = pattern.matcher(text);
            if (matcher.find() && matcher.start() < bestStart) {
                bestStart = matcher.start();
                best = matcher.group().strip();
            }
        }
        return Optional.ofNullable(best);
    }

    public boolean containsContact(String text) {
        return findContact(text).isPresent();
    }

    // 거부 메시지: 걸린 부분을 그대로 보여줌
    public static String rejectMessage(String found) {
        return "연락처로 보이는 부분이 있어요: '" + found + "'";
    }
}
