import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const source = readFileSync(new URL('./OrderDetailDrawer.vue', import.meta.url), 'utf8')

test('admin cannot see the dispute action in order detail drawer', () => {
  assert.match(source, /const canCurrentUserDispute = computed/)
  assert.match(source, /props\.currentUser\.role !== 'ADMIN'/)
  assert.match(source, /canDispute\(props\.order\)/)
  assert.match(source, /v-if="canCurrentUserDispute"/)
  assert.doesNotMatch(source, /v-if="canDispute\(order\)" type="danger" plain @click="emit\('dispute', order\)"/)
})
