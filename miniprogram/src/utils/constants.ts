import type { OrderCreatePayload } from '../api/types'

/**
 * 前端静态业务配置。
 *
 * 菜单、任务模板、类型选项、标签选项、快捷备注等固定配置集中维护，
 * 避免散落在各个页面中。
 * 小程序版移除了 Element Plus 图标依赖，改用字符串标识。
 */
export const roleText: Record<string, string> = {
  STUDENT: '学生',
  RUNNER: '跑腿员',
  ADMIN: '管理员',
}

export const taskTypeOptions = [
  { label: '帮送', value: 'SEND' },
  { label: '代取快递', value: 'FETCH' },
  { label: '1对1急送', value: 'EXPRESS' },
  { label: '食堂带饭', value: 'FOOD' },
  { label: '文件代送', value: 'DOCUMENT' },
  { label: '排队代办', value: 'QUEUE' },
  { label: '代买采购', value: 'SHOPPING' },
  { label: '帮忙', value: 'HELP' },
  { label: '其他任务', value: 'OTHER' },
]

export const orderTagOptions = [
  '快递', '食堂', '代买', '日用百货', '文具书籍', '帮忙',
  '搬家', '文件', '顺路', '大件', '需排队', '需垫付',
  '指定店铺', '就近购买', '女生宿舍', '教学楼', '宿舍区', '其他',
]

export const statusOptions = [
  { label: '待接单', value: 'PENDING' },
  { label: '已接单', value: 'ACCEPTED' },
  { label: '已取件', value: 'PICKED_UP' },
  { label: '已送达', value: 'DELIVERED' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '投诉中', value: 'DISPUTED' },
  { label: '投诉已处理', value: 'DISPUTE_RESOLVED' },
  { label: '已取消', value: 'CANCELED' },
]

export interface NavItem {
  index: string
  label: string
  icon: string
}

export const navByRole: Record<string, NavItem[]> = {
  STUDENT: [
    { index: 'home', label: '首页', icon: 'home' },
    { index: 'publish', label: '发布任务', icon: 'plus' },
    { index: 'addresses', label: '常用地址', icon: 'location' },
    { index: 'mine', label: '我的任务', icon: 'tickets' },
    { index: 'notifications', label: '消息中心', icon: 'bell' },
    { index: 'wallet', label: '我的钱包', icon: 'wallet' },
    { index: 'profile', label: '个人信息', icon: 'user' },
  ],
  RUNNER: [
    { index: 'home', label: '首页', icon: 'home' },
    { index: 'pool', label: '任务大厅', icon: 'box' },
    { index: 'mine', label: '我的任务', icon: 'tickets' },
    { index: 'notifications', label: '消息中心', icon: 'bell' },
    { index: 'wallet', label: '我的钱包', icon: 'wallet' },
    { index: 'profile', label: '个人信息', icon: 'user' },
  ],
  ADMIN: [
    { index: 'admin', label: '后台总览', icon: 'home' },
    { index: 'notifications', label: '消息中心', icon: 'bell' },
  ],
}

export const orderPresets: Array<OrderCreatePayload & { name: string }> = [
  {
    name: '快递代取',
    requesterId: 1,
    type: 'EXPRESS',
    title: '快递站代取包裹',
    pickupAddress: '北门快递服务中心',
    deliveryAddress: '竹园 3 号楼',
    itemDesc: '取件码：\n手机尾号：',
    fee: 3,
    estimatedMinutes: 30,
    remark: '送达前请先发消息',
  },
  {
    name: '食堂代买',
    requesterId: 1,
    type: 'FOOD',
    title: '食堂代买午餐',
    pickupAddress: '第一食堂二楼',
    deliveryAddress: '东区宿舍',
    itemDesc: '一份盖浇饭，不要辣',
    fee: 4,
    estimatedMinutes: 45,
    remark: '下课前送到即可',
  },
  {
    name: '代买采购',
    requesterId: 1,
    type: 'SHOPPING',
    title: '日用百货代买',
    pickupAddress: '骑手就近购买',
    deliveryAddress: '东区宿舍',
    itemDesc: '请写清楚要购买的日用百货、文具书籍、品牌规格和可接受替代品',
    fee: 5,
    estimatedMinutes: 50,
  },
  {
    name: '帮个忙',
    requesterId: 1,
    type: 'HELP',
    title: '临时帮忙服务',
    pickupAddress: '东区宿舍',
    deliveryAddress: '东区宿舍',
    itemDesc: '',
    fee: 5,
    estimatedMinutes: 45,
    remark: '',
  },
]
