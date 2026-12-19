export const MAX_PHOTOS = 5
export const PHOTO_ACCEPT = 'image/jpeg,image/png'
const MAX_BYTES = 5 * 1024 * 1024

// 서버에 보내기 전에 고른 파일을 확인한다. 문제가 있으면 안내 문구를, 없으면 빈 문자열을 준다.
// 파일 내용까지 확인하는 것은 서버가 한다.
export function checkPhotos(files, room) {
  if (files.length > room) {
    return `사진은 물품마다 ${MAX_PHOTOS}장까지입니다. ${room}장 더 고를 수 있습니다.`
  }
  const wrongType = files.find((file) => !PHOTO_ACCEPT.split(',').includes(file.type))
  if (wrongType) return `${wrongType.name}: JPG 또는 PNG 사진만 올릴 수 있습니다.`
  const tooLarge = files.find((file) => file.size > MAX_BYTES)
  if (tooLarge) return `${tooLarge.name}: 사진 한 장은 5MB까지 올릴 수 있습니다.`
  return ''
}
