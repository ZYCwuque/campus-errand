import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const source = readFileSync(new URL('./PublishOrderView.vue', import.meta.url), 'utf8')
const styleSource = readFileSync(new URL('../style.css', import.meta.url), 'utf8')

test('publish template selection does not show default price or time before route estimate', () => {
  const guideTemplateList = source.match(/<div class="guide-template-list">[\s\S]*?<\/div>\s*<\/aside>/)?.[0] || ''
  const templateGrid = source.match(/<div class="template-grid">[\s\S]*?<el-alert/)?.[0] || ''
  const templateSelectionSource = `${guideTemplateList}\n${templateGrid}`

  assert.doesNotMatch(templateSelectionSource, /formatMoney\(item\.fee\)/)
  assert.doesNotMatch(templateSelectionSource, /item\.minutes/)
  assert.doesNotMatch(templateSelectionSource, /class="template-meta"/)
})

test('publish template step stretches six cards to fill the right panel without blank space', () => {
  assert.match(source, /class="wizard-body template-wizard-body"/)
  assert.match(source, /class="publish-workbench"\s+:class="\{ 'is-template-step': activeStep === 0 \}"/)

  const templateStepWorkbenchStyle = styleSource.match(/\.publish-workbench\.is-template-step\s*\{[\s\S]*?\n\}/)?.[0] || ''
  const templateStepMainColumnStyle = styleSource.match(/\.publish-workbench\.is-template-step\s+\.publish-main-column\s*\{[\s\S]*?\n\}/)?.[0] || ''
  const templateWizardBodyStyle = styleSource.match(/\.template-wizard-body\s*\{[\s\S]*?\n\}/)?.[0] || ''
  const templateGridStyle = styleSource.match(/\.template-grid\s*\{[\s\S]*?\n\}/)?.[0] || ''
  const templateCardStyle = styleSource.match(/\.template-card\s*\{[\s\S]*?\n\}/)?.[0] || ''

  assert.match(templateStepWorkbenchStyle, /min-height:\s*0/)
  assert.match(templateStepMainColumnStyle, /min-height:\s*0/)
  assert.match(templateWizardBodyStyle, /height:\s*clamp\(560px,\s*calc\(100vh - 360px\),\s*760px\)/)
  assert.match(templateWizardBodyStyle, /min-height:\s*0/)
  assert.match(templateGridStyle, /flex:\s*1\s+1\s+auto/)
  assert.match(templateGridStyle, /grid-template-rows:\s*repeat\(3,\s*minmax\(128px,\s*1fr\)\)/)
  assert.match(templateGridStyle, /grid-auto-rows:\s*unset/)
  assert.match(templateCardStyle, /min-height:\s*128px/)
  assert.doesNotMatch(templateGridStyle, /grid-auto-rows:\s*minmax\(220px,\s*1fr\)/)
  assert.doesNotMatch(templateCardStyle, /min-height:\s*220px/)
})
