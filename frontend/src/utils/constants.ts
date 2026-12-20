import { Bell, Box, House, Location, Plus, Tickets, User, Wallet } from '@element-plus/icons-vue'
import type { NavItem, OrderCreatePayload } from '../api/types'

/**
 * 前端静态业务配置。
 *
 * 菜单、任务模板、类型选项、标签选项、快捷备注等固定配置集中维护，
 * 避免散落在各个页面中。
 */
export const roleText: Record<string, string> = {
  STUDENT: '学生',
  RUNNER: '跑腿员',
  ADMIN: '管理员',
}

export const taskTypeOptions = [
  { label: '代取快递', value: 'FETCH' },
  { label: '帮送', value: 'SEND' },
  { label: '1对1急送', value: 'EXPRESS' },
  { label: '食堂代买', value: 'FOOD' },
  { label: '代买采购', value: 'SHOPPING' },
  { label: '帮个忙', value: 'HELP' },
  { label: '排队代办', value: 'QUEUE' },
  { label: '文件代送', value: 'DOCUMENT' },
  { label: '其他任务', value: 'OTHER' },
]

export const orderTagOptions = [
  '快递',
  '食堂',
  '代买',
  '日用百货',
  '文具书籍',
  '帮忙',
  '搬家',
  '文件',
  '顺路',
  '大件',
  '需排队',
  '需垫付',
  '指定店铺',
  '就近购买',
  '女生宿舍',
  '教学楼',
  '宿舍区',
  '其他',
]

export const statusOptions = [
  { label: '待接单', value: 'PENDING' },
  { label: '已接单', value: 'ACCEPTED' },
  { label: '处理中', value: 'PICKED_UP' },
  { label: '待确认完成', value: 'DELIVERED' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '投诉中', value: 'DISPUTED' },
  { label: '投诉已处理', value: 'DISPUTE_RESOLVED' },
  { label: '已取消', value: 'CANCELED' },
]

export const navByRole: Record<string, NavItem[]> = {
  STUDENT: [
    { index: 'home', label: '首页', icon: House },
    { index: 'publish', label: '发布任务', icon: Plus },
    { index: 'addresses', label: '常用地址', icon: Location },
    { index: 'mine', label: '我的任务', icon: Tickets },
    { index: 'notifications', label: '消息中心', icon: Bell },
    { index: 'wallet', label: '我的钱包', icon: Wallet },
    { index: 'profile', label: '个人信息', icon: User },
  ],
  RUNNER: [
    { index: 'home', label: '首页', icon: House },
    { index: 'pool', label: '任务大厅', icon: Box },
    { index: 'mine', label: '我的任务', icon: Tickets },
    { index: 'notifications', label: '消息中心', icon: Bell },
    { index: 'wallet', label: '我的钱包', icon: Wallet },
    { index: 'profile', label: '个人信息', icon: User },
  ],
  ADMIN: [
    { index: 'admin', label: '后台管理', icon: Box },
    { index: 'notifications', label: '消息中心', icon: Bell },
  ],
}

export const orderPresets: Array<OrderCreatePayload & { name: string }> = [
  {
    name: '代取快递',
    requesterId: 1,
    type: 'FETCH',
    title: '快递站代取包裹',
    pickupAddress: '北门快递服务中心',
    deliveryAddress: '竹园 3 号楼',
    itemDesc: '取件码：\n手机尾号：',
    fee: 4,
    estimatedMinutes: 30,
    isUrgent: 0,
    remark: '送达前请先发消息',
  },
  {
    name: '帮送',
    requesterId: 1,
    type: 'SEND',
    title: '帮送一份物品',
    pickupAddress: '图书馆',
    deliveryAddress: '学生宿舍',
    itemDesc: '请描述物品类型和数量',
    fee: 5,
    estimatedMinutes: 30,
    isUrgent: 0,
  },
  {
    name: '1对1急送',
    requesterId: 1,
    type: 'EXPRESS',
    title: '急送重要物品',
    pickupAddress: '图书馆',
    deliveryAddress: '学生宿舍',
    itemDesc: '急送物品',
    fee: 12,
    estimatedMinutes: 30,
    isUrgent: 1,
    tags: '急送',
    remark: '专属跑腿员接单后需专心送达',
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
    isUrgent: 0,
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
    isUrgent: 0,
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
    isUrgent: 0,
    remark: '',
  },
]
