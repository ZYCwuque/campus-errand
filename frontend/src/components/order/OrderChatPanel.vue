<script setup lang="ts">
import { ChatLineRound, Promotion } from '@element-plus/icons-vue'
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { fetchOrderMessages, markOrderMessagesRead, sendOrderMessage } from '../../api'
import type { ErrandOrder, LoginUser, OrderMessage } from '../../api/types'
import { formatDate } from '../../utils/format'

const props = defineProps<{
  order: ErrandOrder
  currentUser: LoginUser
  active: boolean
}>()

const quickPhrases = computed(() => {
  if (isRunner.value) return ['我快到了', '请到楼下取', '正在路上', '马上送达']
  return ['可以顺路带吗', '需要补充费用吗', '放到楼下就行', '取件码发你了']
})
const messages = ref<OrderMessage[]>([])
const loading = ref(false)
const sending = ref(false)
const errorText = ref('')
const draft = ref('')
const listEl = ref<HTMLDivElement | null>(null)
let pollTimer: number | undefined

const isAdmin = computed(() => props.currentUser.role === 'ADMIN')
const isRunner = computed(() => props.currentUser.role === 'RUNNER')
const chatOpen = computed(() => Boolean(props.order.runnerId) && props.order.status !== 'PENDING')
const canSend = computed(() => !isAdmin.value && Boolean(props.order.runnerId) && ['ACCEPTED', 'PICKED_UP', 'DELIVERED', 'DISPUTED', 'DISPUTE_RESOLVED'].includes(props.order.status))

function mergeMessages(next: OrderMessage[]) {
  const map = new Map<number, OrderMessage>()
  for (const item of messages.value) map.set(item.id, item)
  for (const item of next) map.set(item.id, item)
  messages.value = Array.from(map.values()).sort((a, b) => a.id - b.id)
}

async function scrollToBottom() {
  await nextTick()
  if (listEl.value) {
    listEl.value.scrollTop = listEl.value.scrollHeight
  }
}

async function loadMessages(incremental = false) {
  if (!chatOpen.value) {
    messages.value = []
    return
  }
  if (!incremental) loading.value = true
  errorText.value = ''
  try {
    const afterId = incremental && messages.value.length ? messages.value[messages.value.length - 1].id : undefined
    const page = await fetchOrderMessages(props.order.id, { page: 1, size: 60, afterId })
    if (incremental) mergeMessages(page.records)
    else messages.value = page.records
    if (!isAdmin.value) {
      await markOrderMessagesRead(props.order.id)
    }
    await scrollToBottom()
  } catch (error) {
    errorText.value = error instanceof Error ? error.message : '消息加载失败'
  } finally {
    loading.value = false
  }
}

async function submitMessage(content = draft.value, messageType: 'TEXT' | 'QUICK' = 'TEXT') {
  const text = content.trim()
  if (!text || !canSend.value) return
  sending.value = true
  try {
    const created = await sendOrderMessage(props.order.id, { content: text, messageType })
    mergeMessages([created])
    draft.value = ''
    await scrollToBottom()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '消息发送失败')
  } finally {
    sending.value = false
  }
}

function startPolling() {
  if (pollTimer) window.clearInterval(pollTimer)
  void loadMessages()
  pollTimer = window.setInterval(() => {
    void loadMessages(true)
  }, 4000)
}

watch(
  () => [props.active, props.order.id, props.order.status],
  () => {
    if (pollTimer) window.clearInterval(pollTimer)
    pollTimer = undefined
    if (props.active && chatOpen.value) startPolling()
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  if (pollTimer) window.clearInterval(pollTimer)
})
</script>

<template>
  <section class="drawer-block order-chat-panel">
    <div class="block-title-row">
      <h3>订单沟通</h3>
      <el-tag v-if="messages.some((item) => item.receiverId === currentUser.id && item.isRead === 0)" type="danger">有未读</el-tag>
    </div>

    <el-alert v-if="!chatOpen" title="订单接单后开放学生与跑腿员临时沟通。" type="info" :closable="false" show-icon />
    <template v-else>
      <div ref="listEl" class="chat-list" v-loading="loading">
        <el-empty v-if="!messages.length && !loading" description="暂无消息" :image-size="72" />
        <div
          v-for="message in messages"
          :key="message.id"
          class="chat-message"
          :class="{ 'is-mine': message.senderId === currentUser.id, 'is-system': message.messageType === 'SYSTEM' }"
        >
          <div class="chat-bubble">
            <span v-if="message.messageType === 'SYSTEM'" class="system-prefix"><el-icon><ChatLineRound /></el-icon>系统</span>
            <p>{{ message.content }}</p>
            <small>{{ formatDate(message.createdAt) }}<template v-if="message.senderId === currentUser.id && message.isRead === 0"> · 未读</template></small>
          </div>
        </div>
      </div>

      <el-alert v-if="errorText" class="drawer-hint" :title="errorText" type="warning" :closable="false" show-icon />

      <el-alert
        v-if="isAdmin"
        class="drawer-hint"
        title="管理员正在只读查看订单沟通记录。"
        type="info"
        :closable="false"
        show-icon
      />

      <div v-if="!isAdmin" class="quick-phrase-row">
        <el-button v-for="phrase in quickPhrases" :key="phrase" size="small" plain :disabled="!canSend || sending" @click="submitMessage(phrase, 'QUICK')">
          {{ phrase }}
        </el-button>
      </div>

      <div v-if="!isAdmin" class="chat-input-row">
        <el-input
          v-model="draft"
          type="textarea"
          :rows="2"
          maxlength="500"
          show-word-limit
          resize="none"
          :disabled="!canSend"
          placeholder="输入给对方的消息"
          @keydown.ctrl.enter.prevent="submitMessage()"
        />
        <el-button type="primary" :icon="Promotion" :loading="sending" :disabled="!canSend || !draft.trim()" @click="submitMessage()">发送</el-button>
      </div>
    </template>
  </section>
</template>
