import { t } from '@/i18n'

export const MAX_PHOTOS = 5
export const PHOTO_ACCEPT = 'image/jpeg,image/png'
// 서버의 ItemImageProcessor, application.properties와 같은 값
const MAX_BYTES = 20 * 1024 * 1024
const MAX_TOTAL_BYTES = 90 * 1024 * 1024 // 한 요청에 모두 합쳐. Cloudflare가 100MB까지만 받는다

// 서버에 보내기 전에 고른 파일을 확인한다. 문제가 있으면 안내 문구를, 없으면 빈 문자열을 준다.
// 파일 내용까지 확인하는 것은 서버가 한다. chosen은 이미 골라 두어 함께 보낼 파일이다.
export function checkPhotos(files, room, chosen = []) {
  if (files.length > room) {
    return t('photo.tooMany', { max: MAX_PHOTOS, room })
  }
  const wrongType = files.find((file) => !PHOTO_ACCEPT.split(',').includes(file.type))
  if (wrongType) return t('photo.wrongType', { name: wrongType.name })
  const tooLarge = files.find((file) => file.size > MAX_BYTES)
  if (tooLarge) return t('photo.tooLarge', { name: tooLarge.name })
  const total = [...chosen, ...files].reduce((sum, file) => sum + file.size, 0)
  if (total > MAX_TOTAL_BYTES) return t('photo.totalTooLarge')
  return ''
}
