import { t } from '@/i18n'

// 새 비밀번호 규칙. 서버(SignupRequest, ChangePasswordRequest)와 같으며 회원가입과 비밀번호 변경이 함께 쓴다.
// 문제가 없으면 빈 문자열을 준다.
export function newPasswordError(password) {
  if (password.length < 8 || password.length > 20) {
    return t('auth.passwordLength')
  }
  if (!/^[!-~]*$/.test(password)) {
    return t('auth.passwordCharacters')
  }
  return ''
}
