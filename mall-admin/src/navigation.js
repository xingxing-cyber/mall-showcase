import { DataAnalysis, Goods, Tickets, Present, User, Setting } from '@element-plus/icons-vue'

// 导航与路由共用一份定义，分组不改变原来的 URL。
export const groups = [
  { id: 'home', name: '工作台', icon: DataAnalysis, items: [
    { path: '/', name: '经营概览', component: () => import('./Dashboard.vue') },
    { path: '/analytics', name: '数据统计', component: () => import('./Analytics.vue') }
  ] },
  { id: 'catalog', name: '商品中心', icon: Goods, items: [
    { path: '/products', name: '商品管理', component: () => import('./ProductCenter.vue') },
    { path: '/categories', name: '分类管理', component: () => import('./Categories.vue') }
  ] },
  { id: 'trade', name: '交易中心', icon: Tickets, items: [
    { path: '/orders', name: '订单管理', component: () => import('./Orders.vue') },
    { path: '/shipments', name: '物流管理', component: () => import('./Fulfillment.vue'), props: { mode: 'shipments' }, task: '待发货' },
    { path: '/refunds', name: '退款售后', component: () => import('./Fulfillment.vue'), props: { mode: 'refunds' }, task: '待审核' }
  ] },
  { id: 'marketing', name: '营销中心', icon: Present, items: [
    { path: '/coupons', name: '优惠券管理', component: () => import('./Coupons.vue') },
    { path: '/banners', name: '轮播图管理', component: () => import('./Banners.vue') },
    { path: '/announcements', name: '系统公告', component: () => import('./Announcements.vue') }
  ] },
  { id: 'members', name: '用户中心', icon: User, items: [
    { path: '/users', name: '用户管理', component: () => import('./Users.vue') },
    { path: '/benefits', name: '会员与积分', component: () => import('./Benefits.vue') }
  ] },
  { id: 'system', name: '系统管理', icon: Setting, items: [
    { path: '/staff', name: '管理员与角色', component: () => import('./Staff.vue') },
    { path: '/settings', name: '系统设置', component: () => import('./Settings.vue') },
    { path: '/ai', name: 'AI 管理中心', component: () => import('./AiCenter.vue') },
    { path: '/logs', name: '系统日志', component: () => import('./SystemLogs.vue') },
    { path: '/profile', name: '个人中心', component: () => import('./Profile.vue') }
  ] }
]

export const routes = groups.flatMap(group => group.items.map(({ path, name, component, props }) => ({
  path, name, component, props, meta: { groupId: group.id, groupName: group.name }
})))
