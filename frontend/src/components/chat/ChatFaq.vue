<script setup>
import { computed, nextTick, useTemplateRef } from 'vue'
import { t, tm } from '@/i18n'

// 챗봇 창의 처음 화면. 주제를 누르면 질문 목록이 나오고, 질문을 누르면 저장된 답이 그 자리에서 펼쳐진다.
// 답은 src/locales/faq/ 에 있다. 서버도 AI도 부르지 않으므로 질문 횟수를 쓰지 않는다.
const topic = defineModel('topic', { type: String, required: true }) // 고른 주제의 key. 비어 있으면 주제 목록
defineProps({
  asking: Boolean, // AI가 답하는 중이면 예시 질문을 누를 수 없다
})
const emit = defineEmits(['ask'])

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
          <p>{{ item.a }}</p>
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
          :disabled="asking"
          @click="emit('ask', example)"
        >
          {{ example }}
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
  grid-auto-rows: max-content; /* 화면이 좁아도 두 줄짜리 버튼이 눌리지 않게 */
  gap: 10px;
  /* 초점 테두리의 양옆이 잘리지 않게 그만큼 넓힌다 */
  margin: 0 -6px;
  padding: 6px;
  overflow-y: auto;
  overscroll-behavior: contain; /* 끝까지 내려도 뒤의 화면이 따라 움직이지 않게 */
}

h3 {
  font-size: 15px;
}

.topics {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}

button,
summary {
  width: 100%;
  min-height: 44px;
  padding: 9px 13px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  text-align: left;
  cursor: pointer;
}

button:hover:not(:disabled),
summary:hover {
  background: var(--color-surface-soft);
}

button:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.topics button {
  height: 100%;
}

.head button {
  flex: none;
  width: auto;
}

details[open] summary {
  border-color: var(--color-primary);
  font-weight: 700;
}

details p {
  padding: 10px 13px 6px;
}
</style>
