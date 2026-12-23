<script setup>
import SendIcon from './SendIcon.vue'
import { nextTick, onBeforeUnmount, ref, useId, useTemplateRef, watch } from 'vue'
import { RouterLink } from 'vue-router'
import AppLogo from '@/components/common/AppLogo.vue'
import ItemPicture from '@/components/item/ItemPicture.vue'
import ItemStatusText from '@/components/item/ItemStatusText.vue'
import { fetchMyRentals } from '@/api/rentals'
import { fetchItem } from '@/api/items'
import { askChat } from '@/api/chat'
import { toApiError } from '@/api/errors'
import ChatFaq from '@/components/chat/ChatFaq.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { categoryLabel } from '@/constants/categories'
import { locale, t } from '@/i18n'

// 회원 화면 오른쪽 아래의 챗봇(사용법 안내, 물품 추천). MemberLayout에 있어 화면을 옮겨도 대화가 남는다.
// 대화는 이 화면에만 있고 새로고침하면 사라진다. 최근 성공한 질문 최대 5개와 카드 순서만 후속 질문에 첨부한다.
const MAX_LENGTH = 300 // ChatRequest와 같은 길이
const RETRYABLE = [
  'AI_REQUEST_FAILED',
  'CHAT_BUSY',
  'NETWORK_ERROR',
  'INTERNAL_SERVER_ERROR',
  'UNKNOWN_ERROR', // 서버가 다시 켜지는 동안의 502처럼 code가 없는 오류
]

const open = defineModel('open', { type: Boolean, default: false })
const showFaq = ref(true) // 창 안의 두 화면: 자주 묻는 질문(처음 화면)과 대화
const faqTopic = ref('') // 창을 닫았다 열어도 보던 주제가 나온다
const question = ref('')
const messages = ref([]) // { mine: true, text } 또는 { mine: false, text, items, itemsExcluded }
const sending = ref(false)
const recent = []

function chatContext() {
  const previous = recent.at(-1)
  const context = { locale: locale.value }
  if (previous) {
    context.previousQuestion = previous.question
    context.previousItemIds = previous.itemIds
    if (recent.length > 1) context.history = recent.slice(0, -1)
  }
  return context
}

const failure = ref(null) // { message, canRetry }
const remaining = ref(null) // 답을 받아야 알 수 있다

const waitingIndex = ref(0)
watch(sending, (active, _, onCleanup) => {
  if (!active) return
  waitingIndex.value = 0
  const timers = [5000, 12000].map((delay, index) =>
    setTimeout(() => { waitingIndex.value = index + 1 }, delay),
  )
  onCleanup(() => timers.forEach(clearTimeout))
})

const button = useTemplateRef('button')
const panel = useTemplateRef('panel')
const input = useTemplateRef('input')
const log = useTemplateRef('log')
const titleId = useId()
const heading = useTemplateRef('heading')

const mobile = window.matchMedia('(max-width: 720px)')
const narrow = ref(mobile.matches)
const expanded = ref(false)

async function toggleSize() {
  const list = log.value
  const atEnd = list && list.scrollHeight - list.scrollTop <= list.clientHeight + 2
  expanded.value = !expanded.value
  await nextTick()
  resizeInput()
  if (atEnd) await scrollToEnd()
}

function syncWidth() {
  narrow.value = mobile.matches
}
mobile.addEventListener('change', syncWidth)

// 로그아웃 등으로 화면이 사라지면 기다리던 요청을 끊는다.
const leaving = new AbortController()
onBeforeUnmount(() => {
  leaving.abort()
  mobile.removeEventListener('change', syncWidth)
})

// 창을 열거나 기기를 돌려 창 종류가 바뀌면 모바일에서만 배경 조작과 초점 이동을 막는다.
watch(panel, async (element, _, onCleanup) => {
  if (!element) return
  if (narrow.value) {
    element.showModal()
    // 글자판이 올라와도 입력란과 닫기 버튼을 보이는 영역 안에 둔다.
    const viewport = window.visualViewport
    if (viewport) {
      const fit = () => {
        element.style.top = viewport.offsetTop + 'px'
        element.style.height = viewport.height + 'px'
      }
      fit()
      viewport.addEventListener('resize', fit)
      viewport.addEventListener('scroll', fit)
      onCleanup(() => {
        viewport.removeEventListener('resize', fit)
        viewport.removeEventListener('scroll', fit)
      })
    }
  }
  await scrollToEnd()
  if (panel.value !== element) return
  resizeInput()
  // 좁은 화면에서는 휴대폰 글자판이 예시 질문을 가리지 않게 제목에 초점을 준다.
  const target = narrow.value ? heading : input
  target.value?.focus({ preventScroll: true })
}, { flush: 'post' })

