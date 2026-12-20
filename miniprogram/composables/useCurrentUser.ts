import { computed, ref } from 'vue'
import type { LoginUser } from '../api/types'
import { roleText } from '../utils/constants'

/**
 * 当前登录用户状态。
 *
 * 小程序版使用 uni.storage 替代 localStorage。
 */
export function useCurrentUser() {
  const currentUser = ref<LoginUser | null>(null)
  const cachedUser = uni.getStorageSync('currentUser')
  if (cachedUser) {
    try {
      currentUser.value = JSON.parse(cachedUser) as LoginUser
    } catch {
      currentUser.value = null
      uni.removeStorageSync('currentUser')
      uni.removeStorageSync('token')
    }
  }

  const roleLabel = computed(() => {
    if (!currentUser.value) return '未登录'
    return roleText[currentUser.value.role] || currentUser.value.role
  })

  const hasCreditScore = computed(
    () => currentUser.value?.role === 'STUDENT' || currentUser.value?.role === 'RUNNER',
  )
  const canPublish = computed(() => currentUser.value?.role === 'STUDENT')

  function setCurrentUser(user: LoginUser | null) {
    currentUser.value = user
    if (user) {
      uni.setStorageSync('currentUser', JSON.stringify(user))
      if (user.token) {
        uni.setStorageSync('token', user.token)
      }
    } else {
      uni.removeStorageSync('currentUser')
      uni.removeStorageSync('token')
    }
  }

  return { currentUser, roleLabel, hasCreditScore, canPublish, setCurrentUser }
}
