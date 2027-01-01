import { useEffect, useState } from 'react'
import { graphql } from '../api/graphql.js'

const ENCHERES = `
  query {
    encheres {
      id
      pokemon { nom miseAPrix }
    }
  }`

export default function Encheres() {
  const [encheres, setEncheres] = useState([])
  const [erreur, setErreur] = useState(null)

  useEffect(() => {
    graphql(ENCHERES)
      .then((data) => setEncheres(data.encheres))
      .catch((e) => setErreur(e.message))
  }, [])

  return (
    <>
      <h2>Enchères en cours</h2>
      {erreur && <p className="erreur">{erreur}</p>}
      <ul>
        {encheres.map((enchere) => (
          <li key={enchere.id}>
            {enchere.pokemon.nom} : {enchere.pokemon.miseAPrix} Limcoins
          </li>
        ))}
      </ul>
    </>
  )
}
