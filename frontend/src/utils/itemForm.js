import { t } from '@/i18n'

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

// AI 초안에서 기억으로 채운 값에 붙는 표시. 서버의 ItemDraftService.NEEDS_CHECK와 같아야 한다.
const NEEDS_CHECK = '[확인]'

// 서버는 어느 칸이 틀렸는지 알려 주지 않으므로 같은 규칙을 화면에서 먼저 확인한다.
// 수정할 때는 관리번호를 바꿀 수 없지만 이미 올바른 값이라 그대로 통과한다.
export function validateItemForm(form) {
  const errors = {}
  if (!form.managementCode) {
    errors.managementCode = t('item.managementCodeRequired')
  } else if (!/^[!-~]+$/.test(form.managementCode)) {
    errors.managementCode = t('item.managementCodeCharacters')
  }
  if (!form.name) {
    errors.name = t('item.nameRequired')
  }
  // 확인하지 않은 사양이 회원에게 보이지 않게 막는다.
  if (form.description.includes(NEEDS_CHECK)) {
    errors.description = t('item.descriptionUnchecked')
  }
  return errors
}
