import { Link } from 'react-router-dom'
import CompteARebours from './CompteARebours.jsx'

export default function CarteEnchere({ enchere }) {
  const { pokemon, meilleureMise } = enchere
  const prix = meilleureMise ? meilleureMise.montant : pokemon.miseAPrix

  return (
    <article className="carte">
      <div className="image">{pokemon.imageUrl && <img src={pokemon.imageUrl} alt={pokemon.nom} />}</div>
      <h3>{pokemon.nom}</h3>
      <p className="types">
        {pokemon.types.map((type) => (
          <span key={type} className="type">
            {type}
          </span>
        ))}
      </p>
      <p>
        {meilleureMise ? 'Meilleure mise' : 'Mise à prix'} :{' '}
        <strong>{prix.toLocaleString('fr-FR')} Limcoins</strong>
      </p>
      <p>
        Fin : <CompteARebours fin={enchere.dateFin} />
      </p>
      <p>
        <Link to={`/encheres/${enchere.id}`}>Voir et miser</Link>
      </p>
    </article>
  )
}
