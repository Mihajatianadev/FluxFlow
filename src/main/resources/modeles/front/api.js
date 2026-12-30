// Appels à l'API PHP. Vite relaie /api vers le serveur PHP (voir vite.config.js).
let jeton = ''

export async function api(chemin, donnees) {
  const options = { credentials: 'same-origin', headers: { 'X-CSRF-TOKEN': jeton } }
  if (donnees) {
    const corps = new URLSearchParams()
    for (const [nom, valeur] of Object.entries(donnees)) {
      if (Array.isArray(valeur)) valeur.forEach((v) => corps.append(nom + '[]', v))
      else corps.append(nom, valeur ?? '')
    }
    options.method = 'POST'
    options.body = corps
  }
  const reponse = await fetch('/api/' + chemin, options)
  const json = await reponse.json().catch(() => ({ erreurs: ['Erreur du serveur (' + reponse.status + ')'] }))
  if (json.jeton) jeton = json.jeton
  return { statut: reponse.status, ...json }
}

// Valeurs de départ d'un formulaire à partir de la réponse de l'API.
export function preparer(f) {
  const v = {}
  for (const [nom, champ] of Object.entries(f.champs)) {
    let x = f.valeurs[nom] ?? ''
    if (champ.type === 'booleen') x = x === true || x === 1 || x === '1' ? '1' : '0'
    else if (champ.type === 'dateheure') x = String(x).replace(' ', 'T').slice(0, 16)
    v[nom] = String(x)
  }
  for (const nom of Object.keys(f.liens)) v[nom] = (f.valeurs[nom] ?? []).map(String)
  return v
}

export function afficher(champ, valeur, choix) {
  if (champ.type === 'booleen') return valeur === true || valeur === 1 || valeur === '1' ? 'oui' : 'non'
  if (champ.type === 'choix') return choix?.[valeur] ?? ''
  return valeur ?? ''
}

export const typeSaisie = (t) => ({ entier: 'number', date: 'date', dateheure: 'datetime-local' })[t] ?? 'text'
