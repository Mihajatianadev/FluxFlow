const jeton = location.hash.slice(1) || sessionStorage.getItem('jeton') || ''
sessionStorage.setItem('jeton', jeton)
history.replaceState(null, '', location.pathname)

/** Appelle une action du moteur Java ; lève une Error avec le message à afficher. */
export async function api(action, donnees = {}) {
  let r
  try {
    r = await fetch('/api/' + action, { method: 'POST', headers: { 'X-Jeton': jeton }, body: JSON.stringify(donnees) })
  } catch {
    throw new Error('FluxFlow ne répond plus. Fermez cette fenêtre et relancez l’application.')
  }
  if (r.status === 403) throw new Error('Cette fenêtre n’est plus reliée à FluxFlow. Fermez-la et relancez l’application.')
  const json = await r.json()
  if (!r.ok) throw new Error(json.erreur)
  return json
}

/** La connexion reste ouverte : quand la fenêtre se ferme, FluxFlow s'arrête. */
export async function resterEnVie() {
  try {
    const r = await fetch('/api/vie', { method: 'POST', headers: { 'X-Jeton': jeton } })
    const lecteur = r.body.getReader()
    while (!(await lecteur.read()).done);
  } catch {
    // le moteur s'est arrêté
  }
}
