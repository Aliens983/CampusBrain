/**
 * 轮询失败退避：连续失败时按 2 的幂次拉长间隔，成功后由调用方把 failures 归零.
 * 用于网关/注册中心抖动时抑制重复请求风暴，不影响正常周期的刷新手感.
 */
export function pollDelay(baseMs: number, maxMs: number, failures: number): number {
  if (failures <= 0) return baseMs
  return Math.min(maxMs, baseMs * 2 ** Math.min(failures, 16))
}
