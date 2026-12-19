import { nextTick } from 'vue'

// 입력 오류가 있으면 첫 번째 잘못된 칸으로 초점을 옮긴다.
// 화면 밖에 있던 칸이 보이게 되고, 스크린리더는 그 칸의 오류 문구를 읽는다.
export async function focusFirstInvalid(formElement) {
  await nextTick()
  formElement.querySelector('[aria-invalid="true"]')?.focus()
}
