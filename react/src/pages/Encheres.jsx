import { useEffect, useState } from 'react'
import { graphql } from '../api/graphql.js'
import CarteEnchere from '../components/CarteEnchere.jsx'
import Filtres, { AUCUN_FILTRE } from '../components/Filtres.jsx'

const ENCHERES = `
  query Encheres($type: String, $prixMin: Int, $prixMax: Int) {
    encheres(filtre: { type: $type, prixMin: $prixMin, prixMax: $prixMax }) {
      id
      dateFin
      pokemon { nom types miseAPrix imageUrl }
      meilleureMise { montant }
    }
  }`

const RAFRAICHISSEMENT = 5000

/** Un champ vide devient null : la passerelle ignore alors ce filtre. */
function versVariables({ type, prixMin, prixMax }) {
  return {
    type: type || null,
    prixMin: prixMin === '' ? null : Math.floor(Number(prixMin)),
    prixMax: prixMax === '' ? null : Math.floor(Number(prixMax)),
  }
}

export default function Encheres() {
  const [encheres, setEncheres] = useState(null)
  const [erreur, setErreur] = useState(null)
  const [filtres, setFiltres] = useState(AUCUN_FILTRE)

  useEffect(() => {
    let actif = true // passe à faux si les filtres changent : une réponse en retard est alors ignorée

    function charger() {
      graphql(ENCHERES, versVariables(filtres))
        .then((data) => {
          if (actif) {
            setEncheres(data.encheres)
            setErreur(null)
          }
        })
        .catch((e) => actif && setErreur(e.message))
    }
    charger()
    const minuteur = setInterval(charger, RAFRAICHISSEMENT)
    return () => {
      actif = false
      clearInterval(minuteur)
    }
  }, [filtres])

  return (
    <>
      <h2>Enchères en cours</h2>
      <Filtres filtres={filtres} onChange={setFiltres} />
      {erreur && <p className="erreur">{erreur}</p>}
      {!encheres && !erreur && <p>Chargement...</p>}
      {encheres?.length === 0 && <p>Aucune enchère ne correspond.</p>}
      <div className="grille">
        {encheres?.map((enchere) => (
          <CarteEnchere key={enchere.id} enchere={enchere} />
        ))}
      </div>
    </>
  )
}