async function closePanel() {
  open.value = false
  expanded.value = false
  await nextTick()
  button.value?.focus({ preventScroll: true })
}

// 좁은 화면은 창이 화면을 덮으므로 물품 상세로 갈 때 닫는다.
function onItemClick() {
  if (narrow.value) open.value = false
}

function toggleView() {
  showFaq.value = !showFaq.value
  scrollToEnd()
}

async function scrollToEnd() {
  await nextTick()
  if (log.value) log.value.scrollTop = log.value.scrollHeight
}

function resizeInput() {
  const field = input.value
  if (!field) return
  field.style.height = 'auto'
  field.style.height = field.scrollHeight + 2 + 'px'
}

// 응답은 HTML로 해석하지 않고 서버가 돌려준 물품명만 강조한다.
function answerParts(answer, items) {
  const names = [...new Set(items.map(item => item.name).filter(Boolean))].sort((a, b) => b.length - a.length)
  const parts = []
  let rest = answer
  while (rest) {
    let at = -1
    let match = ''
    for (const name of names) {
      const index = rest.indexOf(name)
      if (index >= 0 && (at < 0 || index < at)) {
        at = index
        match = name
      }
    }
    if (at < 0) {
      parts.push({ text: rest })
      break
    }
    if (at) parts.push({ text: rest.slice(0, at) })
    // 다음 물품 설명이 새 문장으로 시작할 때만 문단을 구분한다.
    if (parts.some(part => part.bold) && /[.!?。！？] +$/.test(parts.at(-1).text)) {
      parts.push({ text: '\n\n' })
    }
    parts.push({ text: match, bold: true })
    rest = rest.slice(at + match.length)
  }
  return parts
}

async function loadCard(item, reply, turn) {
  try {
    const detail = await fetchItem(item.id)
    item.images = detail.images
    item.status = detail.status
    if (detail.status === 'AVAILABLE' && !detail.availableFrom) return
  } catch (cause) {
    // 일시적인 조회 실패 때는 물품 상세로 이동할 수 있도록 둔다.
    if (![403, 404, 410].includes(cause.response?.status)) return
  }
  // 서버 검증 직후 상세 조회 시점에 다시 재고가 바뀐 경우도 같은 방식으로 처리한다.
  reply.items = reply.items.filter(other => other.id !== item.id)
  turn.itemIds = reply.items.map(other => other.id)
  reply.parts = answerParts(reply.items.length
    ? t('chat.stillAvailable', { names: reply.items.map(other => other.name).join(', ') })
    : t('chat.excluded'), reply.items)
  reply.itemsExcluded = true
}

// "장우산은 대여 중" 같은 공개 재고 안내만으로 내 대여를 조회하지 않는다.
function needsRentalLink(question, answer) {
  const personal = /반납|내 대여|빌린|빌렸|빌리고|연체|기한|due|return|my (rentals|loans)|borrowed|返却|借りて|归还|借用中|到期/i
  return personal.test(question) || /내 대여|반납 신청|반납 기한|연체|my loans|自分の貸出|我的借用/i.test(answer)
}

// AI가 생성한 주소 대신 로그인한 회원의 조회 결과만 링크로 만든다.
async function loadRentalLinks(reply, text) {
  try {
    const { items } = await fetchMyRentals({ progress: 'UNRETURNED', size: 50 })
    if (leaving.signal.aborted) return
    // 답변이 실제로 다룬 이름만 연결한다. 동명이거나 대상을 못 찾으면 목록 링크만 남긴다.
    const names = items.map(item => item.itemName)
    reply.rentals = items.filter(({ itemName }) =>
      itemName && text.includes(itemName) && names.indexOf(itemName) === names.lastIndexOf(itemName)
    ).slice(0, 3)
    if (messages.value.at(-1) === reply) scrollToEnd()
  } catch {
    // 조회 실패 시에도 내 대여 목록으로 이동할 수 있다.
  }
}

function send(text) {
  const message = text.trim()
  if (!message || sending.value) return
  messages.value.push({ mine: true, text: message })
  question.value = ''
  nextTick(resizeInput)
  showFaq.value = false
  ask(message)
}

