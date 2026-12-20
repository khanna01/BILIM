import { computed, onMounted, onUnmounted, ref } from 'vue'
import { toApiError } from '@/api/errors'
import { fetchItem } from '@/api/items'
import { applyToQueue, fetchMyQueueEntry, isRentalReturned } from '@/api/rentalQueue'
import { parseUtc } from '@/utils/datetime'
import { serverNow } from '@/utils/serverClock'

const WAITING_DELAY = 500 // 결과를 기다리는 동안
const RETRY_DELAY = 2000 // 연결이 끊겼을 때
const IDLE_DELAY = 30000 // 신청 전. 관리자가 오픈 시각을 바꾸면 따라간다

// 시각 오픈 물품 하나의 신청 상태. item은 물품 상세의 ref이고, 다시 조회한 물품으로 바꿔 넣는다.
export function useRentalQueue(item) {
  const entry = ref(null) // 서버에 있는 내 가장 최근 접수. 빌렸다가 반납까지 끝났으면 null
  const loaded = ref(false) // 내 접수를 한 번이라도 확인했다
  const submitting = ref(false)
  const offline = ref(false)
  const rejectedCode = ref('') // 방금 누른 신청이 접수되지 않은 이유
  const gone = ref(false) // 보는 사이 분실·폐기되어 조회되지 않는다
  const secondsLeft = ref(0)
  const openedFor = ref('') // 오픈이 지난 것을 확인한 오픈 시각

  // 한 번 열린 버튼은 다시 끄지 않는다. 관리자가 오픈 시각을 바꿨을 때만 남은 시간으로 돌아간다.
  const isOpen = computed(() => openedFor.value === item.value.availableFrom)

  const phase = computed(() => {
    if (!loaded.value) return 'loading'
    if (entry.value?.status === 'WAITING') return 'waiting'
    if (entry.value?.status === 'SUCCEEDED') return 'success'
    if (item.value.status !== 'AVAILABLE' || gone.value) return 'closed'
    return isOpen.value ? 'ready' : 'before'
  })

  // 신청이 거절된 이유, 없으면 접수한 뒤 실패한 이유
  const failedCode = computed(
    () => rejectedCode.value || (entry.value?.status === 'FAILED' ? entry.value.resultCode : ''),
  )

  let timer = null
  let ticker = null
  let latestCall = 0 // 늦게 온 조회가 새 접수를 덮지 않도록 마지막 호출의 결과만 쓴다

  function tick() {
    if (!loaded.value) return
    const left = parseUtc(item.value.availableFrom) - serverNow()
    secondsLeft.value = Math.max(0, Math.ceil(left / 1000))
    if (left <= 0) openedFor.value = item.value.availableFrom
  }

  // 내 접수와 물품을 함께 읽는다. 물품을 나중에 읽어야 접수가 끝난 뒤의 상태를 알 수 있다.
  async function load(call) {
    const previousId = entry.value?.queueId
    let latest = null
    try {
      latest = await fetchMyQueueEntry(item.value.id)
      if (latest?.status !== 'WAITING') {
        const [updated, returned] = await Promise.all([
          fetchItem(item.value.id),
          latest?.status === 'SUCCEEDED' && isRentalReturned(latest.rentalId),
        ])
        if (call !== latestCall) return
        item.value = updated
        if (returned) latest = null
      }
      if (call !== latestCall) return
      entry.value = latest
      offline.value = false
      gone.value = false
      // 접수가 새로 생겼거나 반납이 끝났으면 앞서 거절된 이유는 지난 일이다.
      // 신청의 응답을 받지 못했는데 접수가 그대로면 서버에 닿지 않은 것이다.
      if (latest?.queueId !== previousId) rejectedCode.value = ''
      else if (rejectedCode.value === 'NO_RESPONSE') rejectedCode.value = 'NOT_RECEIVED'
    } catch (cause) {
      if (call !== latestCall) return
      const { status, code } = toApiError(cause)
      offline.value = isUncertain(status)
      if (offline.value) return // 지금 보이는 상태를 그대로 두고 다시 조회한다
      if (code === 'ITEM_NOT_FOUND') {
        gone.value = true
        entry.value = latest // 기다리는 사이 분실·폐기됐으면 대기 화면을 끝낸다
      } else {
        rejectedCode.value = code
      }
    } finally {
      if (call === latestCall) {
        if (!offline.value) loaded.value = true
        tick()
      }
    }
  }

  function schedule() {
    clearTimeout(timer)
    let delay = 0
    if (offline.value) delay = RETRY_DELAY
    else if (phase.value === 'waiting') delay = WAITING_DELAY
    else if (['before', 'ready'].includes(phase.value)) delay = IDLE_DELAY
    if (delay) timer = setTimeout(check, delay)
  }

  // 화면이 가려진 동안은 조회하지 않고, 다시 보이면 visibilitychange가 부른다.
  async function check() {
    if (submitting.value || document.hidden) return
    clearTimeout(timer)
    const call = ++latestCall
    await load(call)
    if (call === latestCall) schedule()
  }

  async function submit(rentalDays) {
    if (submitting.value) return
    clearTimeout(timer)
    const call = ++latestCall
    let tooEarly = false
    submitting.value = true
    rejectedCode.value = ''
    try {
      entry.value = await applyToQueue({ itemId: item.value.id, rentalDays })
      offline.value = false
    } catch (cause) {
      const { status, code } = toApiError(cause)
      rejectedCode.value = isUncertain(status) ? 'NO_RESPONSE' : code
      tooEarly = code === 'ITEM_NOT_OPEN_YET'
      // 이미 빌렸거나, 마감됐거나, 응답만 못 받았을 수 있으니 내 접수와 물품을 다시 확인한다.
      if (call === latestCall && !tooEarly) await load(call)
    } finally {
      submitting.value = false
    }
    if (call !== latestCall) return
    // 조금 일찍 눌렀으면 바로 다시 누를 수 있게 버튼부터 풀고, 바뀐 오픈 시각은 뒤에서 확인한다.
    if (tooEarly) check()
    else schedule()
  }

  onMounted(() => {
    check()
    ticker = setInterval(tick, 200)
    document.addEventListener('visibilitychange', check)
    window.addEventListener('online', check)
  })

  onUnmounted(() => {
    latestCall++ // 아직 오지 않은 응답을 버린다
    clearTimeout(timer)
    clearInterval(ticker)
    document.removeEventListener('visibilitychange', check)
    window.removeEventListener('online', check)
  })

  return { entry, phase, failedCode, secondsLeft, submitting, offline, submit }
}

// 응답이 없거나 서버 오류면 요청이 처리됐는지 알 수 없다.
function isUncertain(status) {
  return status === 0 || status >= 500
}
