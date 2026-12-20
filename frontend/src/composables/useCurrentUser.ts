import { computed, ref } from 'vue'
import type { LoginUser } from '../api/types'
import { roleText } from '../utils/constants'

/**
 * 当前登录用户状态。
 *
 * App.vue 和各个页面都会依赖这里判断角色、菜单、信用分是否显示、是否能发布任务。
 */
export function useCurrentUser() {
  const currentUser = ref<LoginUser | null>(null)
  const cachedUser = localStorage.getItem('currentUser')
  if (cachedUser) {
    try {
      currentUser.value = JSON.parse(cachedUser) as LoginUser
    } catch {
      currentUser.value = null
      localStorage.removeItem('currentUser')
      localStorage.removeItem('token')
    }
  }

  const roleLabel = computed(() => {
    if (!currentUser.value) return '未登录'
    return roleText[currentUser.value.role] || currentUser.value.role
  })

  const hasCreditScore = computed(() => currentUser.value?.role === 'STUDENT' || currentUser.value?.role === 'RUNNER')
  const canPublish = computed(() => currentUser.value?.role === 'STUDENT')

  function setCurrentUser(user: LoginUser | null) {
    // 用户和 token 同步缓存，刷新页面后能继续保持登录态。
    currentUser.value = user
    if (user) {
      localStorage.setItem('currentUser', JSON.stringify(user))
      if (user.token) {
        localStorage.setItem('token', user.token)
      }
    } else {
      localStorage.removeItem('currentUser')
      localStorage.removeItem('token')
    }
  }

  return {
    currentUser,
    roleLabel,
    hasCreditScore,
    canPublish,
    setCurrentUser,
  }
}
