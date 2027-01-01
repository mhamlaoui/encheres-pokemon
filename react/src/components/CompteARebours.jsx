import { useEffect, useState } from 'react'

function formater(millisecondes) {
  const secondes = Math.floor(millisecondes / 1000)
  const reste = String(secondes % 60).padStart(2, '0')
  return `${Math.floor(secondes / 60)} min ${reste} s`
}

/** Temps restant jusqu'à une date, mis à jour chaque seconde. */
export default function CompteARebours({ fin }) {
  const [maintenant, setMaintenant] = useState(Date.now())

  useEffect(() => {
    const minuteur = setInterval(() => setMaintenant(Date.now()), 1000)
    return () => clearInterval(minuteur)
  }, [])

  const restant = new Date(fin) - maintenant
  if (restant <= 0) {
    return <span className="urgent">terminée</span>
  }
  return <span className={restant < 60000 ? 'urgent' : ''}>dans {formater(restant)}</span>
}
