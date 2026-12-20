<script setup>
import { watch } from 'vue'
import { fetchItem } from '@/api/items'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import InfoList from '@/components/common/InfoList.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import ItemPicture from '@/components/item/ItemPicture.vue'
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
    <PageHeader :title="$t('page.itemDetail')" :description="$t('itemDetail.description')">
      <BaseButton v-if="cameFromList" @click="$router.back()">{{ $t('common.backToList') }}</BaseButton>
      <BaseButton v-else :to="{ name: 'items' }">{{ $t('common.backToList') }}</BaseButton>
    </PageHeader>
    <!-- 시각 오픈 물품(availableFrom)의 신청은 실제 서버에 연결돼 있다 -->
    <ExampleDataNotice v-if="item && !item.availableFrom" />

    <AsyncState :loading="loading" :error="error" @retry="load">
      <div v-if="item" class="stack">
        <div class="overview" :class="{ timed: item.availableFrom }">
          <ItemPicture :item="item" large />
          <div class="summary">
            <div><StatusBadge kind="item" :value="item.status" /></div>
            <h2>{{ item.name }}</h2>
            <InfoList
              :items="[
                { label: $t('item.managementCode'), value: item.managementCode },
                { label: $t('item.category'), value: categoryLabel(item.categoryName) },
                { label: $t('itemDetail.maxDays'), value: $t('unit.days', 7) },
              ]"
            />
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
        </div>
        <section class="card">
          <h3>{{ $t('itemDetail.guide') }}</h3>
          <p class="description muted">{{ item.description || $t('itemDetail.noGuide') }}</p>
        </section>
        <NoticeBox>
          {{ item.availableFrom ? $t('itemDetail.queueNotice') : $t('itemDetail.notice') }}
        </NoticeBox>
      </div>
    </AsyncState>
  </div>
</template>

<style scoped>
.overview {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 24px;
}

.summary {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

h2 {
  font-size: 23px;
}

h3 {
  margin-bottom: 6px;
  font-size: 15px;
}

/* 관리자가 넣은 줄바꿈을 그대로 보여 준다 */
.description {
  white-space: pre-line;
}

@media (max-width: 720px) {
  .overview {
    grid-template-columns: 1fr;
  }

  /* 오픈 순간 스크롤하지 않고 누를 수 있게 신청 버튼을 사진보다 위에 둔다 */
  .timed .summary {
    order: -1;
  }

  /* 작은 휴대폰에서 오른쪽 아래 챗봇 버튼이 신청 버튼을 가리지 않게 물품 정보를 그 아래로 보낸다 */
  .timed dl {
    order: 1;
  }
}
</style>