// 마지막 질문을 다시 보낸다. 질문은 이미 대화에 있으므로 더하지 않는다.
function retry() {
  ask(messages.value.at(-1).text)
}

async function ask(message) {
  failure.value = null
  sending.value = true
  // 방금 누른 예시 질문이나 다시 시도 버튼은 사라지므로 초점을 옮겨 둔다.
  const target = narrow.value ? heading : input
  target.value?.focus({ preventScroll: true })
  scrollToEnd()
  try {
    const data = await askChat(message, leaving.signal, chatContext())
    const items = data.items ?? []
    const turn = { question: message, itemIds: items.map(item => item.id) }
    recent.push(turn)
    if (recent.length > 5) recent.shift()
    messages.value.push({
      mine: false, parts: answerParts(data.answer, items),
      items, itemsExcluded: data.itemsExcluded,
      rentalLink: needsRentalLink(message, data.answer),
    })
    const reply = messages.value.at(-1)
    reply.items.forEach(item => loadCard(item, reply, turn))
    if (reply.rentalLink) loadRentalLinks(reply, data.answer)
    remaining.value = data.remainingToday
  } catch (error) {
    if (leaving.signal.aborted) return
    const { code, message: text } = toApiError(error)
    failure.value = { message: messageOf(code) ?? text, canRetry: RETRYABLE.includes(code) }
    remaining.value = null // 실패해도 횟수를 썼을 수 있어, 다음 답에서 다시 받을 때까지 숨긴다
  } finally {
    sending.value = false
    scrollToEnd()
  }
}

// AI 오류의 공통 문구는 물품 등록 화면용(「직접 입력해 주세요」)이라 챗봇에 맞게 바꾼다.
function messageOf(code) {
  if (code === 'AI_NOT_CONFIGURED') return t('chat.unavailable')
  if (code === 'AI_REQUEST_FAILED') return t('chat.failed')
}

// 한글·일본어·중국어를 조합하는 중의 Esc는 조합을 취소하는 키라 창을 닫지 않는다.
function onEsc(event) {
  if (!event.isComposing) closePanel()
}

// Enter로 보내고 Shift+Enter로 줄을 바꾼다. 한글을 조합하는 중의 Enter는 글자를 확정하는 키라 보내지 않는다.
function onEnter(event) {
  if (event.isComposing || event.shiftKey) return
  event.preventDefault()
  send(question.value)
}
</script>

