const TYPES = [
  'acier', 'combat', 'dragon', 'eau', 'electrik', 'fee', 'feu', 'glace', 'insecte',
  'normal', 'plante', 'poison', 'psy', 'roche', 'sol', 'spectre', 'tenebres', 'vol',
]

export const AUCUN_FILTRE = { type: '', prixMin: '', prixMax: '' }

export default function Filtres({ filtres, onChange }) {
  function modifier(e) {
    onChange({ ...filtres, [e.target.name]: e.target.value })
  }

  return (
    <form className="filtres" onSubmit={(e) => e.preventDefault()}>
      <label>
        Type
        <select name="type" value={filtres.type} onChange={modifier}>
          <option value="">Tous</option>
          {TYPES.map((type) => (
            <option key={type}>{type}</option>
          ))}
        </select>
      </label>
      <label>
        Prix minimum
        <input name="prixMin" type="number" min="0" value={filtres.prixMin} onChange={modifier} />
      </label>
      <label>
        Prix maximum
        <input name="prixMax" type="number" min="0" value={filtres.prixMax} onChange={modifier} />
      </label>
      <button type="button" onClick={() => onChange(AUCUN_FILTRE)}>
        Effacer
      </button>
    </form>
  )
}
