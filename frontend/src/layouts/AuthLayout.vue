<script setup>
import AppLogo from '@/components/common/AppLogo.vue'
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
      <div class="brand">
        <AppLogo />
      </div>
      <div class="intro-copy">
        <p class="slogan">
          <span>{{ $t('auth.slogan1') }}</span> <span>{{ $t('auth.slogan2') }}</span>
          <span>{{ $t('auth.slogan3') }}</span>
        </p>
      </div>
    </section>
    <main>
      <div class="form">
        <h1>{{ title }}</h1>
        <p v-if="description" class="muted">{{ description }}</p>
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
  grid-template-columns: minmax(0, 1fr) clamp(400px, 46vw, 560px);
  min-height: 100vh;
}

.intro {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 48px;
  padding: clamp(32px, 4.5vw, 56px);
  background: linear-gradient(150deg, light-dark(#7d42a1, #4b2562), light-dark(#54286f, #311542));
  color: white;
}

.brand {
  display: flex;
  align-items: center;
}

.intro-copy {
  max-width: 540px;
}

.slogan {
  margin-bottom: 18px;
  font-size: clamp(30px, 3.8vw, 48px);
  font-weight: 700;
  line-height: 1.24;
  letter-spacing: -0.035em;
}

.slogan span {
  display: block;
}

.description {
  max-width: 44ch;
  color: var(--color-muted);
  font-size: 15px;
  line-height: 1.65;
}

main {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 72px clamp(32px, 4vw, 56px) 48px;
  background: var(--color-surface);
}

.form {
  width: 100%;
  max-width: 400px;
}

.corner {
  position: absolute;
  top: 20px;
  right: 20px;
}

h1 {
  margin-bottom: 6px;
  font-size: 28px;
}

.form > .muted {
  font-size: 14px;
}

/* 좁은 화면은 위쪽에 브랜드와 문구를 간결히 두고 아래에 폼 카드를 쌓는다 */
@media (max-width: 720px) {
  .auth {
    grid-template-columns: minmax(0, 1fr);
    align-content: start;
    gap: 20px;
    padding: 24px 16px 40px;
    background: var(--color-page);
  }

  .brand :deep(.logo) { width: 129px; height: 45px; }

  .intro {
    color: var(--color-text);
    gap: 16px;
    padding: 4px 4px 0;
    border-right: 0;
    background: none;
  }

  .slogan {
    margin-bottom: 8px;
    font-size: 24px;
    line-height: 1.3;
  }

  /* 이어 쓰되 줄은 문구 사이에서만 바꾼다 */
  .slogan span {
    display: inline-block;
  }


  main {
    padding: 0;
    background: none;
  }

  .form {
    max-width: none;
    padding: 24px 20px;
    border: 1px solid var(--color-border);
    border-radius: var(--radius-lg);
    background: var(--color-surface);
    box-shadow: var(--shadow-sm);
  }

  .corner {
    top: 20px;
    right: 16px;
  }

  h1 {
    font-size: 22px;
  }
}

@media (min-width: 721px) {
  .brand :deep(.logo) { color: white; width: 218px; height: 76px; }
}
@media (prefers-reduced-motion: no-preference) {
  .form { animation: reveal 180ms ease-out; }
  @keyframes reveal { from { opacity: 0; transform: translateY(5px); } }
}
@media (max-width: 720px) {
  .form :deep(.button.block) { min-height: 54px; border-radius: 99px; }
  .form :deep(input.input) { min-height: 50px; }
}

@media (max-width: 720px) and (max-height: 740px) {
  .auth { gap: 12px; padding-block: 16px; }
  .intro { gap: 8px; }
  .brand :deep(.logo) { width: 104px; height: 36px; }
  .slogan { font-size: 18px; margin-bottom: 0; }
  .form { padding-block: 16px; }
}
</style>
