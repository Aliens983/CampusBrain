/**
 * 校园轮播图垂直对焦点（配合 object-fit: cover 铺满容器）
 * 校门石牌、灯牌等主体在原图中下部，上方多为天空/树冠，按主体位置微调避免裁掉核心画面
 */
export function bannerObjectPosition(url: string): string {
  const u = (url || '').toLowerCase()
  if (u.includes('cq_gateway')) return 'center 58%'
  if (u.includes('xs_gateway')) return 'center 54%'
  if (u.includes('xs_xilin')) return 'center 60%'
  if (u.includes('xs_library')) return 'center 46%'
  if (u.endsWith('/xs.jpg') || u.includes('xs.jpg')) return 'center 42%'
  return 'center 50%'
}
