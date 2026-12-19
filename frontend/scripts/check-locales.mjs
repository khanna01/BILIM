// 언어별 문구 파일 확인: npm run check:i18n
// 1) 네 파일의 key가 같은지 2) {name} 같은 자리가 같은지 3) 코드에서 쓰는 key가 있는지
import { readdirSync, readFileSync } from 'node:fs'

const LOCALES = ['ko', 'en', 'ja', 'zh-CN']
const root = new URL('../src/', import.meta.url)
const problems = []

// { a: { b: '문구' } } → { 'a.b': '문구' }
function flatten(messages, prefix = '', result = {}) {
  for (const [key, value] of Object.entries(messages)) {
    if (typeof value === 'object') flatten(value, `${prefix}${key}.`, result)
    else result[prefix + key] = value
  }
  return result
}
const placeholders = (text) => [...new Set(text.match(/\{\w+\}/g))].sort().join(' ')

const messages = {}
for (const locale of LOCALES) {
  messages[locale] = flatten((await import(new URL(`locales/${locale}.js`, root))).default)
}

const base = messages.ko
for (const locale of LOCALES.slice(1)) {
  const other = messages[locale]
  for (const key of Object.keys(base)) {
    if (!(key in other)) problems.push(`${locale}: ${key} 없음`)
    else if (placeholders(base[key]) !== placeholders(other[key]))
      problems.push(`${locale}: ${key} 자리 표시가 다름 (${other[key]})`)
  }
  for (const key of Object.keys(other)) {
    if (!(key in base)) problems.push(`${locale}: ${key} 는 ko.js에 없음`)
  }
}

// 코드에 적은 key가 있는지 본다. t(`status.${key}`)처럼 이어 붙인 것은 보지 못한다.
const CALL = /\bt\(\s*'(\w+(?:\.\w+)*)'/g // t('nav.logout')
const OPTION = /(?:title|label): '(\w+(?:\.\w+)+)'/g // 메뉴와 경로의 { label: 'page.items' }
const files = readdirSync(root, { recursive: true }).filter((file) => /\.(vue|js)$/.test(file))
for (const file of files.filter((file) => !file.startsWith('locales'))) {
  const code = readFileSync(new URL(file, root), 'utf8')
  for (const [, key] of [...code.matchAll(CALL), ...code.matchAll(OPTION)]) {
    if (!(key in base)) problems.push(`${file}: '${key}' 문구가 없음`)
  }
}

if (problems.length) {
  console.error(problems.join('\n'))
  process.exit(1)
}
console.log(`문구 ${Object.keys(base).length}개, 네 언어가 모두 맞습니다.`)
