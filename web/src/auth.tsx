import { createContext, useContext, useMemo, type ReactNode } from 'react'
import { useAuth } from '@clerk/react'

/**
 * How the rest of the app gets a sign-in token, without depending on Clerk directly.
 * With Clerk, every API call carries the current session token. In local "dev"
 * mode (VITE_AUTH_MODE=dev) there is no sign-in and no token.
 */
export interface AuthBridge {
  mode: 'clerk' | 'dev'
  getToken: () => Promise<string | null>
}

const AuthContext = createContext<AuthBridge | null>(null)

export function useAuthBridge(): AuthBridge {
  const bridge = useContext(AuthContext)
  if (!bridge) throw new Error('useAuthBridge must be used inside an auth provider')
  return bridge
}

export function ClerkAuthBridge({ children }: { children: ReactNode }) {
  const { getToken } = useAuth()
  const bridge = useMemo<AuthBridge>(() => ({ mode: 'clerk', getToken: () => getToken() }), [getToken])
  return <AuthContext.Provider value={bridge}>{children}</AuthContext.Provider>
}

const devBridge: AuthBridge = { mode: 'dev', getToken: async () => null }

export function DevAuthBridge({ children }: { children: ReactNode }) {
  return <AuthContext.Provider value={devBridge}>{children}</AuthContext.Provider>
}
