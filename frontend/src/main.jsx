import React from 'react'
import ReactDOM from 'react-dom/client'
import App from './App.jsx'
import 'pretendard/dist/web/variable/pretendardvariable-dynamic-subset.css'   // 글꼴 직접 포함 (OFL, 필요한 글자 묶음만 받음)
import './styles/tokens.css'
import './index.css'

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>
)

// PWA: 화면 틀만 캐시하는 서비스 워커 (public/sw.js). https 또는 localhost에서만 등록됨
if ('serviceWorker' in navigator && window.isSecureContext) {
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('/sw.js').catch(() => { /* 등록 실패해도 사이트는 그대로 */ })
  })
}
