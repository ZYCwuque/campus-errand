/**
 * 基于 uni.request 封装的 HTTP 请求模块。
 *
 * 模拟 axios 风格的拦截器与 unwrap 解包，
 * 自动携带 token 并统一处理后端 ApiResponse 结构。
 */
const defaultApiBaseUrl = 'http://localhost:8080/api'
const loopbackApiBaseUrl = 'http://127.0.0.1:8080/api'
const envApiBaseUrl = import.meta.env.VITE_API_BASE_URL || import.meta.env.VUE_APP_API_BASE_URL

function normalizeBaseUrl(url?: string) {
  return String(url || '').replace(/\/$/, '')
}

function uniqueUrls(urls: string[]) {
  return Array.from(new Set(urls.map(normalizeBaseUrl).filter(Boolean)))
}

function isDevtoolsRuntime() {
  try {
    const platform = uni.getSystemInfoSync().platform
    return platform === 'devtools' || platform === 'windows' || platform === 'mac'
  } catch {
    return false
  }
}

export function getApiBaseUrls() {
  const envUrl = normalizeBaseUrl(envApiBaseUrl || defaultApiBaseUrl)
  const localUrl = normalizeBaseUrl(defaultApiBaseUrl)
  const loopbackUrl = normalizeBaseUrl(loopbackApiBaseUrl)
  return isDevtoolsRuntime() ? uniqueUrls([loopbackUrl, localUrl, envUrl]) : uniqueUrls([envUrl, loopbackUrl, localUrl])
}

export function getApiBaseUrl() {
  return getApiBaseUrls()[0]
}

interface ApiResponse<T> {
  code: number
  message: string
  data: T
}

interface RequestConfig {
  url: string
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  data?: any
  params?: Record<string, any>
  header?: Record<string, string>
  timeout?: number
  responseType?: 'text' | 'arraybuffer'
}

function buildUrl(url: string, params?: Record<string, any>): string {
  if (!params) return url
  const query = Object.entries(params)
    .filter(([_, v]) => v !== undefined && v !== null && v !== '')
    .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(v)}`)
    .join('&')
  return query ? `${url}?${query}` : url
}

function normalizeErrorMessage(message?: string) {
  const text = message || ''
  if (!text) return '网络请求失败'
  if (/url not in domain list/i.test(text)) return '当前请求域名未配置，请在开发设置中关闭域名校验或配置合法域名'
  if (/timeout/i.test(text)) return '请求超时，请稍后重试'
  if (/request:fail/i.test(text)) return '网络请求失败，请检查后端服务是否已启动，以及手机和电脑是否在同一网络'
  if (/uploadFile:fail/i.test(text)) return '文件上传失败，请稍后重试'
  return text
}

function buildHeaders(extraHeader?: Record<string, string>) {
  const token = uni.getStorageSync('token')
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...extraHeader,
  }
  if (token) {
    headers['Authorization'] = `Bearer ${token}`
  }
  const currentUserRaw = uni.getStorageSync('currentUser')
  if (currentUserRaw) {
    try {
      const currentUser = JSON.parse(currentUserRaw)
      if (currentUser?.id) headers['X-User-Id'] = String(currentUser.id)
    } catch {}
  }
  return headers
}

function requestWithBaseUrl<T>(config: RequestConfig, baseUrls: string[], index = 0): Promise<T> {
  const fullUrl = `${baseUrls[index]}${buildUrl(config.url, config.params)}`
  return new Promise((resolve, reject) => {
    uni.request({
      url: fullUrl,
      method: config.method || 'GET',
      data: config.data,
      header: buildHeaders(config.header),
      timeout: config.timeout || 5000,
      responseType: config.responseType || 'text',
      success: (res) => {
        const statusCode = res.statusCode
        const data = res.data as ApiResponse<T>
        if (statusCode === 200 && data.code === 200) {
          resolve(data.data)
        } else if (statusCode === 401) {
          uni.removeStorageSync('token')
          uni.removeStorageSync('currentUser')
          uni.reLaunch({ url: '/pages/login/index' })
          reject(new Error('登录已过期，请重新登录'))
        } else {
          const msg = data?.message || `请求失败(${statusCode})`
          reject(new Error(msg))
        }
      },
      fail: (err) => {
        if (index < baseUrls.length - 1) {
          requestWithBaseUrl<T>(config, baseUrls, index + 1).then(resolve).catch(reject)
          return
        }
        reject(new Error(normalizeErrorMessage(err.errMsg)))
      },
    })
  })
}

function request<T>(config: RequestConfig): Promise<T> {
  const baseUrls = getApiBaseUrls()
  return requestWithBaseUrl<T>(config, baseUrls, 0)
}

function uploadWithBaseUrl<T>(url: string, filePath: string, formData: Record<string, any> | undefined, baseUrls: string[], index = 0): Promise<T> {
  const token = uni.getStorageSync('token')
  let currentUserId = ''
  const currentUserRaw = uni.getStorageSync('currentUser')
  if (currentUserRaw) {
    try { currentUserId = String(JSON.parse(currentUserRaw)?.id || '') } catch {}
  }
  return new Promise((resolve, reject) => {
    uni.uploadFile({
      url: `${baseUrls[index]}${url}`,
      filePath,
      name: 'file',
      formData,
      header: {
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...(currentUserId ? { 'X-User-Id': currentUserId } : {}),
      },
      success: (res) => {
        try {
          const data = JSON.parse(res.data) as ApiResponse<T>
          if (data.code === 200) {
            resolve(data.data)
          } else if (res.statusCode === 401) {
            uni.removeStorageSync('token')
            uni.removeStorageSync('currentUser')
            uni.reLaunch({ url: '/pages/login/index' })
            reject(new Error('登录已过期'))
          } else {
            reject(new Error(data.message || '上传失败'))
          }
        } catch {
          reject(new Error('解析响应失败'))
        }
      },
      fail: (err) => {
        if (index < baseUrls.length - 1) {
          uploadWithBaseUrl<T>(url, filePath, formData, baseUrls, index + 1).then(resolve).catch(reject)
          return
        }
        reject(new Error(normalizeErrorMessage(err.errMsg || '上传失败')))
      },
    })
  })
}

export const http = {
  get<T>(url: string, params?: Record<string, any>): Promise<T> {
    return request<T>({ url, method: 'GET', params })
  },
  post<T>(url: string, data?: any): Promise<T> {
    return request<T>({ url, method: 'POST', data })
  },
  put<T>(url: string, data?: any): Promise<T> {
    return request<T>({ url, method: 'PUT', data })
  },
  delete<T>(url: string): Promise<T> {
    return request<T>({ url, method: 'DELETE' })
  },
  upload<T>(url: string, filePath: string, formData?: Record<string, any>): Promise<T> {
    return uploadWithBaseUrl<T>(url, filePath, formData, getApiBaseUrls(), 0)
  },
}
