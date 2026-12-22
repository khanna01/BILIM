import { http } from './http'

// 서버가 AI의 답을 최대 45초(Claude 연결 5초 + 응답 20초, 실패하면 Gemini 5초 + 15초) 기다리므로
// 그보다 길게, nginx의 제한(60초)보다는 짧게 둔다.
const CHAT_TIMEOUT = 50000

// 질문 하나에 답 하나 → { answer, items: [{ id, name, categoryName }], itemsExcluded, remainingToday }
export async function askChat(message, signal, previous) {
  const { data } = await http.post('/chat', { message, ...previous }, { timeout: CHAT_TIMEOUT, signal })
  return data
}
