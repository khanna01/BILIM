import { t } from '@/i18n'

// 화면 설계서 S03의 분류. 왼쪽이 서버에 저장하는 값이고, 오른쪽은 화면에 보일 이름의 key다.
// 언어를 바꿔도 저장하고 검색하는 값은 한국어 그대로다.
const CATEGORY_KEYS = {
  카메라: 'camera',
  노트북: 'laptop',
  '촬영 장비': 'filming',
  음향: 'audio',
  기타: 'etc',
}
export const CATEGORIES = Object.keys(CATEGORY_KEYS)

export const UNCATEGORIZED = '미분류'

// 분류 값 → 화면에 보일 이름. 값이 없으면 미분류이고, 목록에 없는 분류는 저장된 이름 그대로 보여 준다.
export function categoryLabel(name) {
  if (!name) return t('category.none')
  return CATEGORY_KEYS[name] ? t(`category.${CATEGORY_KEYS[name]}`) : name
}
