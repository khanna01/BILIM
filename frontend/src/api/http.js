import axios from 'axios'
import { clearTokens, loadTokens, saveTokens } from './tokenStorage'

const options = { baseURL: '/api/v1', timeout: 10000 }

// 로그인·회원가입·토큰 갱신용. Authorization 헤더를 붙이지 않는다.
export const publicHttp = axios.create(options)

// 로그인이 필요한 모든 API용. 토큰 첨부와 만료 시 갱신을 알아서 한다.
export const http = axios.create(options)

// 이 코드가 오면 다시 로그인하는 수밖에 없다.
const SESSION_ENDED_CODES = ['INVALID_SESSION', 'INVALID_ACCESS_TOKEN', 'UNAUTHORIZED']

let handleSessionExpired = () => {}

export function onSessionExpired(handler) {
  handleSessionExpired = handler
}

http.interceptors.request.use((config) => {
  const tokens = loadTokens()
  if (tokens) {
    config.headers.Authorization = `Bearer ${tokens.accessToken}`
  } else {
    config.headers.delete('Authorization') // 재시도 요청에 남은 옛 토큰을 보내지 않는다
  }
  return config
})

http.interceptors.response.use(
  (response) => response,
  async (error) => {
    const { config, response } = error
    if (response?.status !== 401 || !config) {
      throw error
    }

    const code = response.data?.code
    const usedToken = String(config.headers.Authorization ?? '').replace('Bearer ', '')

    if (code === 'EXPIRED_ACCESS_TOKEN' && !config.alreadyRetried && loadTokens()) {
      await refreshOnce(usedToken)
      // 새 토큰은 요청 인터셉터가 붙인다. 재시도는 한 번만 한다.
      return http({ ...config, alreadyRetried: true })
    }
    if (SESSION_ENDED_CODES.includes(code)) {
      endSession(usedToken)
    }
    throw error
  },
)

// 여러 요청이 동시에 만료돼도 갱신은 한 번만 보내고, 나머지는 그 결과를 함께 기다린다.
let refreshing = null

function refreshOnce(expiredToken) {
  refreshing ??= refreshTokens(expiredToken).finally(() => {
    refreshing = null
  })
  return refreshing
}

async function refreshTokens(expiredToken) {
  const tokens = loadTokens()
  // 응답을 기다리는 사이 이미 새 토큰으로 바뀌었으면 그대로 쓴다.
  if (tokens.accessToken !== expiredToken) {
    return
  }
  try {
    const { data } = await publicHttp.post('/auth/refresh', { refreshToken: tokens.refreshToken })
    // 응답을 기다리는 사이 로그아웃했거나 다른 계정으로 로그인했다면 옛 토큰을 되살리지 않는다.
    if (loadTokens()?.refreshToken === tokens.refreshToken) {
      saveTokens({ ...data, email: tokens.email })
    }
  } catch (error) {
    // 401만 세션 종료로 본다. 서버 오류나 연결 실패로 로그인을 풀지 않는다.
    if (error.response?.status === 401) {
      // 다른 탭이 같은 토큰으로 먼저 갱신했을 수 있다. 저장할 틈을 준 뒤 새 토큰이 있으면 이어 간다.
      await new Promise((resolve) => setTimeout(resolve, 300))
      const latest = loadTokens()
      if (latest && latest.accessToken !== expiredToken) {
        return
      }
      endSession(expiredToken)
    }
    throw error
  }
}

// 실패한 요청이 쓴 토큰이 아직 저장된 토큰일 때만 지운다. 새로 로그인한 토큰을 지우지 않기 위해서다.
function endSession(usedToken) {
  const tokens = loadTokens()
  if (tokens && tokens.accessToken !== usedToken) {
    return
  }
  clearTokens()
  handleSessionExpired()
}