<template>
  <button
    v-if="!open"
    ref="button"
    type="button"
    class="toggle"
    :aria-label="$t('chat.open')"
    :title="$t('chat.open')"
    aria-haspopup="dialog"
    @click="open = true"
  >
    <svg viewBox="0 0 24 24" width="26" height="26" aria-hidden="true">
      <path d="M4 5h16v11H10l-5 4v-4H4z" />
      <path d="M8 9h8M8 12.5h5" />
    </svg>
  </button>

  <!-- 넓은 화면에서는 물품 상세를 보면서 대화를 이어 갈 수 있다. -->
  <component
    :is="narrow ? 'dialog' : 'section'"
    v-else
    ref="panel"
    class="panel chat-panel"
    :class="{ expanded: expanded && !narrow }"
    :role="narrow ? undefined : 'dialog'"
    :aria-labelledby="titleId"
    @keydown.esc="onEsc"
    @cancel.prevent="closePanel"
  >
    <header>
      <h2 ref="heading" :id="titleId" tabindex="-1">{{ $t('chat.bot') }}</h2>
      <BaseButton v-if="messages.length" size="sm" @click="toggleView">
        {{ showFaq ? $t('chat.toChat') : $t('chat.faq') }}
      </BaseButton>
      <button
        v-if="!narrow"
        type="button"
        class="resize"
        :aria-label="expanded ? $t('chat.restore') : $t('chat.expand')"
        :title="expanded ? $t('chat.restore') : $t('chat.expand')"
        @click="toggleSize"
      >
        <svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true">
          <path v-if="expanded" d="M20 10h-6V4m0 6 7-7M4 14h6v6m0-6-7 7" />
          <path v-else d="M14 4h6v6m0-6-7 7M4 14v6h6m-6 0 7-7" />
        </svg>
      </button>
      <button type="button" class="close" :aria-label="$t('common.close')" @click="closePanel">✕</button>
    </header>

    <ChatFaq v-if="showFaq" v-model:topic="faqTopic" :asking="sending" @ask="send" @navigate="onItemClick" />

    <div v-else ref="log" class="log" role="log" tabindex="0" :aria-labelledby="titleId">
      <!-- AI의 답도 v-html 없이 글자로만 출력한다 -->
      <div v-for="(message, index) in messages" :key="index" class="message" :class="{ mine: message.mine }">
        <AppLogo v-if="!message.mine" class="speaker" />
        <p v-if="message.mine" class="text">{{ message.text }}</p>
        <p v-else class="text" :class="{ excluded: message.itemsExcluded }"><template v-for="(part, i) in message.parts" :key="i"><strong v-if="part.bold">{{ part.text }}</strong><template v-else>{{ part.text }}</template></template></p>
        <ul v-if="message.items?.length" class="items">
          <li v-for="item in message.items" :key="item.id">
            <RouterLink :to="{ name: 'item-detail', params: { id: item.id } }" @click="onItemClick">
              <ItemPicture class="thumb" :item="item" :url="item.images?.[0]?.url" alt="" />
              <div>
                <b>{{ item.name }}</b>
                <span class="muted">{{ categoryLabel(item.categoryName) }}</span>
                <ItemStatusText v-if="item.status" :value="item.status" />
              </div>
              <b aria-hidden="true">›</b>
            </RouterLink>
          </li>
        </ul>
        <div v-for="rental in message.rentals" :key="rental.rentalId">
          <RouterLink class="jump" :to="{ name: 'rental-detail', params: { id: rental.rentalId } }" @click="onItemClick">
            {{ $t('rental.detailOf', { name: rental.itemName }) }} ↗
          </RouterLink>
          <RouterLink v-if="rental.itemId" class="jump" :to="{ name: 'item-detail', params: { id: rental.itemId } }" @click="onItemClick">
            {{ $t('itemList.detailOf', { name: rental.itemName }) }} ↗
          </RouterLink>
        </div>
        <RouterLink v-if="message.rentalLink" class="jump" :to="{ name: 'rentals' }" @click="onItemClick">
          {{ $t('ui.rentals') }} ↗
        </RouterLink>
      </div>

      <p v-if="sending" class="waiting muted">
        <span class="dots" aria-hidden="true"><i></i><i></i><i></i></span>
        <span class="ai-wait" aria-live="off">{{ $tm('chat.waiting')[waitingIndex] }}</span>
      </p>
      <NoticeBox v-if="failure" tone="danger">
        <p>{{ failure.message }}</p>
        <BaseButton v-if="failure.canRetry" class="retry" size="sm" @click="retry">
          {{ $t('common.retry') }}
        </BaseButton>
      </NoticeBox>
    </div>

    <form @submit.prevent="send(question)">
      <textarea
        ref="input"
        v-model="question"
        class="input"
        rows="1"
        @input="resizeInput"
        :maxlength="MAX_LENGTH"
        :aria-label="$t('chat.question')"
        :placeholder="$t('chat.placeholder')"
        @keydown.enter="onEnter"
      ></textarea>
      <BaseButton class="send" type="submit" :aria-label="$t('chat.send')" variant="primary" :disabled="sending || !question.trim()">
        <SendIcon />
      </BaseButton>
    </form>
    <div class="notice muted">
      <details>
        <summary>{{ $t('chat.noticeSummary') }} <span>{{ $t('chat.more') }}</span></summary>
        <p>{{ $t('chat.notice') }}</p>
      </details>
      <strong v-if="remaining !== null" class="remaining">{{ $t('chat.remaining', remaining) }}</strong>
    </div>
  </component>
</template>

<style scoped>
.toggle,
.panel {
  position: fixed;
  right: 20px;
  bottom: 20px;
  z-index: 20;
  box-shadow: var(--shadow-md);
}

.toggle {
  display: grid;
  place-items: center;
  width: 56px;
  height: 56px;
  border: 2px solid var(--color-surface);
  border-radius: 50%;
  background: var(--ai-gradient);
  color: var(--color-on-accent);
  cursor: pointer;
  transition: background-color var(--ease);
}

.toggle:hover {
  filter: brightness(1.08);
}

