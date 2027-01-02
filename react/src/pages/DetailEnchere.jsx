import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { graphql } from '../api/graphql.js'
import CompteARebours from '../components/CompteARebours.jsx'
import FormulaireMise from '../components/FormulaireMise.jsx'
import HistoriqueMises from '../components/HistoriqueMises.jsx'

const ENCHERE = `
  query Enchere($id: ID!) {
    enchere(id: $id) {
      id
      dateFin
      pokemon { nom description types miseAPrix imageUrl stats { nom valeur } }
      meilleureMise { montant }
      historique { id montant date utilisateur { id nom } }
    }
  }`

const RAFRAICHISSEMENT = 5000

export default function DetailEnchere({ utilisateurId }) {
  const { id } = useParams()
  const [enchere, setEnchere] = useState(undefined) // null : l'enchère n'existe pas
  const [erreur, setErreur] = useState(null)

  const charger = useCallback(() => {
    return graphql(ENCHERE, { id })
      .then((data) => {
        setEnchere(data.enchere)
        setErreur(null)
      })
      .catch((e) => setErreur(e.message))
  }, [id])

  useEffect(() => {
    charger()
    const minuteur = setInterval(charger, RAFRAICHISSEMENT)
    return () => clearInterval(minuteur)
  }, [charger])

  if (enchere === null) {
    return <p>Cette enchère n'existe pas.</p>
  }
  if (!enchere) {
    return erreur ? <p className="erreur">{erreur}</p> : <p>Chargement...</p>
  }

  const { pokemon, meilleureMise } = enchere
  const prix = meilleureMise ? meilleureMise.montant : pokemon.miseAPrix
  return (
    <>
      <p>
        <Link to="/">Retour aux enchères</Link>
      </p>
      {erreur && <p className="erreur">{erreur}</p>}
      <div className="detail">
        <div className="image">{pokemon.imageUrl && <img src={pokemon.imageUrl} alt={pokemon.nom} />}</div>
        <div>
          <h2>{pokemon.nom}</h2>
          <p className="types">
            {pokemon.types.map((type) => (
              <span key={type} className="type">
                {type}
              </span>
            ))}
          </p>
          <p>{pokemon.description}</p>
          <p>
            {meilleureMise ? 'Meilleure mise' : 'Mise à prix'} :{' '}
            <strong>{prix.toLocaleString('fr-FR')} Limcoins</strong>
          </p>
          <p>
            Fin : <CompteARebours fin={enchere.dateFin} />
          </p>
          <FormulaireMise
            enchereId={id}
            minimum={meilleureMise ? prix + 1 : prix}
            utilisateurId={utilisateurId}
            onMise={charger}
          />
        </div>
      </div>
      <h3>Historique des mises</h3>
      <HistoriqueMises mises={enchere.historique} utilisateurId={utilisateurId} />
      <h3>Statistiques</h3>
      <ul>
        {pokemon.stats.map((stat) => (
          <li key={stat.nom}>
            {stat.nom} : {stat.valeur}
          </li>
        ))}
      </ul>
    </>
  )
}
