import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// Relative Pfade, damit die Seite auch in einem Unterordner läuft (z. B. GitHub Pages).
// Port 3000 ist die Adresse, an die Supabase Login-Links ohne weitere Einstellung schickt.
export default defineConfig({ base: './', plugins: [react()], server: { port: 3000, strictPort: true } })
