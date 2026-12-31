import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { AccountProvider } from './account'
import { App } from './App'
import './styles.css'
import { ToastProvider } from './toast'

// Bittet den Browser, die Daten bei wenig Speicherplatz nicht von selbst zu löschen.
void navigator.storage?.persist?.()

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ToastProvider><AccountProvider><App /></AccountProvider></ToastProvider>
  </StrictMode>,
)
