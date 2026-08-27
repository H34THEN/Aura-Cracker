import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import App from './App.tsx'

import { ThemeProvider } from "@/components/theme-provider"
import { ColorwayProvider, applyStoredColorway } from "@/components/colorway-provider"

applyStoredColorway()

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ThemeProvider defaultTheme="dark" storageKey="vite-ui-theme">
      <ColorwayProvider>
        <App />
      </ColorwayProvider>
    </ThemeProvider>
  </StrictMode>,
)
