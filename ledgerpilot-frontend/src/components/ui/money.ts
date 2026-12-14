/** Exact four-decimal arithmetic for display aggregation. Geometry alone uses Number. */
export function units(value: string): bigint {
  if (!/^-?\d+(?:\.\d{1,4})?$/.test(value)) throw new Error('Invalid decimal amount')
  const negative = value.startsWith('-'), [whole, fraction = ''] = value.replace(/^-/, '').split('.')
  const result = BigInt(whole) * 10000n + BigInt(fraction.padEnd(4, '0'))
  return negative ? -result : result
}
export function decimal(value: bigint): string {
  const negative = value < 0n, absolute = negative ? -value : value
  const fraction = (absolute % 10000n).toString().padStart(4, '0').replace(/0{0,2}$/, '')
  return `${negative ? '-' : ''}${absolute / 10000n}.${fraction}`
}
export function percent(value: bigint, maximum: bigint): number {
  return maximum > 0n ? Number(value * 10000n / maximum) / 100 : 0
}
