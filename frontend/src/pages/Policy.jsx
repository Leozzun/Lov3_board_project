import { Link } from 'react-router-dom'

// 이용약관·개인정보처리방침 (로그인 없이 볼 수 있음). 전문은 U8에서 초안 작성 — 지금은 요약만, 법률 검토 전
function PolicyLayout({ title, children }) {
  return (
    <div className="page">
      <div className="container" style={{ padding: '20px 16px 64px', maxWidth: '720px' }}>
        <Link to="/" className="ui-meta" style={{ fontWeight: 'var(--fw-strong)' }}>← 처음으로</Link>
        <h1 className="ui-page-title" style={{ margin: '12px 0 12px' }}>{title}</h1>
        <p className="ui-warn" style={{ fontSize: 'var(--fs-14)', marginBottom: '14px' }}>
          전문은 준비 중이에요. 아래는 지금 서비스가 지키는 내용의 요약이고, 법률 검토를 거친 문서가 아니에요.
        </p>
        <div className="ui-card" style={{ fontSize: 'var(--fs-15)', color: 'var(--c-text)', lineHeight: 1.85, padding: '4px 20px 20px' }}>{children}</div>
      </div>
    </div>
  )
}

const h2 = { fontSize: 'var(--fs-18)', fontWeight: 'var(--fw-title)', margin: '20px 0 8px' }
const ul = { paddingLeft: '20px' }

export function Terms() {
  return (
    <PolicyLayout title="이용약관">
      <h2 style={h2}>가입</h2>
      <ul style={ul}>
        <li>등록된 학교 메일로만 가입할 수 있어요. 가입하면 그 학교 회원으로 인증돼요.</li>
        <li>만 14세 이상만 가입할 수 있어요. 가입할 때 "만 14세 이상입니다"에 직접 체크해요.</li>
        <li>과팅·학팅은 만 19세 이상만 참여할 수 있어요. 처음 참여할 때 생년월일을 받아 확인해요.</li>
        <li>성별·생년월일은 한 번 입력하면 바꿀 수 없어요. 나이나 생년월일을 거짓으로 알리면 이용이 제한될 수 있어요.</li>
      </ul>
      <h2 style={h2}>지켜 주세요</h2>
      <ul style={ul}>
        <li>게시판에 전화번호·이메일·메신저 ID·오픈채팅 링크 같은 개인 연락처를 쓰면 저장되지 않아요. 과팅·학팅은 매칭이 확정되면 대표가 만든 오픈채팅방에서 만나요.</li>
        <li>욕설·혐오·성희롱·사칭·금전 요구는 신고되면 글 삭제, 이용 정지가 될 수 있어요.</li>
      </ul>
      <h2 style={h2}>탈퇴</h2>
      <ul style={ul}>
        <li>탈퇴하면 개인정보와 작성한 글·댓글이 모두 삭제돼요. 이용 정지 중에는 관리자에게 문의해 주세요.</li>
      </ul>
    </PolicyLayout>
  )
}

export function Privacy() {
  return (
    <PolicyLayout title="개인정보처리방침">
      <h2 style={h2}>모으는 정보</h2>
      <ul style={ul}>
        <li>가입: 아이디, 비밀번호(암호화), 학교 메일(로그인 계정 확인·안내용), 약관 동의·만 14세 이상 확인 기록</li>
        <li>가입 직후(온보딩): 닉네임, 성별</li>
        <li>과팅·학팅 첫 참여 때: 생년월일 (만 19세 이상 확인)</li>
        <li>선택: 프로필 사진, 자기소개, 한 줄 메시지, 취향 태그, 학과</li>
        <li>학교 인증: 학교와 인증 시각, 같은 학교 메일로 여러 계정을 만들지 못하게 확인하는 해시. 학교를 바꿀 때 쓴 새 학교 메일은 해시만 보관해요</li>
        <li>우리 학교 추가 요청: 메일 주소의 @ 뒷부분(학교 도메인)만 기록해요</li>
        <li>시간표·학점: 본인만 볼 수 있어요. 미팅 목록에서 모임 시각에 내 수업이 있는지(공강 표시)와 신청할 때 수업이 겹치는지 확인하는 데만 쓰이고, 과목 이름이나 시간표는 다른 사람에게 보이지 않아요</li>
        <li>시간표 사진(선택, 처음 한 번 동의): AI로 과목만 읽고 사진은 저장하지 않아요(서버·클라우드 저장소·기록 어디에도 남기지 않고 바로 지움). 해외 리전에서 처리될 수 있어요</li>
        <li>시간표 글 붙여넣기(선택): AI로 과목만 정리하고 글은 저장하지 않아요. 보내기 전에 메일·전화번호·학번 같은 긴 숫자는 가려요</li>
      </ul>
      <h2 style={h2}>AI 처리와 국외 이전</h2>
      <ul style={ul}>
        <li>일부 기능(시간표 정리 등)은 AWS Bedrock의 AI로 처리하고, 해외 리전에서 처리될 수 있어요.</li>
        <li>회원 ID·실명·연락처·학교 메일은 보내지 않아요. 사진은 보내지 않고, 시간표 사진만 동의를 받은 뒤 과목을 읽는 데 쓰고 바로 삭제해요(저장하지 않음).</li>
      </ul>
      <h2 style={h2}>보관과 삭제</h2>
      <ul style={ul}>
        <li>게시글·댓글을 지우면 화면에서는 바로 사라지고, 신고 처리를 위해 30일 보관한 뒤 완전히 삭제해요.</li>
        <li>익명 글의 작성자는 신고된 글만 관리자가 확인하고, 확인 기록을 남겨요. 외부에는 법적 요청이 있을 때만 제공해요.</li>
        <li>탈퇴하면 개인정보는 바로 삭제돼요. 이용 정지 후 탈퇴한 경우 부정 가입을 막으려고 가입 이메일·학교 메일의 해시만 보관해요.</li>
      </ul>
    </PolicyLayout>
  )
}
