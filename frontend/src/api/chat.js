import { http } from './http'

// 서버가 AI의 답을 최대 35초(연결 5초 + 응답 30초) 기다리므로 그보다 길게 둔다.
const CHAT_TIMEOUT = 40000

// 질문 하나에 답 하나 → { answer, items: [{ id, name, categoryName }], itemsExcluded, remainingToday }
export async function askChat(message, signal) {
  const { data } = await http.post('/chat', { message }, { timeout: CHAT_TIMEOUT, signal })
  return data
}
