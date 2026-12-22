<script setup>
// 열 정의와 데이터를 받아 표를 그린다. 칸 모양을 바꾸려면 #cell-열이름 슬롯을 쓴다.
//   <BaseTable :columns="[{ key: 'name', label: '물품' }]" :rows="items">
//     <template #cell-name="{ row }"><b>{{ row.name }}</b></template>
//   </BaseTable>
// 좁은 화면에서 display를 바꾸면 스크린리더가 표로 읽지 못해 role을 직접 적는다.
defineProps({
  columns: { type: Array, required: true }, // [{ key, label, width? }]
  rows: { type: Array, required: true },
  rowKey: { type: String, default: 'id' },
})
</script>

<template>
  <div class="table-wrap">
    <table class="table" role="table">
      <thead role="rowgroup">
        <tr role="row">
          <th
            v-for="column in columns"
            :key="column.key"
            scope="col"
            role="columnheader"
            :style="{ width: column.width }"
          >
            {{ column.label }}
          </th>
        </tr>
      </thead>
      <tbody role="rowgroup">
        <tr v-for="row in rows" :key="row[rowKey]" role="row">
          <td
            v-for="column in columns"
            :key="column.key"
            :class="{ action: column.key === 'action', status: column.key === 'status' }"
            :data-label="column.label"
            role="cell"
          >
            <div>
              <slot :name="`cell-${column.key}`" :row="row">{{ row[column.key] ?? '-' }}</slot>
            </div>
          </td>
        </tr>
      </tbody>
    </table>
  </div>
</template>

<style scoped>
.table-wrap {
  overflow-x: auto;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
}

.table {
  width: 100%;
  border-collapse: collapse;
}

th {
  padding: 12px 14px;
  border-bottom: 1px solid var(--color-border);
  background: var(--color-table-head);
  color: var(--color-muted);
  font-size: 13px;
  font-weight: 600;
  letter-spacing: -0.01em;
  text-align: left;
  white-space: nowrap;
}

td {
  padding: 14px;
  border-bottom: 1px solid var(--color-border);
  font-size: 14px;
  font-variant-numeric: tabular-nums;
}

tbody tr {
  transition: background-color var(--ease);
}

tbody tr:hover {
  background: var(--color-surface-soft);
}

tbody tr:last-child td {
  border-bottom: 0;
}

/* 관리자 메뉴와 여백이 280px을 차지해 표가 640px 이하가 되면 행을 카드로 바꾼다. */
@media (max-width: 920px) {
  .table-wrap {
    overflow-x: visible;
    border: 0;
    border-radius: 0;
    background: transparent;
  }

  .table,
  tbody,
  tr,
  td {
    display: block;
  }

  thead {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip-path: inset(50%);
  }

  tr {
    margin-bottom: 12px;
    padding: 8px 16px;
    border: 1px solid var(--color-border);
    border-radius: var(--radius-lg);
    background: var(--color-surface);
    box-shadow: var(--shadow-sm);
  }

  tr:last-child {
    margin-bottom: 0;
  }

  tbody tr:hover {
    background: var(--color-surface);
  }

  td {
    display: flex;
    align-items: baseline;
    gap: 12px;
    padding: 7px 0;
    border: 0;
  }

  td::before {
    content: attr(data-label);
    flex: 0 0 88px;
    color: var(--color-muted);
    font-size: 13px;
  }

  /* 카드의 마지막 두 칸이 상태와 동작인 경우에만 한 줄을 공유한다. */
  tr:has(> td.status + td.action:last-child) {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    column-gap: 8px;
  }

  td { flex: 1 1 100%; min-width: 0; }
  td.status:has(+ td.action:last-child) {
    flex-basis: min-content;
    align-items: center;
  }

  td.status:has(+ td.action:last-child) > div {
    min-width: min-content;
  }

  @media (max-width: 339px) {
    td.status:has(+ td.action:last-child) {
      flex-wrap: wrap;
      row-gap: 5px;
    }
  }

  td.action {
    flex: none;
    margin-inline-start: auto;
    justify-content: flex-end;
  }

  td.action::before {
    content: none;
  }

  td > div {
    min-width: 0;
  }
}
</style>
