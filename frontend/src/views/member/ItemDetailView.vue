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
import { useAsync } from '@/composables/useAsync'
import { UNCATEGORIZED } from '@/constants/categories'

const props = defineProps({
  id: { type: String, required: true }, // 주소의 /items/:id
})

const { data: item, loading, error, run } = useAsync(fetchItem)
const load = () => run(props.id)
watch(() => props.id, load, { immediate: true })

// 라우터는 바로 앞 주소를 history.state.back에 적어 둔다. 목록에서 왔다면 뒤로 가서 검색 조건을 살린다.
const cameFromList = /^\/items(\?|$)/.test(window.history.state?.back ?? '')
</script>

<template>
  <div class="stack">
    <PageHeader title="물품 상세" description="대여 전 물품 상태와 안내를 확인해 주세요.">
      <BaseButton v-if="cameFromList" @click="$router.back()">목록</BaseButton>
      <BaseButton v-else :to="{ name: 'items' }">목록</BaseButton>
    </PageHeader>
    <ExampleDataNotice />

    <AsyncState :loading="loading" :error="error" @retry="load">
      <div v-if="item" class="stack">
        <div class="overview">
          <ItemPicture :item="item" large />
          <div class="summary">
            <div><StatusBadge kind="item" :value="item.status" /></div>
            <h2>{{ item.name }}</h2>
            <InfoList
              :items="[
                { label: '관리번호', value: item.managementCode },
                { label: '분류', value: item.categoryName ?? UNCATEGORIZED },
                { label: '최대 대여 기간', value: '7일' },
              ]"
            />
            <RentalForm :item="item" />
          </div>
        </div>
        <section class="card">
          <h3>물품 안내</h3>
          <p class="description muted">{{ item.description || '등록된 안내가 없습니다.' }}</p>
        </section>
        <NoticeBox>
          반납 신청 후 관리자가 실물을 확인하면 반납이 완료됩니다. 대여 개수 제한은 없습니다.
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
}
</style>
