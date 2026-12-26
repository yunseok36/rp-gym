import { useSyncExternalStore } from 'react'
import { getStatus, subscribe } from './session'

export const useSessionStatus = () => useSyncExternalStore(subscribe, getStatus)
