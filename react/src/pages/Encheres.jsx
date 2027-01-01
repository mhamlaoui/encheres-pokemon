import { useEffect, useState } from 'react'
import { graphql } from '../api/graphql.js'
import CarteEnchere from '../components/CarteEnchere.jsx'

const ENCHERES = `
  query {
    encheres {
      id
      dateFin
      pokemon { nom types miseAPrix imageUrl }
      meilleureMise { montant }
    }
  }`

const RAFRAICHISSEMENT = 5000

export default function Encheres() {
  const [encheres, setEncheres] = useState(null)
  const [erreur, setErreur] = useState(null)

  useEffect(() => {
    function charger() {
      graphql(ENCHERES)
        .then((data) => {
          setEncheres(data.encheres)
          setErreur(null)
        })
        .catch((e) => setErreur(e.message))
    }
    charger()
    const minuteur = setInterval(charger, RAFRAICHISSEMENT)
    return () => clearInterval(minuteur)
  }, [])

  return (
    <>
      <h2>Enchères en cours</h2>
      {erreur && <p className="erreur">{erreur}</p>}
      {!encheres && !erreur && <p>Chargement...</p>}
      {encheres?.length === 0 && <p>Aucune enchère pour le moment.</p>}
      <div className="grille">
        {encheres?.map((enchere) => (
          <CarteEnchere key={enchere.id} enchere={enchere} />
        ))}
      </div>
    </>
  )
}
