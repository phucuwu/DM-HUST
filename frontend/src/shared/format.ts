const dateFormat = new Intl.DateTimeFormat('vi-VN', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  timeZone: 'Asia/Ho_Chi_Minh',
})

// Business timezone is Asia/Ho_Chi_Minh (constitution V).
export function formatDate(iso: string): string {
  return dateFormat.format(new Date(iso))
}
