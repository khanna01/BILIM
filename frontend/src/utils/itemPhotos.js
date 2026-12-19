import { t } from '@/i18n'

export const MAX_PHOTOS = 5
export const PHOTO_ACCEPT = 'image/jpeg,image/png'
const MAX_BYTES = 5 * 1024 * 1024

// 서버에 보내기 전에 고른 파일을 확인한다. 문제가 있으면 안내 문구를, 없으면 빈 문자열을 준다.
// 파일 내용까지 확인하는 것은 서버가 한다.
export function checkPhotos(files, room) {
  if (files.length > room) {
    return t('photo.tooMany', { max: MAX_PHOTOS, room })
  }
  const wrongType = files.find((file) => !PHOTO_ACCEPT.split(',').includes(file.type))
  if (wrongType) return t('photo.wrongType', { name: wrongType.name })
  const tooLarge = files.find((file) => file.size > MAX_BYTES)
  if (tooLarge) return t('photo.tooLarge', { name: tooLarge.name })
  return ''
}
