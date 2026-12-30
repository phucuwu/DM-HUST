// Leaving for Google, in one place so tests can see the address without navigating.
export const redirect = {
  to: (url: string) => window.location.assign(url),
}
