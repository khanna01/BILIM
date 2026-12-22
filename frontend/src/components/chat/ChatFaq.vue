<script setup>
import SendIcon from './SendIcon.vue'
import { computed, nextTick, useTemplateRef } from 'vue'
import { t, tm } from '@/i18n'

// 챗봇 창의 처음 화면. 주제를 누르면 질문 목록이 나오고, 질문을 누르면 저장된 답이 그 자리에서 펼쳐진다.
// 답은 src/locales/faq/ 에 있다. 서버도 AI도 부르지 않으므로 질문 횟수를 쓰지 않는다.
const topic = defineModel('topic', { type: String, required: true }) // 고른 주제의 key. 비어 있으면 주제 목록
defineProps({
  asking: Boolean, // AI가 답하는 중이면 예시 질문을 누를 수 없다
})
const emit = defineEmits(['ask', 'navigate'])

const examples = computed(() => [t('chat.exampleDue'), t('chat.exampleRecommend')])
const topics = computed(() => tm('faq')) // { 주제: { title, items: { 질문: { q, a } } } }

const scroller = useTemplateRef('scroller')
const heading = useTemplateRef('heading')
const topicList = useTemplateRef('topicList')

// 누른 버튼이 사라지므로 새로 나온 내용으로 초점을 옮긴다.
async function openTopic(key) {
  topic.value = key
  await nextTick()
  scroller.value.scrollTop = 0
  heading.value.focus()
}

async function closeTopic() {
  const index = Object.keys(topics.value).indexOf(topic.value)
  topic.value = ''
  await nextTick()
  scroller.value.scrollTop = 0
  topicList.value.querySelectorAll('button')[index].focus()
}
</script>

<template>
  <div class="faq">
    <!-- 긴 목록을 내려도 주제 목록으로 돌아갈 수 있게 스크롤 밖에 둔다 -->
    <div v-if="topic" class="head">
      <button type="button" @click="closeTopic">← {{ $t('chat.toTopics') }}</button>
      <h3 ref="heading" tabindex="-1">{{ topics[topic].title }}</h3>
    </div>

    <div ref="scroller" class="body">
      <template v-if="topic">
        <p class="muted">{{ $t('chat.savedAnswer') }}</p>
        <details v-for="(item, key) in topics[topic].items" :key="key">
          <summary>{{ item.q }}</summary>
          <p>{{ item.a }}
            <RouterLink v-if="topic === 'find' || topic === 'rental'" :to="{ name: 'items' }" @click="emit('navigate')">
              {{ $t('page.items') }} ↗
            </RouterLink>
          </p>
        </details>
      </template>

      <template v-else>
        <p class="muted">{{ $t('chat.intro') }}</p>
        <h3>{{ $t('chat.faq') }}</h3>
        <ul ref="topicList" class="topics">
          <li v-for="(value, key) in topics" :key="key">
            <button type="button" @click="openTopic(key)">{{ value.title }}</button>
          </li>
        </ul>
        <h3>{{ $t('chat.askAi') }}</h3>
        <button
          v-for="example in examples"
          :key="example"
          type="button"
          class="example-btn"
          :disabled="asking"
          @click="emit('ask', example)"
        >
          {{ example }} <SendIcon />
        </button>
        <p class="muted">{{ $t('chat.memory') }}</p>
      </template>
    </div>
  </div>
</template>

<style scoped>
.faq {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 4px;
  min-height: 0;
  font-size: 14px;
}

.head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.body {
  display: grid;
  align-content: start;
  grid-template-columns: minmax(0, 1fr);
  overflow-wrap: anywhere;
  overflow-x: hidden;
  grid-auto-rows: max-content; /* 화면이 좁아도 두 줄짜리 버튼이 눌리지 않게 */
  gap: 10px;
  /* 초점 테두리가 잘리지 않도록 안쪽에 여백을 둔다. */
  padding: 6px;
  overflow-y: auto;
  overscroll-behavior: contain; /* 끝까지 내려도 뒤의 화면이 따라 움직이지 않게 */
}

h3 {
  font-size: 15px;
}

.topics {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

button {
  width: 100%;
  min-height: 44px;
  padding: 9px 13px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  text-align: left;
  cursor: pointer;
  transition:
    background-color var(--ease),
    border-color var(--ease),
    color var(--ease);
}

button:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.topics button {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  height: 100%;
  font-weight: 500;
}

.topics button::after {
  content: '›' / '';
  flex: none;
  color: var(--color-muted);
  font-size: 16px;
  line-height: 1;
  transition: color var(--ease);
}

.topics button:hover:not(:disabled) {
  background: var(--color-surface-soft);
  border-color: var(--color-field);
}

.topics button:hover:not(:disabled)::after {
  color: var(--color-text);
}

.example-btn {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  border-color: color-mix(in oklab, var(--color-primary) 24%, transparent);
  background: linear-gradient(110deg, var(--color-primary-soft), var(--color-surface-raised));
  color: var(--color-on-primary-soft);
}

.example-btn:hover:not(:disabled) {
  border-color: color-mix(in oklab, var(--color-primary) 42%, transparent);
  background: color-mix(in oklab, var(--color-primary-soft) 88%, var(--color-primary) 12%);
}



.head button {
  display: inline-flex;
  align-items: center;
  flex: none;
  gap: 4px;
  width: auto;
  min-height: 36px;
  padding: 6px 10px;
  border-color: transparent;
  background: transparent;
  color: var(--color-muted);
  font-weight: 600;
}

.head button:hover:not(:disabled) {
  background: var(--color-surface-soft);
  color: var(--color-text);
}

details {
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  transition:
    border-color var(--ease),
    background-color var(--ease);
}

details[open] {
  border-color: var(--color-primary);
}

summary {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  min-height: 44px;
  padding: 9px 13px;
  border-radius: calc(var(--radius) - 1px);
  list-style: none;
  text-align: left;
  cursor: pointer;
  transition:
    background-color var(--ease),
    color var(--ease);
}

summary::-webkit-details-marker {
  display: none;
}

summary::before {
  content: '';
  flex: none;
  width: 6px;
  height: 6px;
  border-right: 1.5px solid var(--color-muted);
  border-bottom: 1.5px solid var(--color-muted);
  rotate: -45deg;
  transition: border-color var(--ease);
}

@media (prefers-reduced-motion: no-preference) {
  summary::before {
    transition:
      rotate var(--ease),
      border-color var(--ease);
  }
}

summary:hover {
  background: var(--color-surface-soft);
}

details[open] summary {
  border-bottom: 1px solid var(--color-border);
  border-bottom-left-radius: 0;
  border-bottom-right-radius: 0;
  font-weight: 700;
}

details[open] summary::before {
  border-color: var(--color-primary);
  rotate: 45deg;
}

details p {
  padding: 10px 13px 12px;
  line-height: 1.6;
}

.topics li:last-child:nth-child(odd) { grid-column: 1 / -1; }
.body { padding-bottom: 24px; }
.example-btn svg { flex-shrink: 0; }
details a { display: block; margin-top: 8px; color: var(--color-primary); }
</style>
