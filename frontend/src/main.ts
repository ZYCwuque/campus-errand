/**
 * 前端应用入口。
 *
 * 注册 Vue、Pinia 和 Element Plus，并挂载根组件 App.vue。
 */
import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import './style.css'
import App from './App.vue'

createApp(App).use(createPinia()).use(ElementPlus).mount('#app')
