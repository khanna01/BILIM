<script setup>
import { watch } from 'vue'
import { RouterLink } from 'vue-router'
import { fetchItem } from '@/api/items'
import AsyncState from '@/components/common/AsyncState.vue'
import InfoList from '@/components/common/InfoList.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import ItemGallery from '@/components/item/ItemGallery.vue'
import ItemStatusText from '@/components/item/ItemStatusText.vue'
import ExampleDataNotice from '@/components/rental/ExampleDataNotice.vue'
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
watch(() => props.id, load, { immediate: true })

// 라우터는 바로 앞 주소를 history.state.back에 적어 둔다. 목록에서 왔다면 뒤로 가서 검색 조건을 살린다.
const cameFromList = /^\/items(\?|$)/.test(window.history.state?.back ?? '')
</script>

<template>
  <div class="stack">
    <button v-if="cameFromList" type="button" class="back" @click="$router.back()">
      {{ $t('common.backToList') }}
    </button>
    <RouterLink v-else class="back" :to="{ name: 'items' }">{{ $t('common.backToList') }}</RouterLink>
    <!-- 시각 오픈 물품(availableFrom)의 신청은 실제 서버에 연결돼 있다 -->
    <ExampleDataNotice v-if="item && !item.availableFrom" />

    <AsyncState :loading="loading" :error="error" @retry="load">
      <div v-if="item" class="overview" :class="{ timed: item.availableFrom }">
        <ItemGallery :key="item.id" :item="item" />
        <div class="summary">
          <h1>{{ item.name }}</h1>
          <p class="meta">{{ categoryLabel(item.categoryName) }} · {{ item.managementCode }}</p>
          <ItemStatusText class="status" :value="item.status" />
          <InfoList
            class="info"
            :items="[
              { label: $t('item.managementCode'), value: item.managementCode },
              { label: $t('item.category'), value: categoryLabel(item.categoryName) },
              { label: $t('itemDetail.maxDays'), value: $t('unit.days', 7) },
            ]"
          />
          <p class="description" :class="{ muted: !item.description }">
            {{ item.description || $t('itemDetail.noGuide') }}
          </p>
          <div class="rental">
            <RentalQueuePanel v-if="item.availableFrom" v-model:item="item" />
            <template v-else>
              <!-- 대여할 수 없는 회원에게 버튼을 누르기 전에 이유를 알린다. 최종 판단은 서버가 한다 -->
              <NoticeBox v-if="auth.user?.status === 'SUSPENDED'" tone="warning">
                {{ $t('myInfo.suspended') }}
              </NoticeBox>
              <NoticeBox v-if="auth.user?.overdue" tone="warning">{{ $t('myInfo.overdue') }}</NoticeBox>
              <RentalForm :item="item" />
            </template>
          </div>
          <p class="note">
            {{ item.availableFrom ? $t('itemDetail.queueNotice') : $t('itemDetail.notice') }}
          </p>
        </div>
      </div>
    </AsyncState>
  </div>
</template>

<style scoped>
.back {
  display: inline-flex;
  align-items: center;
  align-self: flex-start;
  gap: 6px;
  min-height: 40px;
  padding: 0;
  border: 0;
  background: none;
  font-size: 15px;
  text-decoration: underline;
  text-underline-offset: 3px;
  cursor: pointer;
}

.back::before {
  content: '←' / ''; /* 화면 낭독기는 화살표를 읽지 않는다 */
}

/* 사진과 정보를 상자 하나에 담는다. 이 안의 입력칸과 버튼은 넓은 화면에서도 둥글다 */
.overview {
  --radius: 12px;

  display: grid;
  grid-template-columns: 1fr 1fr;
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: 20px;
  background: var(--color-surface);
}

.summary {
  display: flex;
  flex-direction: column;
  min-width: 0;
  padding: 36px;
}

h1 {
  font-size: 24px;
}

.meta {
  display: none;
  margin-top: 4px;
  color: var(--color-muted);
  font-size: 14px;
}

.status {
  margin-top: 8px;
  font-size: 20px;
}

.info {
  gap: 0;
  margin-top: 16px;
  border-bottom: 1px solid var(--color-border);
  font-size: 15px;
}

.info > :deep(div) {
  grid-template-columns: 124px 1fr;
  padding: 9px 0;
  border-top: 1px solid var(--color-border);
}

.info :deep(dd) {
  font-weight: 600;
}

/* 관리자가 넣은 줄바꿈을 그대로 보여 준다 */
.description {
  margin-top: 18px;
  white-space: pre-line;
}

.rental {
  display: grid;
  gap: 14px;
  margin-top: auto;
  padding-top: 22px;
}

.rental :deep(.input) {
  min-height: 50px;
  border-radius: 8px;
}

.rental :deep(.button.block:not(.apply)) {
  min-height: 54px;
}

.note {
  margin-top: 14px;
  color: var(--color-muted);
  font-size: 13px;
}

@media (max-width: 720px) {
  .back {
    padding: 8px 18px;
    border-radius: 99px;
    background: var(--color-surface);
    box-shadow: inset 0 0 0 1px var(--color-panel-line);
    font-weight: 600;
    text-decoration: none;
  }

  .overview {
    grid-template-columns: minmax(0, 1fr);
    border-radius: var(--radius-lg);
  }

  .summary {
    padding: 18px 18px 22px;
  }

  /* 분류와 관리번호는 이름 아래 한 줄로 줄이고, 표에는 대여 기간만 남긴다 */
  .meta {
    display: block;
  }

  .info > :deep(div:not(:last-child)) {
    display: none;
  }

  .info {
    order: 1;
    border-bottom: 0;
  }

  .info > :deep(div) {
    grid-template-columns: 1fr auto;
    padding-top: 16px;
  }

  .rental {
    order: 2;
    margin-top: 0;
    padding-top: 12px;
  }

  .rental :deep(.input) {
    border-color: light-dark(transparent, var(--color-field));
    border-radius: var(--radius);
    background-color: var(--color-chip);
  }

  .note {
    order: 3;
  }

  /* 오픈 순간 스크롤하지 않고 누를 수 있게 신청 버튼을 사진보다 위에 둔다.
     물품 정보는 오른쪽 아래 챗봇 버튼이 신청 버튼을 가리지 않게 그 아래로 보낸다 */
  .timed .summary {
    order: -1;
  }

  .timed .rental {
    order: 0;
  }

  .timed .description {
    order: 1;
  }
}
</style>
