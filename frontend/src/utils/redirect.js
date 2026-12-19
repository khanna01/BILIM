// 로그인 뒤 돌아갈 주소. 주소창의 값이므로 우리 사이트 안의 경로만 허용한다.
export function safeRedirect(path) {
  const isInternal = typeof path === 'string' && path.startsWith('/') && !path.startsWith('//')
  return isInternal ? path : null
}
