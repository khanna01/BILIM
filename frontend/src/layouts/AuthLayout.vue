<script setup>
import DisplaySettings from '@/components/common/DisplaySettings.vue'
import ItemIllustration from '@/components/item/ItemIllustration.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'

// 로그인·회원가입 공통 배경(S01, S02). 넓은 화면은 좌우, 좁은 화면은 위아래로 놓는다.
defineProps({
  title: { type: String, required: true },
  description: { type: String, required: true },
})
</script>

<template>
  <div class="auth">
    <section class="intro">
      <p class="brand">{{ $t('app.name') }}</p>
      <p class="slogan">
        {{ $t('auth.slogan1') }} <br />{{ $t('auth.slogan2') }}<br />{{ $t('auth.slogan3') }}
      </p>
      <p class="muted">{{ $t('auth.intro') }}</p>
      <div class="picture">
        <StatusBadge kind="item" value="AVAILABLE" />
        <ItemIllustration category="촬영 장비" />
      </div>
    </section>
    <main>
      <div class="form">
        <h1>{{ title }}</h1>
        <p class="muted">{{ description }}</p>
        <slot />
      </div>
    </main>
    <div class="corner"><DisplaySettings /></div>
  </div>
</template>

<style scoped>
.auth {
  position: relative;
  display: grid;
  grid-template-columns: 1fr 1fr;
  min-height: 100vh;
}

.intro {
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 48px 36px;
  background: var(--color-intro);
}

.intro > * {
  width: 100%;
  max-width: 480px;
  margin-left: auto;
  margin-right: auto;
}

.brand {
  color: var(--color-primary);
  font-size: 24px;
  font-weight: 800;
}

.slogan {
  margin-top: 24px;
  margin-bottom: 24px;
  font-size: 33px;
  font-weight: 800;
  line-height: 1.48;
  letter-spacing: -0.05em;
}

.picture {
  position: relative;
  display: grid;
  place-items: center;
  height: 156px;
  margin-top: 40px;
  border-radius: var(--radius);
  background: var(--color-picture-intro);
}

.picture .badge {
  position: absolute;
  top: 12px;
  left: 12px;
}

main {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px 36px;
}

.form {
  width: 100%;
  max-width: 468px;
}

.corner {
  position: absolute;
  top: 16px;
  right: 16px;
}

h1 {
  margin-bottom: 6px;
  font-size: 27px;
}

@media (max-width: 720px) {
  .auth {
    grid-template-columns: 1fr;
    align-content: start;
  }

  .intro {
    padding: 24px 20px;
  }

  .slogan {
    margin: 8px 0 0;
    font-size: 22px;
  }

  .slogan br:first-child,
  .intro > .muted,
  .picture {
    display: none;
  }

  main {
    padding: 28px 20px 40px;
  }
}
</style>
