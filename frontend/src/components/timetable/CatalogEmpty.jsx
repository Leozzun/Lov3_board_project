import { Link } from 'react-router-dom'

// 보여 줄 것이 없을 때 (시간표·과목 칸 공용). 얼마나 모여야 보이는지는 화면에 적지 않음
export default function CatalogEmpty({ department, onClose }) {
  return (
    <>
      <div className="ts-empty">
        {department ? <p>아직 보여 줄 목록이 없어요. 같은 과목을 넣은 사람이 더 생기면 보여요.</p> : (
          <>
            <p>학과를 입력하면 우리 과 시간표와 과목을 볼 수 있어요.</p>
            <Link to="/mypage" className="ui-btn primary">학과 입력하러 가기</Link>
          </>
        )}
      </div>
      <div className="ts-actions"><span className="ts-gap" /><button type="button" className="ui-btn soft" onClick={onClose}>닫기</button></div>
    </>
  )
}
