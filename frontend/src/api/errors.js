import { locale, t, te } from '@/i18n'

// 서버는 한국어 문구만 보낸다. 한국어 화면은 그대로 쓰고, 다른 언어는 code로 src/locales/의 error 문구를 찾는다.
// 거기 없는 code는 서버 문구를, 서버 문구도 없으면 기본 문구를 보여 준다.
function messageOf(code, serverMessage) {
  if (locale.value === 'ko' && serverMessage) return serverMessage
  if (te(`error.${code}`)) return t(`error.${code}`)
  return serverMessage || t('error.UNKNOWN_ERROR')
}

// axios 오류를 화면에서 쓰기 쉬운 { status, code, message } 로 바꾼다.
// 화면은 message로 안내하고, 분기할 때는 code를 쓴다(C18).
export function toApiError(error) {
  if (error?.isApiError) {
    return error
  }
  const response = error?.response
  if (!response) {
    if (!error?.isAxiosError) {
      console.error(error) // 네트워크가 아닌 코드 오류를 숨기지 않는다
    }
    const code = error?.isAxiosError ? 'NETWORK_ERROR' : 'UNKNOWN_ERROR'
    return { isApiError: true, status: 0, code, message: messageOf(code) }
  }
  const code = response.data?.code ?? 'UNKNOWN_ERROR'
  return {
    isApiError: true,
    status: response.status,
    code,
    message: messageOf(code, response.data?.message),
  }
}
