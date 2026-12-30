<script>
  import { api } from './lib.js'
  import { erreur } from './dialogue.svelte.js'

  let { donnees } = $props()
  const libellesPorts = { 'port.web': 'Serveur web des projets', 'port.mariadb': 'MariaDB / MySQL', 'port.postgresql': 'PostgreSQL' }
  let groupes = $derived([...new Set(donnees.outils.map((o) => o.groupe))])
  let etats = $state({})
  let etatsPorts = $state({})
  let message = $state('')
  let occupe = $state(false)

  const saisie = () => ({
    chemins: Object.fromEntries(donnees.outils.map((o) => [o.id, o.valeur])),
    ports: $state.snapshot(donnees.ports),
  })

  async function faire(texte, action) {
    occupe = true
    message = texte
    try {
      await action()
    } catch (e) {
      message = ''
      erreur(e.message)
    }
    occupe = false
  }

  async function controler() {
    const r = await api('verifier', saisie())
    etats = r.outils
    etatsPorts = r.ports
  }

  const verifier = () => faire('Vérification en cours…', async () => {
    await controler()
    message = 'Vérification terminée.'
  })

  const enregistrer = () => faire('Enregistrement…', async () => {
    message = (await api('reglages', saisie())).message
  })

  const detecter = () => faire('Recherche des outils…', async () => {
    const { trouves } = await api('detecter', saisie())
    for (const o of donnees.outils) if (trouves[o.id]) o.valeur = trouves[o.id]
    let fin = 'Vérifiez puis enregistrez.'
    if (donnees.premier) {
      // Au premier lancement, on enregistre : les autres écrans lisent les réglages enregistrés.
      await api('reglages', saisie())
      donnees.premier = false
      fin = 'Réglages enregistrés.'
    }
    await controler()
    message = `${Object.keys(trouves).length} chemin(s) rempli(s). ${fin}`
  })

  const parcourir = (o) => faire('', async () => {
    const { chemin } = await api('choisir', { dossier: o.dossier, depart: o.valeur })
    if (chemin) {
      o.valeur = chemin
      await controler()
      message = 'Chemin modifié, pensez à enregistrer.'
    }
  })

  // Au démarrage : détection la première fois, vérification ensuite.
  queueMicrotask(() => (donnees.premier ? detecter() : verifier()))
</script>

<header>
  <h1>Réglages</h1>
  <div class="ligne">
    <button disabled={occupe} onclick={detecter}>Détecter automatiquement</button>
    <button disabled={occupe} onclick={verifier}>Tout vérifier</button>
    <button class="principal" disabled={occupe} onclick={enregistrer}>Enregistrer</button>
  </div>
</header>
<p class="aide" role="status">{message}</p>

{#each groupes as groupe}
  <section class="bloc">
    <h2>{groupe}</h2>
    {#each donnees.outils.filter((o) => o.groupe === groupe) as o}
      <div>
        <div class="ligne">
          <label class="champ">{o.libelle} <input bind:value={o.valeur} disabled={occupe} /></label>
          <button disabled={occupe} onclick={() => parcourir(o)}>Parcourir…</button>
        </div>
        {#if etats[o.id]}<p class="etat" class:ok={etats[o.id].ok}>{etats[o.id].message}</p>{/if}
      </div>
    {/each}
  </section>
{/each}
<section class="bloc">
  <h2>Ports</h2>
  {#each Object.entries(libellesPorts) as [cle, libelle]}
    <div>
      <label class="champ port">{libelle} <input bind:value={donnees.ports[cle]} disabled={occupe} inputmode="numeric" /></label>
      {#if etatsPorts[cle]}<p class="etat" class:ok={etatsPorts[cle].ok}>{etatsPorts[cle].message}</p>{/if}
    </div>
  {/each}
</section>

<style>
  header { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; flex-wrap: wrap; }
  h1 { font-size: 52px; letter-spacing: -.045em; }
  p.aide { min-height: 24px; margin: 8px 0; word-break: break-word; }
  section { margin-bottom: 14px; }
  .port { max-width: 260px; }
  .etat { display: inline-block; margin-top: 6px; padding: 3px 12px; font-size: 14px; font-weight: 700; background: var(--rose); color: var(--nuit); word-break: break-word; }
  .etat.ok { background: var(--citron); }
</style>
