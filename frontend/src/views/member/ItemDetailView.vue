<script setup>
import { locale } from '@/i18n'
import { watch, computed, ref } from 'vue'
import BackToListButton from '@/components/common/BackToListButton.vue'
import { findMyCurrentRental } from '@/api/rentals'
import { fetchItem } from '@/api/items'
import AsyncState from '@/components/common/AsyncState.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import ItemGallery from '@/components/item/ItemGallery.vue'
import ItemStatusText from '@/components/item/ItemStatusText.vue'
import RentalConfirmation from '@/components/rental/RentalConfirmation.vue'
import RentalForm from '@/components/rental/RentalForm.vue'
import RentalQueuePanel from '@/components/rental/RentalQueuePanel.vue'
import { useAsync } from '@/composables/useAsync'
import { categoryLabel } from '@/constants/categories'
import { useAuthStore } from '@/stores/auth'

const props = defineProps({
  id: { type: String, required: true }, // 주소의 /items/:id
})

const auth = useAuthStore()
const { data: item, loading, error, run } = useAsync(fetchItem)
const load = () => run(props.id)
const showOriginal = ref(false)
const display = computed(() => showOriginal.value && item.value?.original ? item.value.original : item.value)
watch([() => props.id, locale], () => {
  showOriginal.value = false
  load()
}, { immediate: true })

const current = useAsync(findMyCurrentRental)
watch(item, (value) => {
  if (value?.status === 'RENTED' && !value.availableFrom) current.run(value.id)
})

// 라우터는 바로 앞 주소를 history.state.back에 적어 둔다. 목록에서 왔다면 뒤로 가서 검색 조건을 살린다.
const cameFromList = /^\/items(\?|$)/.test(window.history.state?.back ?? '')
</script>

<template>
  <div class="stack detail">
    <div>
      <BackToListButton v-if="cameFromList" @click="$router.back()">{{ $t('page.items') }}</BackToListButton>
      <BackToListButton v-else :to="{ name: 'items' }">{{ $t('page.items') }}</BackToListButton>
    </div>

    <AsyncState :loading="loading" :error="error" @retry="load">
      <div v-if="item" class="overview" :class="{ timed: item.availableFrom, placeholder: !item.images?.length }">
        <ItemGallery :key="item.id" :item="item" />
        <div class="summary">
          <div class="heading">
            <h1>{{ display.name }}</h1>
            <ItemStatusText v-if="!item.availableFrom" :value="item.status" />
          </div>
          <p class="meta">
            <span>{{ categoryLabel(item.categoryName) }}</span>
            <span class="code">{{ item.managementCode }}</span>
          </p>
          <div v-if="item.original" class="translation">
            <!-- 두 문구를 같은 칸에 겹쳐 긴 쪽의 폭을 유지한다. 숨긴 문구는 읽지 않는다. -->
            <span v-if="!item.manual" class="switch-text" aria-live="polite">
              <span :aria-hidden="showOriginal">{{ $t('translation.READY') }}</span>
              <span :aria-hidden="!showOriginal">{{ $t('translation.base') }}</span>
            </span>
            <button class="switch-text" type="button" @click="showOriginal = !showOriginal">
              <span :aria-hidden="showOriginal">{{ $t('translation.original') }}</span>
              <span :aria-hidden="!showOriginal">{{ $t('translation.back') }}</span>
            </button>
          </div>
          <p v-if="display.description" class="description">{{ display.description }}</p>
          <p class="limit">{{ $t('itemDetail.maxDays') }} <b>{{ $t('unit.days', 7) }}</b></p>
          <div class="rental">
            <RentalQueuePanel v-if="item.availableFrom" :key="item.id" v-model:item="item" />
            <AsyncState
              v-else-if="item.status === 'RENTED'"
              :loading="current.loading.value"
              :error="current.error.value"
              @retry="load"
            >
              <RentalConfirmation
                v-if="current.data.value?.itemId === item.id"
                :rental-id="current.data.value.rentalId"
                :due-at="current.data.value.dueAt"
              />
              <RentalForm v-else :item="item" />
            </AsyncState>
            <template v-else>
              <!-- 대여할 수 없는 회원에게 버튼을 누르기 전에 이유를 알린다. 최종 판단은 서버가 한다 -->
              <NoticeBox v-if="auth.user?.status === 'SUSPENDED'" tone="warning">
                {{ $t('myInfo.suspended') }}
              </NoticeBox>
              <RentalForm :item="item" />
            </template>
          </div>
        </div>
      </div>
    </AsyncState>
  </div>
</template>

<style scoped>
h1, .description { overflow-wrap: anywhere; }
.translation { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; color: var(--color-muted); font-size: 14px; }
.switch-text { display: inline-grid; min-width: 0; text-align: start; }
.switch-text > span { grid-area: 1 / 1; }
.switch-text > [aria-hidden="true"] { visibility: hidden; }
.translation button { border: 0; background: transparent; cursor: pointer; color: var(--color-primary); font-weight: 600; padding-block: 10px; text-decoration: underline; }

.detail {
  container: detail / inline-size;
}

@media (min-width: 721px) {
  .overview.placeholder {
    grid-template-columns: minmax(0, 2fr) minmax(0, 3fr);
  }
}

.overview {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  overflow: clip;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-picture);
  box-shadow: var(--shadow-sm);
}

.summary {
  display: flex;
  flex-direction: column;
  min-width: 0;
  padding: clamp(20px, 2.4vw, 36px);
  background: var(--color-surface);
}

.heading {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 10px;
}

.meta {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin-top: 6px;
  color: var(--color-muted);
  font-size: 13px;
}

.meta > :first-child {
  flex: none;
  max-width: 40%;
  overflow-wrap: anywhere;
}

.code {
  border-inline-start: 1px solid var(--color-border);
  padding-inline-start: 8px;
  min-width: 0;
  overflow-wrap: anywhere;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.01em;
}

h1 {
  font-size: 24px;
}

.limit { display: flex; justify-content: space-between; margin-top: 16px; font-size: 14px; }

/* 관리자가 넣은 줄바꿈을 그대로 보여 준다 */
.description {
  margin-top: 18px;
  white-space: pre-line;
}

.rental {
  display: grid;
  gap: 14px;
  padding-top: 22px;
}

.rental :deep(.input) {
  min-height: 48px;
  border-radius: var(--radius);
}

.rental :deep(.button.block:not(.apply)) {
  min-height: 52px;
}

/* 긴 설명을 읽을 때 사진과 순번이 카드 아래로 밀리지 않게 한다. */
@container detail (width > 656px) {
  .overview .gallery {
    position: sticky;
    top: var(--header-height);
    max-height: max(320px, min(50cqw, 75svh));
  }
}

@container detail (656px < width <= 820px) {
  /* 44px 버튼 7개와 간격, 양옆 여백을 확보한다. */
  .overview {
    grid-template-columns: minmax(0, 1fr) minmax(378px, 1fr);
  }
  .summary { padding: 20px; }
}

@container detail (max-width: 656px) {
  .overview,
  .overview.placeholder {
    grid-template-columns: minmax(0, 1fr);
  }

  .overview .gallery {
    aspect-ratio: 4 / 3;
  }

  .overview.placeholder .gallery { height: 150px; aspect-ratio: auto; }
}
@media (max-width: 720px) {
  .detail { gap: 12px; }
  .summary { padding: 16px; }
  h1 { font-size: 22px; }
  .description, .limit { margin-top: 10px; }
  .rental { padding-top: 12px; }
  .timed .translation, .timed .description { order: 1; }
}
</style>
