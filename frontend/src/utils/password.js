// 새 비밀번호 규칙. 서버(SignupRequest, ChangePasswordRequest)와 같으며 회원가입과 비밀번호 변경이 함께 쓴다.
// 문제가 없으면 빈 문자열을 준다.
export function newPasswordError(password) {
  if (password.length < 8 || password.length > 20) {
    return '비밀번호는 8자 이상 20자 이하로 입력해주세요.'
  }
  if (!/^[!-~]*$/.test(password)) {
    return '비밀번호에는 영문, 숫자, 특수문자만 사용할 수 있습니다.'
  }
  return ''
}
