import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getCart, addToCart, updateCartQuantity, updateCartChecked, removeCartItem } from '@/api'

export const useCartStore = defineStore('cart', () => {
  const items = ref([])
  const loading = ref(false)

  // 购物车角标数量（所有商品件数之和）
  const totalCount = ref(0)

  const checkedItems = () => items.value.filter((i) => i.checked === 1)
  const checkedAmount = () =>
    checkedItems().reduce((sum, i) => sum + Number(i.subtotal || 0), 0)

  async function load() {
    loading.value = true
    try {
      const data = await getCart()
      items.value = data || []
      totalCount.value = items.value.reduce((s, i) => s + i.quantity, 0)
    } finally {
      loading.value = false
    }
  }

  async function add(skuId, quantity = 1) {
    await addToCart({ skuId, quantity })
    await load()
  }

  async function changeQuantity(id, quantity) {
    await updateCartQuantity(id, quantity)
    await load()
  }

  async function toggleChecked(id, checked) {
    await updateCartChecked(id, checked)
    await load()
  }

  async function remove(id) {
    await removeCartItem(id)
    await load()
  }

  function clear() {
    items.value = []
    totalCount.value = 0
  }

  return {
    items, loading, totalCount,
    checkedItems, checkedAmount,
    load, add, changeQuantity, toggleChecked, remove, clear
  }
})
