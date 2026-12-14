export function csvCell(value: string): string {
  let start = 0
  const trimmed = value.trimStart()
  while (start < trimmed.length && trimmed.charCodeAt(start) <= 32) start++
  const formula = ['=', '+', '@', '-'].includes(trimmed.charAt(start))
  const safe = formula || ['\t', '\r', '\n'].includes(value.charAt(0)) ? `'${value}` : value
  return `"${safe.replaceAll('"', '""')}"`
}
