const DEFAULT_MESSAGE = '요청을 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.'
const NETWORK_MESSAGE = '서버에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요.'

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
    return {
      isApiError: true,
      status: 0,
      code: error?.isAxiosError ? 'NETWORK_ERROR' : 'UNKNOWN_ERROR',
      message: error?.isAxiosError ? NETWORK_MESSAGE : DEFAULT_MESSAGE,
    }
  }
  return {
    isApiError: true,
    status: response.status,
    code: response.data?.code ?? 'UNKNOWN_ERROR',
    message: response.data?.message ?? DEFAULT_MESSAGE,
  }
}
