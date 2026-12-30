<script>
  import { api, resterEnVie } from './lib.js'
  import { erreur } from './dialogue.svelte.js'
  import Dialogue from './Dialogue.svelte'
  import Embleme from './Embleme.svelte'
  import Projet from './Projet.svelte'
  import Base from './Base.svelte'
  import Reglages from './Reglages.svelte'

  const ecrans = [
    ['projet', 'Nouveau projet', 'M12 5v14M5 12h14'],
    ['base', 'Base de données', 'M4 6c0-1.7 3.6-3 8-3s8 1.3 8 3-3.6 3-8 3-8-1.3-8-3zm0 0v12c0 1.7 3.6 3 8 3s8-1.3 8-3V6M4 12c0 1.7 3.6 3 8 3s8-1.3 8-3'],
    ['reglages', 'Réglages', 'M4 7h10m4 0h2M4 17h2m4 0h10M14 4v6M6 14v6'],
  ]
  let ecran = $state('projet')
  let donnees = $state(null)
  let panne = $state('')
  let sombre = $state(localStorage.getItem('theme') === 'sombre')

  $effect(() => {
    document.documentElement.dataset.theme = sombre ? 'sombre' : 'clair'
    localStorage.setItem('theme', sombre ? 'sombre' : 'clair')
  })

  resterEnVie()
  api('etat')
    .then((e) => {
      donnees = e
      if (e.avertissement) erreur(e.avertissement)
    })
    .catch((e) => (panne = e.message))

  // La saisie des tables est gardée d'un lancement à l'autre.
  let attente
  $effect(() => {
    if (!donnees) return
    const schema = $state.snapshot(donnees.schema)
    clearTimeout(attente)
    attente = setTimeout(() => api('schema', { schema }).catch((e) => erreur(e.message)), 400)
  })
</script>

<aside>
  <div class="marque"><Embleme taille={34} couleur="var(--marque)" /><span>FluxFlow</span></div>
  <nav>
    {#each ecrans as [id, nom, trace]}
      <button class:actif={ecran === id} onclick={() => (ecran = id)}>
        <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d={trace} /></svg>
        {nom}
      </button>
    {/each}
  </nav>
  <button class="theme" class:sombre aria-label="Clair ou sombre" aria-pressed={sombre} onclick={() => (sombre = !sombre)}><i></i></button>
</aside>

<main>
  {#if panne}
    <p>{panne}</p>
  {:else if donnees}
    <!-- Les trois écrans restent en place pour garder la saisie quand on change. -->
    <div hidden={ecran !== 'projet'}><Projet {donnees} visible={ecran === 'projet'} versTables={() => (ecran = 'base')} /></div>
    <div hidden={ecran !== 'base'}><Base {donnees} /></div>
    <div hidden={ecran !== 'reglages'}><Reglages {donnees} /></div>
  {/if}
</main>
<Dialogue />

<style>
  :global(body) { display: grid; grid-template-columns: 250px 1fr; }
  aside { display: flex; flex-direction: column; gap: 28px; padding: 24px 20px; --marque: var(--bleu); }
  :global([data-theme='sombre']) aside { --marque: var(--citron); }
  .marque { display: flex; align-items: center; gap: 10px; font: 800 27px var(--titres); letter-spacing: -.045em; padding-left: 8px; }
  nav { display: flex; flex-direction: column; gap: 6px; flex: 1; }
  nav button { display: flex; align-items: center; gap: 12px; border: 0; text-align: left; padding: 15px 18px; font-size: 16px; }
  nav button.actif { background: var(--bleu); color: var(--creme); }
  .theme { width: 72px; height: 40px; background: var(--nuit); border: 0; padding: 4px; align-self: flex-start; margin-left: 8px; }
  :global([data-theme='sombre']) .theme { background: var(--surface); }
  .theme i { display: block; width: 32px; height: 32px; background: var(--citron); transition: margin .2s; }
  .theme.sombre i { margin-left: 32px; background: var(--creme); }
  main { overflow: auto; padding: 24px 28px 24px 8px; }
</style>