svg {
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.panel {
  --color-chip: var(--color-raised-soft);

  display: flex;
  flex-direction: column;
  gap: 12px;
  width: 380px;
  height: min(680px, calc(100dvh - 40px));
  padding: 16px;
  border: 1px solid var(--color-raised-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface-raised);
}

.panel.expanded {
  width: min(520px, 100vw - 40px);
  height: min(800px, 100dvh - 40px);
}

.send.button:disabled {
  opacity: 1;
  color: var(--color-muted);
  background: var(--color-raised-soft);
  border-color: var(--color-border);
}

header {
  display: flex;
  align-items: center;
  gap: 8px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--color-border);
}

h2 {
  border-radius: 4px;
  outline-offset: 3px;
  margin-right: auto;
  font-size: 17px;
}

.resize,
.close {
  display: grid;
  place-items: center;
  flex: none;
  width: 36px;
  height: 36px;
  margin: -6px 0;
  border: 0;
  border-radius: var(--radius);
  background: transparent;
  color: var(--color-muted);
  font-size: 16px;
  line-height: 1;
  cursor: pointer;
  transition:
    background-color var(--ease),
    color var(--ease);
}

.resize:hover,
.close:hover {
  background: var(--color-raised-soft);
  color: var(--color-text);
}

.log {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 14px;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  overflow-wrap: anywhere;
  overscroll-behavior: contain; /* 끝까지 내려도 뒤의 화면이 따라 움직이지 않게 */
}

.items a:hover {
  border-color: var(--color-field);
  background: var(--color-surface-soft);
}

.message {
  align-self: flex-start;
  max-width: 88%;
}

.message.mine {
  align-self: flex-end;
}

.speaker {
  width: 50px;
  height: auto;
  margin-bottom: 2px;
}

.text {
  padding: 9px 13px;
  border-radius: var(--radius-lg);
  background: var(--color-chip);
  font-size: 14px;
  white-space: pre-line;
}

.mine .text {
  background: var(--color-primary-soft);
  color: var(--color-on-primary-soft);
}

.items {
  display: grid;
  gap: 8px;
  margin-top: 8px;
}

.items a {
  display: grid;
  grid-template-columns: 48px minmax(0, 1fr) auto;
  align-items: center;
  gap: 8px;
  padding: 9px 13px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  font-size: 14px;
  transition:
    background-color var(--ease),
    border-color var(--ease);
}

.items span {
  display: block;
  font-size: 13px;
}

.text.excluded {
  color: var(--color-warning);
}

.waiting {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
}

.thumb :deep(svg) { width: 70%; height: auto; }
.thumb { height: 48px; border-radius: 8px; overflow: hidden; }
.jump, .remaining { display: block; color: var(--color-primary); margin-top: 6px; }
.text strong { font-weight: 700; }

.dots {
  display: inline-flex;
  flex: none;
  gap: 4px;
}

.dots i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--color-primary);
}

@media (prefers-reduced-motion: no-preference) {
  .dots i {
    animation: chat-bounce 1.2s ease-in-out infinite;
  }

  .dots i:nth-child(2) { animation-delay: 0.15s; }
  .dots i:nth-child(3) { animation-delay: 0.3s; }
}

@keyframes chat-bounce {
  0%, 40%, 100% { transform: translateY(0); }
  20% { transform: translateY(-4px); }
}

.retry {
  margin-top: 10px;
}

form {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid var(--color-border);
}

textarea.input {
  min-width: 0;
  min-height: 44px;
  max-height: 140px;
  resize: none;
}

.notice {
  font-size: 12px;
  max-height: 30%;
  overflow: auto;
}

summary {
  cursor: pointer;
  padding-block: 3px;
}

summary span {
  margin-inline-start: 4px;
  color: var(--color-primary);
  text-decoration: underline;
}

@media (max-height: 660px) {
  .panel { gap: 6px; }
}

@media (max-width: 720px) {
  .toggle {
    right: 14px;
    bottom: 14px;
    width: 48px;
    height: 48px;
  }

  .panel {
    inset: 0;
    width: 100%;
    height: 100dvh;
    max-width: none;
    max-height: none;
    margin: 0;
    padding: max(12px, env(safe-area-inset-top)) max(16px, env(safe-area-inset-right))
             max(12px, env(safe-area-inset-bottom)) max(16px, env(safe-area-inset-left));
    border: 0;
    border-radius: 0;
    overflow-wrap: anywhere;
    color: inherit;
  }

  .close { width: 44px; height: 44px; }
  textarea.input { font-size: 16px; }
}
</style>
