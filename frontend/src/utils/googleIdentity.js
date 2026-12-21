// 구글 로그인 스크립트(Google Identity Services). 버튼을 그릴 때 한 번만 불러온다.
// 구글이 직접 주는 주소에서만 써야 해서 npm 패키지로 넣지 않는다.
const SCRIPT_URL = 'https://accounts.google.com/gsi/client'

let loading = null

export function loadGoogleIdentity() {
  loading ??= new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.src = SCRIPT_URL
    script.async = true
    script.onload = () => (window.google?.accounts?.id ? resolve(window.google.accounts.id) : fail())
    script.onerror = fail
    function fail() {
      script.remove()
      loading = null // 다음에 다시 시도할 수 있게 한다
      reject(new Error('구글 스크립트를 불러오지 못함'))
    }
    document.head.append(script)
  })
  return loading
}
