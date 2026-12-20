import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const viewSource = readFileSync(new URL('./LoginView.vue', import.meta.url), 'utf8')
const styleSource = readFileSync(new URL('../style.css', import.meta.url), 'utf8')

test('login page keeps the three demo shortcut buttons', () => {
  assert.match(viewSource, /login-demo-dock/)
  assert.match(viewSource, /\$emit\('login', 'student'\)/)
  assert.match(viewSource, /\$emit\('login', 'runner2?'\)/)
  assert.match(viewSource, /\$emit\('login', 'admin'\)/)
  assert.match(viewSource, /学生演示/)
  assert.match(viewSource, /跑腿员演示/)
  assert.match(viewSource, /管理员演示/)
})

test('login building background stays on the far right without mask artifacts', () => {
  const buildingRule = styleSource.match(/\.login-page::before\s*\{[\s\S]*?\n\}/)?.[0] || ''

  assert.match(buildingRule, /right:\s*0/)
  assert.match(buildingRule, /background:\s*url\("\.\/assets\/login-building-wide-clean\.png"\)\s*right bottom \/ auto 100% no-repeat/)
  assert.doesNotMatch(buildingRule, /mask-image/)
  assert.doesNotMatch(buildingRule, /-webkit-mask-image/)
})
