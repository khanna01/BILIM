import { t } from '@/i18n'

// 초과 시간(분) → '2일 3시간', '45분'. 큰 단위 두 개까지만 보여 준다.
export function formatMinutes(minutes) {
  if (minutes < 1) return t('unit.underMinute')
  const days = Math.floor(minutes / 1440)
  const hours = Math.floor((minutes % 1440) / 60)
  const rest = minutes % 60
  const parts = days
    ? [t('unit.days', days), hours && t('unit.hours', hours)]
    : [hours && t('unit.hours', hours), rest && t('unit.minutes', rest)]
  return parts.filter(Boolean).join(' ')
}
