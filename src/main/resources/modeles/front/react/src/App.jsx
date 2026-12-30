import { useEffect, useState } from 'react'
import { afficher, api, preparer, typeSaisie } from './api.js'

export default function App() {
  const [menu, setMenu] = useState(null) // tables, utilisateur, inscription
  const [vue, setVue] = useState({ nom: 'accueil' }) // accueil, liste, formulaire, connexion, inscription
  const [valeurs, setValeurs] = useState({})
  const [erreurs, setErreurs] = useState([])
  const [message, setMessage] = useState('')

  const aller = (nom, donnees) => {
    setVue({ nom, donnees })
    setErreurs([])
    setMessage('')
    if (nom === 'connexion' || nom === 'inscription') setValeurs({ identifiant: '', mot_de_passe: '', confirmation: '' })
  }

  async function accueil() {
    const r = await api('')
    if (r.statut === 401) return aller('connexion')
    setMenu(r)
    aller('accueil')
  }

  async function ouvrir(table, numero = 1) {
    const r = await api(table + '?page=' + numero)
    if (r.statut === 401) return aller('connexion')
    aller('liste', r)
  }

  async function editer(table, id) {
    const r = await api(table + (id ? '/' + id + '/modifier' : '/nouveau'))
    setValeurs(preparer(r))
    aller('formulaire', r)
  }

  async function enregistrer(e) {
    e.preventDefault()
    const { route, id } = vue.donnees
    const r = await api(id ? route + '/' + id : route, valeurs)
    if (r.erreurs?.length) return setErreurs(r.erreurs)
    await ouvrir(route)
    setMessage(r.message)
  }

  async function supprimer(id) {
    if (!confirm('Supprimer cette ligne ?')) return
    const route = vue.donnees.route
    const r = await api(route + '/' + id + '/supprimer', {})
    await ouvrir(route)
    if (r.erreurs?.length) setErreurs(r.erreurs)
    else setMessage(r.message)
  }

  async function identifier(e) {
    e.preventDefault()
    const r = await api(vue.nom, valeurs)
    if (r.erreurs?.length) return setErreurs(r.erreurs)
    accueil()
  }

  async function quitter() {
    await api('deconnexion', {})
    setMenu(null)
    await api('connexion') // nouveau jeton
    aller('connexion')
  }

  useEffect(() => {
    api('connexion').then((r) => {
      if (r.statut !== 404) setMenu({ tables: [], inscription: r.inscription })
      accueil()
    })
  }, [])

  const champ = (nom) => ({ value: valeurs[nom] ?? '', onChange: (e) => setValeurs({ ...valeurs, [nom]: e.target.value }) })
  const d = vue.donnees

  return (
    <>
      {menu && (
        <nav>
          <a onClick={accueil}>Accueil</a>
          {menu.tables.map((t) => <a key={t} onClick={() => ouvrir(t)}>{t}</a>)}
          {menu.utilisateur && <button onClick={quitter}>Déconnexion ({menu.utilisateur})</button>}
        </nav>
      )}
      <main>
        {message && <p className="ok">{message}</p>}
        {erreurs.map((e) => <p key={e} className="erreur">{e}</p>)}

        {vue.nom === 'accueil' && menu && (
          <>
            <h1>Accueil</h1>
            <ul>{menu.tables.map((t) => <li key={t}><a href="#" onClick={() => ouvrir(t)}>{t}</a></li>)}</ul>
          </>
        )}

        {(vue.nom === 'connexion' || vue.nom === 'inscription') && (
          <form onSubmit={identifier}>
            <h1>{vue.nom === 'connexion' ? 'Connexion' : 'Inscription'}</h1>
            <label>Identifiant</label><input {...champ('identifiant')} required />
            <label>Mot de passe</label><input type="password" {...champ('mot_de_passe')} required />
            {vue.nom === 'inscription' && (
              <><label>Confirmer le mot de passe</label><input type="password" {...champ('confirmation')} required /></>
            )}
            <p>
              <button>{vue.nom === 'connexion' ? 'Se connecter' : 'Créer mon compte'}</button>
              {vue.nom === 'connexion' && menu?.inscription && <a href="#" onClick={() => aller('inscription')}>Créer un compte</a>}
              {vue.nom === 'inscription' && <a href="#" onClick={() => aller('connexion')}>J'ai déjà un compte</a>}
            </p>
          </form>
        )}

        {vue.nom === 'liste' && (
          <>
            <h1>{d.route}</h1>
            <p><button onClick={() => editer(d.route)}>Ajouter</button></p>
            <table>
              <tbody>
                <tr><th>id</th>{Object.keys(d.champs).map((n) => <th key={n}>{n}</th>)}<th>Actions</th></tr>
                {d.lignes.map((l) => (
                  <tr key={l.id}>
                    <td>{l.id}</td>
                    {Object.entries(d.champs).map(([n, c]) => <td key={n}>{afficher(c, l[n], d.choix[n])}</td>)}
                    <td>
                      <button onClick={() => editer(d.route, l.id)}>Modifier</button>
                      <button onClick={() => supprimer(l.id)}>Supprimer</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {d.pages > 1 && Array.from({ length: d.pages }, (_, i) => <button key={i} onClick={() => ouvrir(d.route, i + 1)}>{i + 1}</button>)}
          </>
        )}

        {vue.nom === 'formulaire' && (
          <form onSubmit={enregistrer}>
            <h1>{d.id ? 'Modifier' : 'Ajouter'} : {d.route}</h1>
            {Object.entries(d.champs).map(([n, c]) => (
              <div key={n}>
                <label>{n}</label>
                {c.type === 'booleen' ? (
                  <input type="checkbox" checked={valeurs[n] === '1'} onChange={(e) => setValeurs({ ...valeurs, [n]: e.target.checked ? '1' : '0' })} />
                ) : c.type === 'long' ? (
                  <textarea rows="5" {...champ(n)} required={c.obligatoire} />
                ) : c.type === 'choix' ? (
                  <select {...champ(n)} required={c.obligatoire}>
                    <option value="">— choisir —</option>
                    {Object.entries(d.choix[n]).map(([cle, texte]) => <option key={cle} value={cle}>{texte}</option>)}
                  </select>
                ) : (
                  <input type={c.type === 'entier' ? 'text' : typeSaisie(c.type)} {...champ(n)} required={c.obligatoire} />
                )}
              </div>
            ))}
            {Object.keys(d.liens).map((n) => (
              <fieldset key={n}>
                <legend>{n.slice(6)}</legend>
                {Object.entries(d.choix[n]).map(([cle, texte]) => (
                  <label key={cle}>
                    <input type="checkbox" checked={(valeurs[n] ?? []).includes(cle)}
                      onChange={(e) => setValeurs({ ...valeurs, [n]: e.target.checked ? [...valeurs[n], cle] : valeurs[n].filter((x) => x !== cle) })} /> {texte}
                  </label>
                ))}
              </fieldset>
            ))}
            <p><button>Enregistrer</button><button type="button" onClick={() => ouvrir(d.route)}>Annuler</button></p>
          </form>
        )}
      </main>
    </>
  )
}
