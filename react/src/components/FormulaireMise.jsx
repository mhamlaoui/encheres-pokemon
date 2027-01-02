import { useState } from 'react'
import { graphql } from '../api/graphql.js'

const PLACER_MISE = `
  mutation PlacerMise($enchereId: ID!, $utilisateurId: ID!, $montant: Int!) {
    placerMise(enchereId: $enchereId, utilisateurId: $utilisateurId, montant: $montant) { id }
  }`

/** Les règles sont vérifiées par le serveur : ici on affiche seulement sa réponse. */
export default function FormulaireMise({ enchereId, minimum, utilisateurId, onMise }) {
  const [montant, setMontant] = useState('')
  const [message, setMessage] = useState(null)
  const [envoi, setEnvoi] = useState(false)

  async function envoyer(e) {
    e.preventDefault()
    setEnvoi(true)
    setMessage(null)
    try {
      await graphql(PLACER_MISE, { enchereId, utilisateurId, montant: Number(montant) })
      setMessage({ texte: 'Votre mise est enregistrée.', classe: 'succes' })
      setMontant('')
      onMise()
    } catch (erreur) {
      setMessage({ texte: erreur.message, classe: 'erreur' })
    } finally {
      setEnvoi(false)
    }
  }

  if (!utilisateurId) {
    return <p>Choisissez un joueur en haut de la page pour pouvoir miser.</p>
  }
  return (
    <form className="mise" onSubmit={envoyer}>
      <label>
        Votre mise (au moins {minimum.toLocaleString('fr-FR')} Limcoins)
        <input
          type="number"
          step="1"
          required
          value={montant}
          onChange={(e) => setMontant(e.target.value)}
        />
      </label>
      <button disabled={envoi}>Miser</button>
      {message && (
        <p role="status" className={message.classe}>
          {message.texte}
        </p>
      )}
    </form>
  )
}
