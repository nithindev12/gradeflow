import { StrictMode, type ReactNode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router'
import { ClerkProvider, useAuth } from '@clerk/react'
import { App } from './App'
import { ClerkAuthBridge, DevAuthBridge } from './auth'
import { SignInPage } from './pages/SignInPage'
import { Spinner, ToastProvider } from './ui'
import './styles.css'

const AUTH_MODE = import.meta.env.VITE_AUTH_MODE === 'dev' ? 'dev' : 'clerk'
const PUBLISHABLE_KEY = import.meta.env.VITE_CLERK_PUBLISHABLE_KEY as string | undefined

function MissingKey() {
  return (
    <div className="page setup-error">
      <h1>GradeFlow is not configured yet</h1>
      <p>
        Set <code>VITE_CLERK_PUBLISHABLE_KEY</code> (Clerk Dashboard › API keys) and <code>VITE_API_URL</code> (the
        server's address), then rebuild. For local testing without sign-in, set <code>VITE_AUTH_MODE=dev</code>.
      </p>
    </div>
  )
}

function Root(): ReactNode {
  const app = (
    <BrowserRouter>
      <ToastProvider>
        <App />
      </ToastProvider>
    </BrowserRouter>
  )

  if (AUTH_MODE === 'dev') return <DevAuthBridge>{app}</DevAuthBridge>
  if (!PUBLISHABLE_KEY) return <MissingKey />

  return (
    <ClerkProvider publishableKey={PUBLISHABLE_KEY} afterSignOutUrl="/">
      <AuthGate>{app}</AuthGate>
    </ClerkProvider>
  )
}

/** Spinner while Clerk loads, the sign-in page when signed out, otherwise the app. */
function AuthGate({ children }: { children: ReactNode }) {
  const { isLoaded, isSignedIn } = useAuth()
  if (!isLoaded) return <div className="page"><Spinner label="Loading…" /></div>
  if (!isSignedIn) return <SignInPage />
  return <ClerkAuthBridge>{children}</ClerkAuthBridge>
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <Root />
  </StrictMode>,
)
