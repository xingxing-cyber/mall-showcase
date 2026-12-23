import { createRouter, createWebHistory } from 'vue-router'
import { demo } from '@/demo'

const routes = [
  { path:'/showcase', name:'showcase', component:()=>import('@/views/ShowcaseView.vue') },
  {
    path: '/',
    component: () => import('@/layouts/ShopLayout.vue'),
    children: [
      { path: '', name: 'home', component: () => import('@/views/HomeView.vue') },
      {
        path: 'products',
        name: 'products',
        component: () => import('@/views/ProductListView.vue')
      },
      {
        path: 'products/:spuId',
        name: 'product-detail',
        component: () => import('@/views/ProductDetailView.vue')
      },
      { path: 'flash-sales', name: 'flash-sales', component: () => import('@/views/FlashSalesView.vue') },
      { path: 'coupons', name: 'coupons', component: () => import('@/views/CouponsView.vue'), meta:{ requiresAuth:true } },
      { path: 'benefits', name: 'benefits', component: () => import('@/views/BenefitsView.vue'), meta:{ requiresAuth:true } },
      {
        path: 'messages',
        name: 'messages',
        component: () => import('@/views/MessagesView.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'account',
        name: 'account',
        component: () => import('@/views/AccountView.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'cart',
        name: 'cart',
        component: () => import('@/views/CartView.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'orders',
        name: 'orders',
        component: () => import('@/views/OrderListView.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'orders/:orderNo',
        name: 'order-detail',
        component: () => import('@/views/OrderDetailView.vue'),
        meta: { requiresAuth: true }
      }
    ]
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue')
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/NotFoundView.vue')
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

// 需要登录的页面做前置守卫
router.beforeEach((to) => {
  const token = localStorage.getItem('mall_token')
  if (!demo && to.name==='showcase') return { name:'home' }
  if (demo && (to.name==='login' || (!token && to.name!=='showcase'))) return { name:'showcase' }
  if (to.meta.requiresAuth && !token) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  // 已登录再访问登录页，直接回首页
  if (to.name === 'login' && token) {
    return { name: 'home' }
  }
  return true
})

export default router
