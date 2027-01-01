import { NavLink, Route, Routes } from 'react-router-dom'
import Encheres from './pages/Encheres.jsx'

export default function App() {
  return (
    <>
      <header className="entete">
        <h1>Enchères Pokémon</h1>
        <nav>
          <NavLink to="/">Enchères</NavLink>
        </nav>
      </header>
      <main>
        <Routes>
          <Route path="/" element={<Encheres />} />
          <Route path="*" element={<p>Cette page n'existe pas.</p>} />
        </Routes>
      </main>
    </>
  )
}
