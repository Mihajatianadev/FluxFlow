/** La boîte de dialogue ouverte, ou null. */
export const boite = $state({ actuelle: null })

function ouvrir(options) {
  return new Promise((fin) => {
    boite.actuelle = {
      ...options,
      fin: (reponse) => {
        boite.actuelle = null
        fin(reponse)
      },
    }
  })
}

export const erreur = (texte) => ouvrir({ titre: 'Oups', texte, ok: 'Compris' })
export const info = (titre, texte) => ouvrir({ titre, texte, ok: 'D’accord' })
export const montrer = (titre, code) => ouvrir({ titre, code, ok: 'Fermer' })
export const confirmer = (titre, texte, ok, code) => ouvrir({ titre, texte, code, ok, annuler: true })
