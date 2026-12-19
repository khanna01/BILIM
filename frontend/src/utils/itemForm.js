// 물품 등록·수정 입력값. 분류의 빈 문자열은 미분류를 뜻하고 서버가 null로 저장한다.
export function toItemForm(item) {
  return {
    managementCode: item?.managementCode ?? '',
    name: item?.name ?? '',
    categoryName: item?.categoryName ?? '',
    status: item?.status ?? 'AVAILABLE',
    description: item?.description ?? '',
  }
}

// 입력값이 기준 값과 하나라도 다른지 확인한다.
export function isItemFormChanged(form, original) {
  return Object.keys(original).some((key) => form[key] !== original[key])
}

// 서버는 어느 칸이 틀렸는지 알려 주지 않으므로 같은 규칙을 화면에서 먼저 확인한다.
// 수정할 때는 관리번호를 바꿀 수 없지만 이미 올바른 값이라 그대로 통과한다.
export function validateItemForm(form) {
  const errors = {}
  if (!form.managementCode) {
    errors.managementCode = '관리번호를 입력해주세요.'
  } else if (!/^[!-~]+$/.test(form.managementCode)) {
    errors.managementCode = '관리번호에는 공백 없이 영문, 숫자, 특수문자만 사용할 수 있습니다.'
  }
  if (!form.name) {
    errors.name = '물품 이름을 입력해주세요.'
  }
  return errors
}
