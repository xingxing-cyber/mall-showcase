import request from '@/utils/request'

// ---------- 认证 ----------
export const login = (data) => request.post('/auth/login', data)
export const register = (data) => request.post('/auth/register', data)
export const getUserInfo = () => request.get('/user/info')

// ---------- 分类 ----------
export const getCategoryTree = () => request.get('/categories')

// ---------- 商品 ----------
export const getProducts = (params) => request.get('/products', { params })
export const getProductDetail = (spuId) => request.get(`/products/${spuId}`)

// ---------- 购物车 ----------
export const addToCart = (data) => request.post('/cart', data)
export const getCart = () => request.get('/cart')
export const updateCartQuantity = (id, quantity) =>
  request.put(`/cart/${id}`, null, { params: { quantity } })
export const updateCartChecked = (id, checked) =>
  request.put(`/cart/${id}/checked`, null, { params: { checked } })
export const removeCartItem = (id) => request.delete(`/cart/${id}`)

// ---------- 订单 ----------
export const createOrder = (data) => request.post('/orders', data)
export const getOrders = (status) => request.get('/orders', { params: { status } })
export const getOrderDetail = (orderNo) => request.get(`/orders/${orderNo}`)
export const cancelOrder = (orderNo) => request.put(`/orders/${orderNo}/cancel`)
export const receiveOrder = (orderNo) => request.put(`/orders/${orderNo}/receive`)

// ---------- 支付 ----------
export const createPayment = (orderNo, payType = 1) =>
  request.post('/pay/create', { orderNo, payType })
export const payCallback = (data) => request.post('/pay/callback', data)
export const getPayStatus = (orderNo) => request.get(`/pay/status/${orderNo}`)
