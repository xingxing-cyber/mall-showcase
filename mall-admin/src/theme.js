export const presets = [
  ['优选蓝', '#2856F6'], ['靛青', '#4C46D4'], ['鸢尾紫', '#7937C7'], ['玫瑰粉', '#B32573'], ['山茶红', '#C32746'],
  ['赤陶橙', '#B7450B'], ['琥珀金', '#926000'], ['松柏绿', '#17713F'], ['青瓷', '#007469'], ['深海蓝', '#036A9E']
]
export const defaultColor = presets[0][1]

export function normalizeHex(value) {
  if (typeof value !== 'string') return null
  const hex = value.trim().replace(/^#/, '')
  return /^[a-f\d]{6}$/i.test(hex) ? '#' + hex.toUpperCase() : null
}

function luminance(rgb) {
  const [r, g, b] = rgb.map(channel => {
    const v = channel / 255
    return v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4
  })
  return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

// 亮色仍保留原始选择，按钮和浅底文字使用同色系的深色版本。
export function themeColors(value) {
  const color = normalizeHex(value) || defaultColor
  const source = color.slice(1).match(/../g).map(pair => parseInt(pair, 16))
  let rgb = source
  // 主色与白色的对比度保持在 5:1 以上，给悬浮时的提亮留出余量。
  for (let i = 99; luminance(rgb) > 0.157; i--) {
    rgb = source.map(v => Math.round(v * i / 100))
  }
  const accent = '#' + rgb.map(v => v.toString(16).padStart(2, '0')).join('').toUpperCase()
  return { color, accent, rgb: rgb.join(', ') }
}
