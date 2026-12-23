export const roles = {
  DEMO:{ name:'演示用户', description:'仅浏览演示数据和试用只读工具', home:'/',
    paths:['/','/analytics','/products','/categories','/orders','/shipments','/refunds','/coupons','/banners','/announcements','/users','/benefits','/ai','/logs'] },
  ADMIN:{ name:'超级管理员', description:'全部业务权限、管理员分配、商城设置、AI 管理中心、审计日志', home:'/' },
  OPS:{ name:'运营', description:'经营概览、商品与库存、评价、营销活动、用户和会员', home:'/',
    paths:['/','/analytics','/products','/categories','/coupons','/banners','/announcements','/users','/benefits'] },
  SUPPORT:{ name:'客服', description:'查看订单、处理退款、管理商品评价', home:'/orders',
    paths:['/products','/orders','/refunds'] },
  WAREHOUSE:{ name:'仓库', description:'库存预警、补货和物流发货', home:'/shipments',
    paths:['/products','/shipments'] }
}
export function allowed(role, path) {
  return role==='ADMIN' || !!roles[role] && ((path==='/profile' && role!=='DEMO') || roles[role].paths.includes(path))
}
