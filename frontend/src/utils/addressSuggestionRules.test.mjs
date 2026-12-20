import test from 'node:test'
import assert from 'node:assert/strict'
import {
  filterMapSuggestions,
  formatDistanceLabel,
  sortByNearestDistance,
  withDistanceLabel,
} from './addressSuggestionRules.mjs'

test('filters out common and campus suggestions', () => {
  const result = filterMapSuggestions([
    { source: 'COMMON', label: '常用地址' },
    { source: 'CAMPUS', label: '校园地点' },
    { source: 'CURRENT', label: '当前位置' },
    { source: 'NEARBY', label: '地图地点' },
  ])

  assert.deepEqual(result.map((item) => item.source), ['CURRENT', 'NEARBY'])
})

test('sorts map suggestions by nearest finite distance', () => {
  const result = sortByNearestDistance([
    { label: 'B', distance: 450 },
    { label: 'C' },
    { label: 'A', distance: 120 },
  ])

  assert.deepEqual(result.map((item) => item.label), ['A', 'B', 'C'])
})

test('formats distance for option labels', () => {
  assert.equal(formatDistanceLabel(98.4), '98m')
  assert.equal(formatDistanceLabel(1250), '1.3km')
  assert.equal(formatDistanceLabel(undefined), '')
  assert.equal(withDistanceLabel('学生公寓10栋', 64), '学生公寓10栋 · 64m')
})
