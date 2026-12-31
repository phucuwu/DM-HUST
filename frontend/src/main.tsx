import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import { App } from './app/App'
import { startLanguage } from './shared/messages'

async function enableMocking() {
  if (import.meta.env.PROD || import.meta.env.VITE_USE_MOCKS !== 'true') return
  const { worker } = await import('./mocks/browser')
  await worker.start({ onUnhandledRequest: 'bypass' })
}

const root = document.getElementById('root')
if (!root) throw new Error('Missing #root element in index.html')

void Promise.all([enableMocking(), startLanguage()]).then(() => {
  createRoot(root).render(
    <StrictMode>
      {/* Load Inter after startup so a slow stylesheet can't delay the session check. */}
      <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600&display=swap" />
      <App />
    </StrictMode>,
  )
})
