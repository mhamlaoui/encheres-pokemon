import { useState } from 'react'
import { NavLink, Route, Routes } from 'react-router-dom'
import DetailEnchere from './pages/DetailEnchere.jsx'
import Encheres from './pages/Encheres.jsx'

const CLE = 'utilisateurId'

export default function App() {
  // Gardé dans le navigateur pour ne pas être oublié quand on recharge la page
  const [utilisateurId, setUtilisateurId] = useState(localStorage.getItem(CLE) ?? '')

  function choisirUtilisateur(id) {
    localStorage.setItem(CLE, id)
    setUtilisateurId(id)
  }

  return (
    <>
      <header className="entete">
        <h1>Enchères Pokémon</h1>
        <nav>
          <NavLink to="/">Enchères</NavLink>
        </nav>
        {/* Provisoire : sera remplacé par la page de connexion */}
        <label className="joueur">
          Joueur n°
          <input type="number" min="1" value={utilisateurId} onChange={(e) => choisirUtilisateur(e.target.value)} />
        </label>
      </header>
      <main>
        <Routes>
          <Route path="/" element={<Encheres />} />
          <Route path="/encheres/:id" element={<DetailEnchere utilisateurId={utilisateurId} />} />
          <Route path="*" element={<p>Cette page n'existe pas.</p>} />
        </Routes>
      </main>
    </>
  )
}
