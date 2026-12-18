// 兼容旧库示例商品的占位地址，不影响商家填写的其他图片。
const demo = new Map([
  ['/upload/spu/phone.jpg', 'phone'], ['/upload/spu/earphone.jpg', 'earphone'], ['/upload/spu/laptop.jpg', 'laptop'],
  ['/upload/sku/p1-black.jpg', 'phone'], ['/upload/sku/p1-white.jpg', 'phone'],
  ['/upload/sku/e1-white.jpg', 'earphone'],
  ['/upload/sku/l1-gray.jpg', 'laptop'], ['/upload/sku/l1-dark.jpg', 'laptop']
])
export function productImage(url, placement) {
  if (url === '/upload/spu/earphone.jpg' && placement !== 'spotlight') return '/demo/earphone.svg#dark'
  if (url === '/upload/sku/e1-black.jpg') return '/demo/earphone.svg#dark'
  return demo.has(url) ? `/demo/${demo.get(url)}.svg` : url
}
