import { locale } from '@/i18n'

// 구글 로그인 페이지로 이동했다가 /login/google로 돌아온다(OpenID Connect, response_type=id_token).
// 구글은 서명한 ID 토큰을 주소의 # 뒤에 붙여 준다. # 뒤는 서버로 전송되지 않는다. 토큰이 진짜인지는 백엔드가 확인한다.
// https://developers.google.com/identity/openid-connect/reference
const GOOGLE_LOGIN_URL = 'https://accounts.google.com/o/oauth2/v2/auth'
const STORAGE_KEY = 'bilim.googleLogin'

// action: 돌아와서 할 일('login' | 'withdraw'), redirect: 로그인한 뒤 갈 주소
export function goToGoogle({ clientId, action, redirect = null }) {
  // state: 우리가 보낸 요청의 답인지, nonce: 이번 요청에 준 토큰인지 돌아온 뒤에 확인한다.
  // 없으면 남이 만든 주소를 눌렀을 때 남의 계정으로 로그인될 수 있다.
  const request = { state: randomText(), nonce: randomText(), action, redirect }
  sessionStorage.setItem(STORAGE_KEY, JSON.stringify(request))

  const params = new URLSearchParams({
    client_id: clientId,
    redirect_uri: `${window.location.origin}/login/google`, // 구글 콘솔에 등록한 주소와 글자까지 같아야 한다
    response_type: 'id_token',
    scope: 'openid email profile',
    prompt: 'select_account',
    state: request.state,
    nonce: request.nonce,
    hl: locale.value,
  })
  window.location.assign(`${GOOGLE_LOGIN_URL}?${params}`)
}

// 돌아온 주소의 # 부분을 읽는다. 한 번 읽으면 저장해 둔 요청은 지운다.
// { action, redirect, credential, cancelled } — 우리가 보낸 요청의 답이 아니면 null이다.
// credential은 구글에서 취소했거나 다른 요청에 준 토큰이면 null이다.
export function readGoogleResult(hash) {
  const request = JSON.parse(sessionStorage.getItem(STORAGE_KEY))
  sessionStorage.removeItem(STORAGE_KEY)

  const params = new URLSearchParams(hash.slice(1))
  if (!request || params.get('state') !== request.state) return null

  const idToken = params.get('id_token')
  return {
    action: request.action,
    redirect: request.redirect,
    credential: idToken && nonceOf(idToken) === request.nonce ? idToken : null,
    cancelled: params.get('error') === 'access_denied',
  }
}

function randomText() {
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  return Array.from(bytes, (byte) => byte.toString(16).padStart(2, '0')).join('')
}

// JWT의 가운데 부분(내용)에서 nonce만 꺼낸다. 읽을 수 없으면 null
function nonceOf(idToken) {
  try {
    const payload = idToken.split('.')[1].replaceAll('-', '+').replaceAll('_', '/')
    return JSON.parse(atob(payload)).nonce ?? null
  } catch {
    return null
  }
}
