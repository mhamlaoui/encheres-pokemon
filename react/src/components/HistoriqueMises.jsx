function heure(date) {
  return new Date(date).toLocaleTimeString('fr-FR')
}

/** Toutes les mises de l'enchère, la plus récente en haut. */
export default function HistoriqueMises({ mises, utilisateurId }) {
  if (mises.length === 0) {
    return <p>Personne n'a encore misé.</p>
  }
  return (
    <table className="historique">
      <thead>
        <tr>
          <th>Joueur</th>
          <th>Mise</th>
          <th>Heure</th>
        </tr>
      </thead>
      <tbody>
        {mises.toReversed().map((mise) => (
          <tr key={mise.id}>
            <td>
              {mise.utilisateur.nom}
              {String(mise.utilisateur.id) === utilisateurId && ' (vous)'}
            </td>
            <td>{mise.montant.toLocaleString('fr-FR')} Limcoins</td>
            <td>{heure(mise.date)}</td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}
