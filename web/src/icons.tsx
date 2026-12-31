import type { ReactNode } from 'react'
import type { Source } from './domain'

function Icon({ children, label, size = 22 }: { children: ReactNode; label?: string; size?: number }) {
  const a11y = label ? { role: 'img', 'aria-label': label } : { 'aria-hidden': true }
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...a11y}>
      {label && <title>{label}</title>}
      {children}
    </svg>
  )
}

export const PlusIcon = () => <Icon><path d="M12 5V19M5 12H19" /></Icon>
export const MinusIcon = () => <Icon><path d="M5 12H19" /></Icon>
export const CloseIcon = () => <Icon><path d="M6 6L18 18M18 6L6 18" /></Icon>
export const BackIcon = () => <Icon><path d="M15 5L8 12L15 19" /></Icon>
export const NextIcon = () => <Icon><path d="M9 5L16 12L9 19" /></Icon>
export const CloudIcon = () => <Icon><path d="M7 18H17a4 4 0 0 0 .6-7.950A6 6 0 0 0 6.200 9.100A4.500 4.500 0 0 0 7 18Z" /></Icon>
export const MoreIcon = () => (
  <Icon><g fill="currentColor" stroke="none"><circle cx="12" cy="5" r="2" /><circle cx="12" cy="12" r="2" /><circle cx="12" cy="19" r="2" /></g></Icon>
)

/** Globus: in der Web App geloggt. Handy: kommt aus der App. */
export function SourceIcon({ source, size }: { source: Source; size?: number }) {
  return (
    <span className={`source ${source.toLowerCase()}`}>
      {source === 'WEB' ? (
        <Icon label="Logged in the web app" size={size}><circle cx="12" cy="12" r="9" /><path d="M3 12H21M12 3Q17 8 17 12T12 21Q7 16 7 12T12 3" /></Icon>
      ) : (
        <Icon label="Logged on your phone" size={size}><rect x="7" y="2.5" width="10" height="19" rx="2.5" /><path d="M11 18.5H13" /></Icon>
      )}
    </span>
  )
}
