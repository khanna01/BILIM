<script setup>
import { computed, nextTick, onBeforeUnmount, ref, useId, useTemplateRef } from 'vue'
import { RouterLink } from 'vue-router'
import { askChat } from '@/api/chat'
import { toApiError } from '@/api/errors'
import BaseButton from '@/components/common/BaseButton.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { categoryLabel } from '@/constants/categories'
import { t } from '@/i18n'

// 회원 화면 오른쪽 아래의 챗봇(사용법 안내, 물품 추천). MemberLayout에 있어 화면을 옮겨도 대화가 남는다.
// 대화는 이 화면에만 있고 새로고침하면 사라진다. 서버는 질문마다 따로 답한다.
const MAX_LENGTH = 300 // ChatRequest와 같은 길이
const RETRYABLE = ['AI_REQUEST_FAILED', 'CHAT_BUSY', 'NETWORK_ERROR', 'INTERNAL_SERVER_ERROR']

const examples = computed(() => [
  t('chat.examplePeriod'),
  t('chat.exampleReturn'),
  t('chat.exampleOverdue'),
  t('chat.exampleRecommend'),
])

const open = ref(false)
const question = ref('')
const messages = ref([]) // { mine: true, text } 또는 { mine: false, text, items, itemsExcluded }
const sending = ref(false)
const failure = ref(null) // { message, canRetry }
const remaining = ref(null) // 답을 받아야 알 수 있다

const button = useTemplateRef('button')
const panel = useTemplateRef('panel')
const input = useTemplateRef('input')
const log = useTemplateRef('log')
const titleId = useId()

const isNarrow = () => window.matchMedia('(max-width: 720px)').matches

// 로그아웃 등으로 화면이 사라지면 기다리던 요청을 끊는다.
const leaving = new AbortController()
onBeforeUnmount(() => leaving.abort())

async function openPanel() {
  open.value = true
  await scrollToEnd()
  // 좁은 화면에서는 휴대폰 글자판이 예시 질문을 가리지 않게 창에만 초점을 준다.
  const target = isNarrow() ? panel : input
  target.value.focus()
}

async function closePanel() {
  open.value = false
  await nextTick()
  button.value.focus()
}

// 좁은 화면은 창이 화면을 덮으므로 물품 상세로 갈 때 닫는다.
function onItemClick() {
  if (isNarrow()) open.value = false
}

async function scrollToEnd() {
  await nextTick()
  if (log.value) log.value.scrollTop = log.value.scrollHeight
}

