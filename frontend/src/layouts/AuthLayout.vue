<script setup>
import DisplaySettings from '@/components/common/DisplaySettings.vue'

// 로그인·회원가입·비밀번호 찾기의 공통 배경(S01, S02). 넓은 화면은 좌우, 좁은 화면은 위아래로 놓는다.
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
        <span>{{ $t('auth.slogan1') }}</span> <span>{{ $t('auth.slogan2') }}</span>
        <span>{{ $t('auth.slogan3') }}</span>
      </p>
      <p class="description">{{ $t('auth.intro') }}</p>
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
  grid-template-columns: minmax(0, 1fr) clamp(380px, 47vw, 500px);
  min-height: 100vh;
}

.intro {
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  padding: clamp(36px, 5vw, 72px);
  background: linear-gradient(150deg, var(--color-intro-from), var(--color-intro-to));
  color: #fff;
}

.brand {
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.02em;
}

.slogan {
  margin-block: 24px;
  font-size: clamp(30px, 4.2vw, 56px);
  font-weight: 700;
  line-height: 1.26;
  letter-spacing: -0.035em;
}

.slogan span {
  display: block;
}

.description {
  color: rgb(255 255 255 / 82%);
}

main {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 72px clamp(36px, 4vw, 56px) 48px;
}

.form {
  width: 100%;
  max-width: 400px;
}

.corner {
  position: absolute;
  top: 16px;
  right: 16px;
}

h1 {
  margin-bottom: 6px;
  font-size: 30px;
}

/* 좁은 화면은 색 면 없이 옅은 바탕 위에 흰 상자를 놓는다 */
@media (max-width: 720px) {
  .auth {
    grid-template-columns: minmax(0, 1fr);
    align-content: start;
    padding: 28px 16px 40px;
  }

  .intro {
    padding: 0 4px 22px;
    background: none;
    color: inherit;
  }

  .brand {
    color: var(--color-primary);
  }

  .slogan {
    margin-block: 10px 0;
    font-size: 26px;
    line-height: 1.3;
  }

  /* 이어 쓰되 줄은 문구 사이에서만 바꾼다 */
  .slogan span {
    display: inline-block;
  }

  .description {
    display: none;
  }

  main {
    padding: 0;
  }

  .form {
    max-width: none;
    padding: 26px 20px;
    border-radius: 20px;
    background: var(--color-surface);
    box-shadow: 0 0 0 1px var(--color-panel-line);
  }

  .form :deep(.input) {
    min-height: 50px;
    padding-inline: 18px;
    background-color: var(--color-chip);
  }

  .form :deep(.input:not([aria-invalid='true'])) {
    border-color: light-dark(transparent, var(--color-field));
  }

  .form :deep(.button.block) {
    min-height: 54px;
    border-radius: 99px;
  }

  .corner {
    top: 22px;
  }

  h1 {
    font-size: 24px;
  }
}
</style>