function send(text) {
  const message = text.trim()
  if (!message || sending.value) return
  messages.value.push({ mine: true, text: message })
  question.value = ''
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
  const target = isNarrow() ? panel : input
  target.value.focus()
  scrollToEnd()
  try {
    const data = await askChat(message, leaving.signal)
    messages.value.push({ mine: false, text: data.answer, items: data.items, itemsExcluded: data.itemsExcluded })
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
    @click="openPanel"
  >
    <svg viewBox="0 0 24 24" width="26" height="26" aria-hidden="true">
      <path d="M4 5h16v11H10l-5 4v-4H4z" />
      <path d="M8 9h8M8 12.5h5" />
    </svg>
  </button>

  <!-- 화면을 막지 않는 창이라 물품 상세를 보면서 대화를 이어 갈 수 있다 -->
  <section
    v-else
    ref="panel"
    class="panel"
    role="dialog"
    tabindex="-1"
    :aria-labelledby="titleId"
    @keydown.esc="onEsc"
  >
    <header>
      <h2 :id="titleId">{{ $t('chat.title') }}</h2>
      <button type="button" class="close" :aria-label="$t('common.close')" @click="closePanel">✕</button>
    </header>

    <div ref="log" class="log" role="log" tabindex="0" :aria-labelledby="titleId">
      <p class="intro muted">{{ $t('chat.intro') }}</p>
      <ul v-if="messages.length === 0" class="examples">
        <li v-for="example in examples" :key="example">
          <button type="button" @click="send(example)">{{ example }}</button>
        </li>
      </ul>

      <!-- AI의 답도 v-html 없이 글자로만 출력한다 -->
      <div v-for="(message, index) in messages" :key="index" class="message" :class="{ mine: message.mine }">
        <p class="speaker muted">{{ message.mine ? $t('chat.me') : $t('chat.bot') }}</p>
        <p class="text">{{ message.text }}</p>
        <ul v-if="message.items?.length" class="items">
          <li v-for="item in message.items" :key="item.id">
            <RouterLink :to="{ name: 'item-detail', params: { id: item.id } }" @click="onItemClick">
              <b>{{ item.name }}</b>
              <span class="muted">{{ categoryLabel(item.categoryName) }} · {{ $t('itemList.detail') }}</span>
            </RouterLink>
          </li>
        </ul>
        <p v-if="message.itemsExcluded" class="excluded">{{ $t('chat.excluded') }}</p>
      </div>

      <p v-if="sending" class="waiting muted">
        <span class="spinner" aria-hidden="true"></span>{{ $t('chat.waiting') }}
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
        rows="2"
        :maxlength="MAX_LENGTH"
        :aria-label="$t('chat.question')"
        :placeholder="$t('chat.placeholder')"
        @keydown.enter="onEnter"
      ></textarea>
      <BaseButton type="submit" variant="primary" :disabled="sending || !question.trim()">
        {{ $t('chat.send') }}
      </BaseButton>
    </form>
    <p class="notice muted">
      {{ $t('chat.notice') }}
      <template v-if="remaining !== null">{{ $t('chat.remaining', remaining) }}</template>
    </p>
  </section>
</template>

<style scoped>
.toggle,
.panel {
  position: fixed;
  right: 20px;
  bottom: 20px;
  z-index: 20;
  box-shadow: 0 8px 24px rgb(0 0 0 / 16%);
}

.toggle {
  display: grid;
  place-items: center;
  width: 56px;
  height: 56px;
  border: 0;
  border-radius: 50%;
  background: var(--color-primary);
  color: var(--color-on-accent);
  cursor: pointer;
}

.toggle:hover {
  background: var(--color-primary-dark);
}

svg {
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.panel {
  display: flex;
  flex-direction: column;
  gap: 12px;
  width: 380px;
  height: min(600px, calc(100dvh - 40px));
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface-raised);
}

header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

h2 {
  font-size: 17px;
}

.close {
  width: 40px;
  height: 40px;
  margin: -8px -8px -8px 0;
  border: 0;
  background: none;
  font-size: 16px;
  cursor: pointer;
}

.log {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 14px;
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain; /* 끝까지 내려도 뒤의 화면이 따라 움직이지 않게 */
}

.intro,
.waiting {
  font-size: 14px;
}

.examples {
  display: grid;
  gap: 8px;
}

.examples button {
  width: 100%;
  min-height: 44px;
  padding: 9px 13px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  font-size: 14px;
  text-align: left;
  cursor: pointer;
}

.examples button:hover,
.items a:hover {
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
  margin-bottom: 2px;
  font-size: 12px;
}

.mine .speaker {
  text-align: right;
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
  display: block;
  padding: 9px 13px;
  border: 1px solid var(--color-mint-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  font-size: 14px;
}

.items span {
  display: block;
  font-size: 13px;
}

.excluded {
  margin-top: 8px;
  color: var(--color-warning);
  font-size: 13px;
}

.waiting {
  display: flex;
  align-items: center;
  gap: 8px;
}

.spinner {
  flex: none;
  width: 16px;
  height: 16px;
  border: 2px solid var(--color-primary-soft);
  border-top-color: var(--color-primary);
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.retry {
  margin-top: 10px;
}

form {
  display: flex;
  align-items: flex-end;
  gap: 8px;
}

textarea.input {
  min-height: 62px;
  max-height: 140px;
  resize: none;
}

.notice {
  font-size: 12px;
}

@media (max-width: 720px) {
  .toggle {
    right: 16px;
    bottom: 16px;
  }

  .panel {
    inset: 8px;
    width: auto;
    height: auto;
  }
}
</style>
